<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">快照管理</h2>
      </div>
      <p class="mju-head-sub">
        教务处口径 · 汇总各学院已通过学院初审的册子，逐本定格快照（冻结后内容不可再改）
      </p>
    </div>

    <el-tabs v-model="activeTab" class="snap-tabs">
      <!-- ============ ① 学院初审通过册子（逐行定格） ============ -->
      <el-tab-pane :label="`学院初审通过册子 (${pendingCount})`" name="pending">
        <el-form :inline="true" class="page-card filter-card">
          <el-form-item label="学院">
            <el-select v-model="subQuery.collegeId" placeholder="全部学院" clearable class="f-college">
              <el-option
                v-for="c in colleges"
                :key="c.collegeId"
                :label="c.collegeName || '学院 #' + c.collegeId"
                :value="c.collegeId"
              />
            </el-select>
          </el-form-item>
          <el-form-item label="定格状态">
            <el-select v-model="subQuery.freezeState" class="f-state">
              <el-option label="全部" value="all" />
              <el-option label="未定格" value="undone" />
              <el-option label="已定格" value="done" />
            </el-select>
          </el-form-item>
          <el-form-item label="关键字">
            <el-input
              v-model="subQuery.keyword"
              placeholder="册子编码 / 专业 "
              clearable
              class="f-kw"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" :loading="subLoading" @click="loadSubmissions">
              刷新
            </el-button>
          </el-form-item>
          <span class="count-text">共 {{ filteredSubmissions.length }} / {{ submissions.length }} 本</span>
        </el-form>

        <el-alert v-if="subError" type="error" show-icon :closable="false" class="mb12" :title="subError" />
        <el-alert
          v-if="snapLoadFailed"
          type="warning"
          show-icon
          :closable="false"
          class="mb12"
          title="快照记录加载失败"
          description="下方「定格状态」列可能不准。可点「刷新」重试。"
        />
        <el-alert
          v-if="truncated"
          type="warning"
          show-icon
          :closable="false"
          class="mb12"
          :title="`学院初审通过册子 ${rawTotal} 本，超出单次上限 500 本`"
          description="超出部分未展示，可先用「学院」筛选缩小范围，或到「快照记录」按批次/专业取数。"
        />

        <div class="page-card table-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><Camera /></el-icon></span>
            <span class="card-title">学院初审通过册子</span>
          </div>

          <el-table
            v-loading="subLoading"
            :data="pagedSubmissions"
            stripe
            size="small"
            :empty-text="subEmptyText"
          >
            <el-table-column label="序号" type="index" :index="seqIndex(subPage)" width="70" align="center" />
            <el-table-column label="册子编码" width="164" show-overflow-tooltip>
              <template #default="{ row }">{{ row.submissionCode || '—' }}</template>
            </el-table-column>
            <el-table-column label="学院" width="180" show-overflow-tooltip>
              <template #default="{ row }">
                {{ row.collegeName || (row.collegeId != null ? '学院 #' + row.collegeId : '—') }}
              </template>
            </el-table-column>
            <el-table-column label="专业" min-width="158" show-overflow-tooltip>
              <template #default="{ row }">
                <strong>{{ row.majorName || (row.majorId != null ? '专业 #' + row.majorId : '—') }}</strong>
              </template>
            </el-table-column>
            <el-table-column label="批次" width="188" show-overflow-tooltip>
              <template #default="{ row }">
                {{ row.batchName || (row.batchId != null ? '批次 #' + row.batchId : '—') }}
                <div class="cell-sub">{{ row.yearName || '—' }}</div>
              </template>
            </el-table-column>
            <el-table-column label="内容版本" width="86" align="center">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">v{{ row.contentVersion ?? 1 }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="提交时间" width="140">
              <template #default="{ row }">{{ formatDateTime(row.submitTime) }}</template>
            </el-table-column>
            <el-table-column label="册子状态" width="112" align="center">
              <template #default="{ row }">
                <el-tag :type="row.status === 'snapshot' ? 'success' : 'info'" size="small" effect="plain">
                  {{ row.statusLabel || row.status || '—' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="定格状态" width="140" align="center">
              <template #default="{ row }">
                <el-tag v-if="isFrozen(row)" type="success" size="small">
                  {{ snapVersionOf(row) || '已定格' }}
                </el-tag>
                <el-tag v-else type="warning" size="small" effect="plain">未定格</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right" align="center">
              <template #default="{ row }">
                <el-button
                  v-hasPermi="['sztb:snapshot:freeze']"
                  link
                  type="primary"
                  size="small"
                  :loading="freezingId === row.submissionId"
                  :disabled="freezingId != null && freezingId !== row.submissionId"
                  @click="handleFreezeRow(row)"
                >
                  {{ isFrozen(row) ? '再定格' : '定格快照' }}
                </el-button>
                <el-button
                  v-if="isFrozen(row)"
                  link
                  type="primary"
                  size="small"
                  @click="handleDetail(row)"
                >
                  载荷
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <pagination
            v-show="filteredSubmissions.length > 0"
            :total="filteredSubmissions.length"
            v-model:page="subPage.pageNum"
            v-model:limit="subPage.pageSize"
          />
        </div>
      </el-tab-pane>

      <!-- ============ ② 快照记录（载荷 / 解冻） ============ -->
      <el-tab-pane label="快照记录" name="records">
        <el-form
          :model="queryParams"
          ref="queryRef"
          :inline="true"
          v-show="showSearch"
          class="page-card filter-card"
        >
          <el-form-item label="批次" prop="batchId">
            <el-select v-model="queryParams.batchId" placeholder="全部批次" clearable filterable style="width: 210px">
              <el-option v-for="b in batchOptions" :key="b.value" :label="b.label" :value="b.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="专业" prop="majorId">
            <el-select v-model="queryParams.majorId" placeholder="全部专业" clearable filterable style="width: 200px">
              <el-option v-for="m in majorOptions" :key="m.value" :label="m.label" :value="m.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="提报册" prop="submissionId">
            <el-select
              v-model="queryParams.submissionId"
              placeholder="全部提报册"
              clearable
              filterable
              :loading="submissionOptionsLoading"
              style="width: 260px"
            >
              <el-option v-for="opt in submissionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="快照版本" prop="snapshotVersion">
            <el-input v-model="queryParams.snapshotVersion" placeholder="如 v20261130" clearable style="width: 160px" @keyup.enter="handleQuery" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <div class="page-card table-card">
          <div class="card-header">
            <span class="card-title-icon"><el-icon><Camera /></el-icon></span>
            <span class="card-title">快照记录</span>
          </div>
          <el-row :gutter="10" class="mb8">
            <el-col :span="1.5">
              <el-button type="primary" plain icon="Lock" @click="handleFreeze" v-hasPermi="['sztb:snapshot:freeze']">按提报册冻结</el-button>
            </el-col>
            <el-col :span="1.5">
              <el-button type="danger" plain icon="Unlock" :disabled="multiple" @click="handleUnfreeze" v-hasPermi="['sztb:snapshot:unfreeze']">解除冻结</el-button>
            </el-col>
            <el-col :span="1.5">
              <el-button
                type="success"
                plain
                icon="CircleCheck"
                :loading="batchVerifyLoading"
                v-hasPermi="['sztb:snapshot:list']"
                @click="handleVerifyBatch"
              >
                {{ queryParams.batchId != null ? '校验本批次' : '全量校验' }}
              </el-button>
            </el-col>
            <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
          </el-row>

          <el-table v-loading="loading" :data="snapshotList" @selection-change="handleSelectionChange">
            <el-table-column type="selection" width="55" align="center" />
            <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
            <el-table-column label="批次" align="center" :show-overflow-tooltip="true">
              <template #default="scope">
                <span>{{ scope.row.batchName || scope.row.batchId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="学年" align="center" width="130">
              <template #default="scope">
                <span>{{ scope.row.yearName || scope.row.yearId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="专业" align="center" width="200" :show-overflow-tooltip="true">
              <template #default="scope">
                <span>{{ scope.row.majorName || scope.row.majorId }}</span>
              </template>
            </el-table-column>
            <!-- <el-table-column label="提报册ID" align="center" prop="submissionId" width="100" /> -->
            <el-table-column label="快照版本" align="center" width="130">
              <template #default="scope">
                <el-tooltip
                  v-if="isVersionDayOff(scope.row)"
                  content="版本号里的日期与实际定格日不一致。版本号由服务端生成（批次口径），定格事实以「冻结时间」为准——如对版本号有疑问请联系管理员核对批次定格日设置。"
                  placement="top"
                >
                  <span class="ver-off">
                    {{ scope.row.snapshotVersion }}
                    <el-icon><WarningFilled /></el-icon>
                  </span>
                </el-tooltip>
                <span v-else>{{ scope.row.snapshotVersion }}</span>
              </template>
            </el-table-column>
            <el-table-column label="内容版本" align="center" prop="contentVersion" width="110" />
            <el-table-column label="规则档位" align="center" prop="ruleLevel" width="90" />
            <el-table-column label="载荷哈希" align="center" prop="payloadHash" width="180" :show-overflow-tooltip="true" />
            <el-table-column label="冻结时间" align="center" prop="frozenAt" width="160" />
            <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
              <template #default="scope">
                <el-button link type="primary" icon="View" @click="handleDetail(scope.row)">载荷</el-button>
                <el-button
                  link
                  type="primary"
                  icon="CircleCheck"
                  :loading="verifyingId === scope.row.snapshotId"
                  @click="handleVerify(scope.row)"
                >
                  校验
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog title="按提报册冻结" v-model="freezeOpen" width="520px" append-to-body>
      <el-form ref="freezeRef" :model="freezeForm" :rules="freezeRules" label-width="100px">
        <el-form-item label="提报册" prop="submissionId">
          <el-select
            v-model="freezeForm.submissionId"
            placeholder="请选择提报册"
            filterable
            clearable
            :loading="submissionOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in submissionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="freezeLoading" @click="submitFreezeForm">确 定</el-button>
          <el-button @click="freezeOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="快照载荷" v-model="detailOpen" width="760px" append-to-body>
      <el-descriptions class="payload-desc" :column="2" border label-width="96px">
        <el-descriptions-item label="快照ID">{{ detail.snapshotId }}</el-descriptions-item>
        <el-descriptions-item label="快照版本">{{ detail.snapshotVersion }}</el-descriptions-item>
        <el-descriptions-item label="内容版本">{{ detail.contentVersion }}</el-descriptions-item>
        <el-descriptions-item label="规则档位">{{ detail.ruleLevel }}</el-descriptions-item>
        <el-descriptions-item label="冻结时间">{{ detail.frozenAt }}</el-descriptions-item>
        <el-descriptions-item label="载荷哈希">
          <span class="hash-text">{{ detail.payloadHash }}</span>
        </el-descriptions-item>
      </el-descriptions>
      <el-divider content-position="left">payloadJson</el-divider>
      <pre class="payload-view">{{ prettyPayload }}</pre>
    </el-dialog>

    <!-- 单条快照完整性校验 -->
    <el-dialog title="快照完整性校验" v-model="verifyOpen" width="640px" append-to-body>
      <div v-loading="verifyLoading">
        <template v-if="verifyResult">
          <el-alert
            :type="verifyAlertType(verifyResult.status)"
            :title="verifyLabel(verifyResult.status)"
            :description="verifyResult.message"
            show-icon
            :closable="false"
            class="mb12"
          />
          <el-descriptions :column="1" border label-width="120px">
            <el-descriptions-item label="快照ID">{{ verifyResult.snapshotId ?? '—' }}</el-descriptions-item>
            <el-descriptions-item label="快照版本">{{ verifyResult.snapshotVersion || '—' }}</el-descriptions-item>
            <el-descriptions-item label="载荷结构">
              <template v-if="verifyResult.schemaVersion">
                <el-tag size="small" effect="plain">{{ verifyResult.schemaVersion }}</el-tag>
              </template>
              <span v-else class="muted">无 schemaVersion（早期格式）</span>
            </el-descriptions-item>
            <el-descriptions-item label="载荷字节">{{ verifyResult.payloadBytes != null ? verifyResult.payloadBytes + ' B' : '—' }}</el-descriptions-item>
            <el-descriptions-item label="登记哈希">
              <span class="hash-text">{{ verifyResult.storedHash || '（未登记）' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="重算哈希">
              <span class="hash-text">{{ verifyResult.computedHash || '（无法重算）' }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </template>
        <el-empty v-else-if="!verifyLoading" description="没有取到校验结果" />
      </div>
      <template #footer>
        <el-button @click="verifyOpen = false">关 闭</el-button>
      </template>
    </el-dialog>

    <!-- 批量校验汇总（只列不一致明细） -->
    <el-dialog
      :title="batchResult?.scope ? '批量完整性校验 · ' + batchResult.scope : '批量完整性校验'"
      v-model="batchVerifyOpen"
      width="820px"
      append-to-body
    >
      <div v-loading="batchVerifyLoading">
        <template v-if="batchResult">
          <div class="verify-sum">
            <div class="sum-item">
              <span class="sum-num">{{ batchResult.total }}</span>
              <span class="sum-label">校验总数</span>
            </div>
            <div class="sum-item is-ok">
              <span class="sum-num">{{ batchResult.match }}</span>
              <span class="sum-label">一致</span>
            </div>
            <div class="sum-item" :class="{ 'is-bad': batchResult.mismatch > 0 }">
              <span class="sum-num">{{ batchResult.mismatch }}</span>
              <span class="sum-label">不一致</span>
            </div>
            <div class="sum-item">
              <span class="sum-num">{{ batchResult.legacy }}</span>
              <span class="sum-label">早期格式</span>
            </div>
            <div class="sum-item">
              <span class="sum-num">{{ batchResult.noHash }}</span>
              <span class="sum-label">无登记哈希</span>
            </div>
            <div class="sum-item" :class="{ 'is-bad': batchResult.noPayload > 0 }">
              <span class="sum-num">{{ batchResult.noPayload }}</span>
              <span class="sum-label">载荷为空</span>
            </div>
          </div>

          <el-alert
            v-if="batchResult.legacy > 0"
            type="info"
            show-icon
            :closable="false"
            class="mb12"
            :title="`有 ${batchResult.legacy} 条是 2026-11-02 之前的早期快照`"
            description="早期快照的载荷入库时被 json 列类型重排过字节，无法判定真伪，也不回填哈希；需要可信存证请重新冻结。"
          />

          <template v-if="(batchResult.mismatches || []).length">
            <el-divider content-position="left">不一致明细（{{ batchResult.mismatches.length }} 条）</el-divider>
            <el-table :data="batchResult.mismatches" size="small" max-height="320">
              <el-table-column label="序号" type="index" width="70" align="center" />
              <el-table-column label="快照版本" prop="snapshotVersion" width="130" />
              <el-table-column label="载荷结构" width="120">
                <template #default="{ row }">{{ row.schemaVersion || '早期格式' }}</template>
              </el-table-column>
              <el-table-column label="说明" prop="message" min-width="260" show-overflow-tooltip />
            </el-table>
          </template>
          <el-empty v-else-if="!batchResult.mismatch" description="没有发现不一致的快照" :image-size="80" />
        </template>
        <el-empty v-else-if="!batchVerifyLoading" description="没有取到校验结果" />
      </div>
      <template #footer>
        <el-button @click="batchVerifyOpen = false">关 闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="SnapshotList">
import {
  listSnapshot,
  getSnapshot,
  freezeSnapshot,
  unfreezeSnapshot,
  verifySnapshot,
  verifySnapshots
} from '@/api/sztb/snapshot/snapshot'
import { fetchPassedSubmissions } from '@/utils/passedSubmissions'
import { listCollege } from '@/api/sztb/org/college'
import { loadBatchOptions, loadMajorOptions } from '@/utils/optionSources'
import { Camera, WarningFilled } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()

const activeTab = ref('pending')

/* 批次 / 专业下拉（查询区）：避免手填 ID */
const batchOptions = ref([])
const majorOptions = ref([])

function initOptionSources() {
  loadBatchOptions().then(list => { batchOptions.value = list })
  loadMajorOptions().then(list => { majorOptions.value = list })
}

/* 提报册下拉（冻结弹窗用）：口径同本页主体 = 学院初审已通过的册子 */
const submissionOptions = ref([])
const submissionOptionsLoading = ref(false)

function loadSubmissionOptions() {
  submissionOptionsLoading.value = true
  fetchPassedSubmissions(500).then(({ rows }) => {
    submissionOptions.value = (rows || []).map(s => {
      const parts = []
      if (s.majorName) parts.push(s.majorName)
      if (s.yearCode) parts.push(s.yearCode)
      if (s.batchName) parts.push(s.batchName)
      return {
        value: s.submissionId,
        label: parts.length ? `${parts.join(' · ')}（#${s.submissionId}）` : `提报册 #${s.submissionId}`
      }
    })
  }).catch(() => {
    submissionOptions.value = []
  }).finally(() => {
    submissionOptionsLoading.value = false
  })
}

/* ==================== ① 学院初审通过册子 ==================== */

/**
 * 数据源 = 册子台账里「学院初审已通过」的册子（取数见 `@/utils/passedSubmissions`）。
 *
 * ★ 关键事实（后端实证，别再被注释误导）：`EvalSnapshotServiceImpl.freeze()` 只调
 *   `updateSnapshotId`（`update eval_submission set snapshot_id = ?`），**不改 status** ——
 *   所以一本册子定格之后仍然留在 locked 里。判「是否已定格」只能看 snapshotId（或快照记录），
 *   不能看册子状态，否则定格完的行会「看不出已定格」，用户会反复点。
 */

const subLoading = ref(false)
const submissions = ref([])
const colleges = ref([])
const subError = ref('')
const snapLoadFailed = ref(false)
/** 「学院初审通过」在服务端的命中总数（截断时用于提示文案） */
const rawTotal = ref(0)
/** 行级定格中（按钮 loading 用） */
const freezingId = ref(null)
/** submissionId(String) -> 该册子最新快照（用来显示版本号） */
const snapMap = ref({})

const subQuery = reactive({ collegeId: null, freezeState: 'all', keyword: '' })
const subPage = reactive({ pageNum: 1, pageSize: 10 })

/** 该册子的最新快照（可能为 null） */
function snapOf(submissionId) {
  if (submissionId == null) return null
  return snapMap.value[String(submissionId)] || null
}

/**
 * 快照版本号里的日期（v20261130 → 20261130）与实际冻结日（frozenAt 的 yyyyMMdd）是否不一致。
 *
 * ★ 背景（2026-10-08 实测，office01 只读核查）：后端生成**批次**的 snapshotVersion
 *   时写死了年度惯例日 11-30（BR-ACAD-05），没有读本批次的 snapshot_date ——
 *   实测批次 11 选了 10-07、批次 7 选了 10-10、批次 4 选了 10-30，批次版本号却全是
 *   v20261130；定格时快照又照抄批次版本号，于是 13 条快照版本号全部相同。
 *   在版本号口径统一之前，把「对不上」的行显式标黄提醒，避免用户误以为
 *   自己选的定格日没生效（教务处已在群里就此提问）。
 * ★ 口径说明：批次自带 snapshotVersion（"本批次快照版本号"），定格时快照继承它。
 *   若后端最终口径 = 跟随批次定格日，提前定格的行（冻结日早于批次定格日）仍会
 *   出现本差异提示——这属于正常现象，提示文案已按口径无关措辞。
 * ★ 自愈：后端修好并回刷历史数据后，选了 11-30 的批次不再出现黄标；
 *   提前/延后定格的行保留提示（它提示的是「定格事实 ≠ 版本日」，始终有核对价值）。
 */
function isVersionDayOff(row) {
  const m = /^v(\d{8})$/.exec(String(row.snapshotVersion || '').trim())
  const day = String(row.frozenAt || '').slice(0, 10).replace(/-/g, '')
  return !!(m && day && m[1] !== day)
}

/** 是否已定格：优先看快照记录，失败时回落册子自身的 snapshotId */
function isFrozen(row) {
  return !!snapOf(row?.submissionId) || row?.snapshotId != null
}

function snapVersionOf(row) {
  const s = snapOf(row?.submissionId)
  return s?.snapshotVersion || ''
}

/** 学院 + 定格状态 + 关键字：都在前端做（册子已一次性拉全，见 loadSubmissions 注释） */
const filteredSubmissions = computed(() => {
  const kw = String(subQuery.keyword || '').trim().toLowerCase()
  return submissions.value.filter((row) => {
    if (subQuery.collegeId != null && String(row.collegeId) !== String(subQuery.collegeId)) {
      return false
    }
    const frozen = isFrozen(row)
    if (subQuery.freezeState === 'undone' && frozen) return false
    if (subQuery.freezeState === 'done' && !frozen) return false
    if (!kw) return true
    return [row.submissionCode, row.majorName, row.submissionId, row.ownerName, row.batchName].some((v) =>
      String(v ?? '').toLowerCase().includes(kw)
    )
  })
})

/**
 * 待定格本数 —— tab 标签用。
 * ★ 刻意用**全量** `submissions` 而不是 `filteredSubmissions`：标签挂在 tab 上，
 *   若跟着前端筛选跳动，切到「快照记录」时数字会变得不好解释。
 */
const pendingCount = computed(() => submissions.value.filter((r) => !isFrozen(r)).length)

/** 单页上限的兜底提示：命中数超了会被截断，别让用户以为「就这么多」（取数时算好） */
const truncated = ref(false)

const pagedSubmissions = computed(() => {
  const start = (subPage.pageNum - 1) * subPage.pageSize
  return filteredSubmissions.value.slice(start, start + subPage.pageSize)
})

const subEmptyText = computed(() => {
  if (subLoading.value) return ' '
  if (!submissions.value.length) return '没有已通过学院初审的册子'
  return '没有匹配的册子，试试清空筛选条件'
})

/**
 * 册子台账 + 快照记录。
 *
 * ★ 册子按 **status 精确取**（`fetchPassedSubmissions`，内部 locked / snapshot 各查一次），
 *   不再「拉全量 500 条再前端筛」—— 后者在册子变多时会被 draft 占满单页、把目标数据挤出去
 *   （详见 `@/utils/passedSubmissions` 注释）。
 * ★ 前端筛选只剩「学院 / 定格状态 / 关键字」三维：学院与关键字接口不支持（`SubmissionQuery`
 *   无 keyword 字段），「是否已定格」判据落在 snapshotId 上 —— 故仍在前端做。
 * ★ A 线平铺信封：取 res.rows；且 pageNum / pageSize 双必填（漏 pageNum → 500 页码不能为空）。
 */
async function loadSubmissions() {
  subLoading.value = true
  snapLoadFailed.value = false
  try {
    const [passed, snapRes] = await Promise.all([
      fetchPassedSubmissions(),
      // ★ 快照记录加载失败**不能静默**：它决定「定格状态」列。失败时显式告警（回落 row.snapshotId 判定）
      listSnapshot({ pageNum: 1, pageSize: 500 }).catch(() => {
        snapLoadFailed.value = true
        return { data: { rows: [] } }
      })
    ])
    submissions.value = passed.rows
    rawTotal.value = passed.total
    truncated.value = passed.truncated
    // 「部分失败」与「真没有」必须分开说 —— 否则用户会把请求失败读成「一本都没有」
    subError.value = passed.failed.length
      ? `册子台账部分失败，列表可能不完整`
      : ''
    buildSnapMap((snapRes.data && snapRes.data.rows) || [])
    const maxPage = Math.max(1, Math.ceil(filteredSubmissions.value.length / subPage.pageSize))
    if (subPage.pageNum > maxPage) subPage.pageNum = maxPage
  } catch (e) {
    submissions.value = []
    snapMap.value = {}
    rawTotal.value = 0
    truncated.value = false
    subError.value = '册子台账加载失败：' + (e?.message || '未知错误')
  } finally {
    subLoading.value = false
  }
}

/** 同一册子可能有多条快照（跨日多版本），只留最新那条（snapshotId 最大） */
function buildSnapMap(rows) {
  const m = {}
  rows.forEach((s) => {
    if (s?.submissionId == null) return
    const k = String(s.submissionId)
    const prev = m[k]
    if (!prev || Number(s.snapshotId) > Number(prev.snapshotId)) m[k] = s
  })
  snapMap.value = m
}

async function loadColleges() {
  try {
    const res = await listCollege({ pageNum: 1, pageSize: 999 })
    colleges.value = res.rows || []
  } catch (e) {
    // 学院下拉拿不到不影响主流程（筛选退化为不可用），不弹全局错误
    colleges.value = []
  }
}

/** 行内定格 —— 二次确认后调 freeze，成功后重载（要更新定格状态与版本号） */
function handleFreezeRow(row) {
  if (row?.submissionId == null) return
  const existing = snapOf(row.submissionId)
  const target = `#${row.submissionId}（${row.majorName || '专业 #' + row.majorId}）`
  const tip = existing
    ? `册子 ${target} 已有快照 ${existing.snapshotVersion || '#' + existing.snapshotId}。\n再定格会生成一个新版本（同一快照日重复定格会被服务端拒绝）。是否继续？`
    : `将把册子 ${target} 当时的评分摘要与参数值打包冻结为快照，冻结后册子内容不可再改。是否继续？`
  proxy.$modal
    .confirm(tip)
    .then(() => {
      freezingId.value = row.submissionId
      return freezeSnapshot(row.submissionId)
    })
    .then((res) => {
      const v = res?.data?.snapshotVersion
      proxy.$modal.msgSuccess(v ? `已定格快照 ${v}` : '冻结成功')
      return loadSubmissions()
    })
    .catch(() => {})
    .finally(() => {
      freezingId.value = null
    })
}

function formatDateTime(v) {
  if (!v) return '—'
  return String(v).replace('T', ' ').slice(0, 16)
}

/* ==================== ② 快照记录（原逻辑） ==================== */

const snapshotList = ref([])
const freezeOpen = ref(false)
const detailOpen = ref(false)
const freezeLoading = ref(false)
/* ---- 完整性校验（后端 2026-11-02 新增 /sztb/snapshot/verify 系列） ---- */
const verifyOpen = ref(false)
const verifyLoading = ref(false)
const verifyingId = ref(null)
const verifyResult = ref(null)
const batchVerifyOpen = ref(false)
const batchVerifyLoading = ref(false)
const batchResult = ref(null)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const multiple = ref(true)
const total = ref(0)
const detail = ref({})

const data = reactive({
  freezeForm: { submissionId: undefined },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    batchId: undefined,
    majorId: undefined,
    submissionId: undefined,
    snapshotVersion: undefined
  },
  freezeRules: {
    submissionId: [{ required: true, message: '提报册不能为空', trigger: 'change' }]
  }
})

const { queryParams, freezeForm, freezeRules } = toRefs(data)

const prettyPayload = computed(function () {
  const raw = detail.value.payloadJson
  if (!raw) {
    return '（无载荷）'
  }
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch (e) {
    return raw
  }
})

/** 查询快照列表 */
function getList() {
  loading.value = true
  listSnapshot(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    snapshotList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    snapshotList.value = []
    total.value = 0
    loading.value = false
  })
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.submissionId)
  multiple.value = !selection.length
}

/**
 * 查看快照载荷。两个 tab 的行结构不同，取 ID 口径必须分开：
 *   ① 快照记录行 —— `snapshotId` 就是这条快照本身（且有 snapshotVersion），直接用；
 *   ② 册子行 —— 带的 `snapshotId` 是册子上回填的指向，同一册子跨日会有多条快照，
 *      所以优先用映射里的**最新**一条，保证「列上写 v20261201、点开也是它」。
 */
function handleDetail(row) {
  if (!row) return
  const sid =
    row.snapshotVersion != null
      ? row.snapshotId
      : snapOf(row.submissionId)?.snapshotId ?? row.snapshotId
  if (sid == null) return
  getSnapshot(sid).then(response => {
    detail.value = response.data || {}
    detailOpen.value = true
  })
}

/* ---------------- 完整性校验（2026-11-02 后端新增） ----------------
 * 后端把 payload_json 原文重算 SHA-256 与登记值比对，这是防篡改机制唯一的「对账」动作。
 * 五种状态要分开展示：混成一个「成功/失败」会误导 —— LEGACY 不是不一致，
 * 而是当年 json 列类型把字节重排了，无法判定真伪。
 */

/** 状态 → 文案 */
const VERIFY_LABEL = {
  MATCH: '一致 · 存证未被改动',
  MISMATCH: '不一致 · 存证可能已被改动',
  LEGACY: '早期格式 · 无法判定真伪',
  NO_HASH: '未登记哈希 · 无法比对',
  NO_PAYLOAD: '载荷为空 · 快照形同虚设'
}

function verifyLabel(status) {
  return VERIFY_LABEL[status] || status || '未知状态'
}

/** 状态 → el-alert 类型：LEGACY / NO_HASH 是中性的「说明」，不该用错误红 */
function verifyAlertType(status) {
  if (status === 'MATCH') return 'success'
  if (status === 'LEGACY') return 'info'
  if (status === 'NO_HASH') return 'warning'
  return 'error'
}

/** 单条校验 */
function handleVerify(row) {
  const sid = row?.snapshotId
  if (sid == null) return
  verifyResult.value = null
  verifyOpen.value = true
  verifyLoading.value = true
  verifyingId.value = sid
  verifySnapshot(sid).then(res => {
    verifyResult.value = res.data || null
  }).catch(() => {
    verifyResult.value = null
  }).finally(() => {
    verifyLoading.value = false
    verifyingId.value = null
  })
}

/** 批量校验：查询区选了批次就只校验该批次，否则全量（可能较慢，先确认） */
function handleVerifyBatch() {
  const batchId = queryParams.value.batchId
  const run = scope => {
    batchResult.value = null
    batchVerifyOpen.value = true
    batchVerifyLoading.value = true
    verifySnapshots(batchId).then(res => {
      batchResult.value = res.data || null
      const bad = (batchResult.value?.mismatch || 0) + (batchResult.value?.noPayload || 0)
      if (bad > 0) {
        proxy.$modal.msgWarning(`发现 ${bad} 条异常快照，详情见弹窗`)
      } else {
        proxy.$modal.msgSuccess(`已校验 ${batchResult.value?.total || 0} 条，未发现不一致`)
      }
      void scope
    }).catch(() => {
      batchResult.value = null
    }).finally(() => {
      batchVerifyLoading.value = false
    })
  }
  if (batchId != null) {
    run(`batch:${batchId}`)
    return
  }
  proxy.$modal.confirm('未选择批次将校验全部快照，数据量大时耗时较长。是否继续？').then(() => {
    run('全部')
  }).catch(() => {})
}

/** 打开冻结弹窗（按 ID 冻结，快捷入口） */
function handleFreeze() {
  freezeForm.value = { submissionId: undefined }
  freezeOpen.value = true
  proxy.resetForm('freezeRef')
}

/** 提交冻结 */
function submitFreezeForm() {
  proxy.$refs['freezeRef'].validate(valid => {
    if (!valid) {
      return
    }
    freezeLoading.value = true
    freezeSnapshot(freezeForm.value.submissionId).then(() => {
      proxy.$modal.msgSuccess('冻结成功')
      freezeOpen.value = false
      freezeLoading.value = false
      getList()
      loadSubmissions()
    }).catch(() => {
      freezeLoading.value = false
    })
  })
}

/** 解除冻结 */
function handleUnfreeze() {
  const submissionIds = ids.value
  proxy.$modal.confirm('解除冻结将删除最新快照并恢复册子可修改状态，属高危回退操作。是否继续？').then(function () {
    return Promise.all(submissionIds.map(function (id) {
      return unfreezeSnapshot(id)
    }))
  }).then(() => {
    getList()
    loadSubmissions()
    proxy.$modal.msgSuccess('已解除冻结')
  }).catch(() => {})
}

loadSubmissions()
loadColleges()
getList()
loadSubmissionOptions()
initOptionSources()
</script>

<style lang="scss" scoped>
.snap-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 12px;
  }
}

.mb12 {
  margin-bottom: 12px;
}

.f-college {
  width: 190px;
}

.f-state {
  width: 130px;
}

.f-kw {
  width: 220px;
}

.count-text {
  margin-left: auto;
  font-size: 13px;
  color: var(--mju-text-muted);
}

.cell-id {
  font-family: Consolas, Monaco, monospace;
  color: var(--mju-text-muted);
}

/* 版本号日期 ≠ 实际冻结日的行（见 isVersionDayOff 注释） */
.ver-off {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  color: var(--el-color-warning, #ff7d00);
  cursor: help;

  .el-icon {
    font-size: 12px;
  }
}

.cell-sub {
  font-size: 11px;
  color: var(--mju-text-muted);
  margin-top: 2px;
}

.foot-note {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.hash-text {
  font-family: Consolas, Monaco, monospace;
  font-size: 12px;
  word-break: break-all;
}

.muted {
  color: var(--mju-text-muted);
  font-size: 12px;
}

/* 批量校验汇总：六个数字并排，异常项单独着色（一致用绿，不一致/空载荷用红） */
.verify-sum {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
}

.sum-item {
  flex: 1 1 100px;
  min-width: 100px;
  padding: 10px 12px;
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 8px;
  background: #fafbfd;
  text-align: center;

  .sum-num {
    display: block;
    font-size: 20px;
    font-weight: 700;
    line-height: 1.3;
    color: var(--mju-text-primary);
  }

  .sum-label {
    font-size: 12px;
    color: var(--mju-text-muted);
  }

  &.is-ok .sum-num {
    color: var(--el-color-success, #67c23a);
  }

  &.is-bad {
    border-color: var(--el-color-danger-light-5, #fab6b6);
    background: var(--el-color-danger-light-9, #fef0f0);

    .sum-num {
      color: var(--el-color-danger, #f56c6c);
    }
  }
}

/* 「快照载荷」弹窗的 label 不换行
   ★ 三件事必须一起做，缺一仍会出问题：
     1) label-width 给 label 列一个固定宽度（EP 在 border 模式下把它写成 th 的 inline width）；
     2) white-space:nowrap 把该列的 min-content 顶到整词宽度 —— 只做 1 的话，
        右侧「载荷哈希」是 64 位十六进制串（max-content ≈ 460px），
        el-descriptions 默认 table-layout:auto 会按 max-content 比例压缩各列，
        label 列被压到 77px → 「快照版本」拆成「快照版 / 本」（实测复现）；
     3) table-layout:fixed 把列宽变成确定的：首行两个 label 各 96px，
        剩下 528px 均分给两列内容（各 264px）。
        不锁 fixed 的话「冻结时间」的值会被哈希列挤成两行（2026-09-30 / 03:01:34）。 */
.payload-desc {
  :deep(.el-descriptions__table) {
    table-layout: fixed;
  }

  :deep(.el-descriptions__label) {
    white-space: nowrap;
  }
}

.payload-view {
  max-height: 420px;
  overflow: auto;
  padding: 12px;
  margin: 0;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  font-size: 12px;
  line-height: 1.6;
}
</style>
