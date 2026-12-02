<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">审定结论</h2>
      </div>
      <p class="mju-head-sub">
        教务处口径 · 汇总各学院已通过学院初审的册子，逐本计算规则分
      </p>
    </div>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Document /></el-icon></span>
        <span class="card-title">审定结论</span>
      </div>
    <el-tabs v-model="activeTab" class="verdict-tabs">
      <!-- ============ ① 学院初审通过册子（逐行算规则分） ============ -->
      <el-tab-pane :label="`学院初审通过册子 (${pendingCount})`" name="pending">
        <el-form :inline="true" class="filter-card">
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
          <el-form-item label="规则分状态">
            <el-select v-model="subQuery.calcState" class="f-state">
              <el-option label="全部" value="all" />
              <el-option label="未计算" value="undone" />
              <el-option label="已计算" value="done" />
            </el-select>
          </el-form-item>
          <el-form-item label="关键字">
            <el-input
              v-model="subQuery.keyword"
              placeholder="册子编码 / 专业 / 提报册ID"
              clearable
              class="f-kw"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" :loading="subLoading" @click="loadBoard">
              刷新
            </el-button>
          </el-form-item>
          <span class="count-text">共 {{ filteredSubmissions.length }} / {{ submissions.length }} 本</span>
        </el-form>

        <el-alert v-if="subError" type="error" show-icon :closable="false" class="mb12" :title="subError" />

        <el-table
          v-loading="subLoading"
          :data="pagedSubmissions"
          stripe
          size="small"
          :empty-text="subEmptyText"
        >
          <!-- ★ 2026-11-03：本表原先没有 ID 列，按「列表统一带序号」的口径在最前面补一列 -->
          <el-table-column label="序号" type="index" :index="seqIndex(subPage)" width="62" align="center" />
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
          <el-table-column label="快照状态" width="130" align="center">
            <template #default="{ row }">
              <template v-if="snapOf(row.submissionId)">
                <el-tag size="small" type="success" effect="plain">
                  {{ snapOf(row.submissionId).snapshotVersion || '已定格' }}
                </el-tag>
                <div class="cell-sub">{{ formatDateTime(snapOf(row.submissionId).frozenAt) }}</div>
              </template>
              <el-tag v-else size="small" type="info" effect="plain">未定格</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="规则分状态" width="130" align="center">
            <template #default="{ row }">
              <template v-if="ruleOf(row.submissionId)">
                <el-tag size="small" type="primary">档 {{ ruleOf(row.submissionId).ruleLevel ?? '—' }}</el-tag>
                <div class="cell-sub">{{ formatDateTime(ruleOf(row.submissionId).calcTime) }}</div>
              </template>
              <el-tag v-else size="small" type="warning" effect="plain">未计算</el-tag>
            </template>
          </el-table-column>
          <!-- ★ 2026-11-01：操作列 fixed="right" —— 本表横向列多，滚到右侧看状态字段时
               操作按钮会跟着滚出视口，得再滚回来才能点。固定后始终贴右边缘不动。
               原先只挂了 class-name="fixed-width"，全文件并无该 class 的样式定义，等于没生效。 -->
          <el-table-column label="操作" width="196" align="center" fixed="right" class-name="small-padding">
            <template #default="{ row }">
              <div class="op-btns">
                <el-button
                  v-hasPermi="['sztb:verdict:calc']"
                  link
                  type="primary"
                  size="small"
                  :disabled="!canCalc(row)"
                  :loading="calculatingId === row.submissionId"
                  @click="handleCalcRow(row)"
                >
                  计算规则分
                </el-button>

                <el-button
                  v-hasPermi="['sztb:verdict:generate']"
                  link
                  type="primary"
                  size="small"
                  :disabled="!canGenerate(row)"
                  :loading="generatingId === row.submissionId"
                  @click="handleGenerateRow(row)"
                >
                  生成审定
                </el-button>
              </div>
              <div v-if="rowHint(row)" class="cell-sub calc-hint" :class="{ 'is-block': hintBlocked(row) }">
                {{ rowHint(row) }}
              </div>
            </template>
          </el-table-column>
        </el-table>

        <pagination
          v-show="filteredSubmissions.length > 0"
          :total="filteredSubmissions.length"
          v-model:page="subPage.pageNum"
          v-model:limit="subPage.pageSize"
        />
      </el-tab-pane>

      <!-- ============ ② 规则分留痕 ============ -->
      <el-tab-pane label="规则分留痕" name="rule">
        <el-form :model="ruleQuery" ref="ruleQueryRef" :inline="true" class="filter-card">
          <el-form-item label="批次" prop="batchId">
            <el-select v-model="ruleQuery.batchId" placeholder="全部批次" clearable filterable style="width: 210px">
              <el-option v-for="b in batchOptions" :key="b.value" :label="b.label" :value="b.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="专业" prop="majorId">
            <el-select v-model="ruleQuery.majorId" placeholder="全部专业" clearable filterable style="width: 200px">
              <el-option v-for="m in majorOptions" :key="m.value" :label="m.label" :value="m.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="提报册" prop="submissionId">
            <el-select
              v-model="ruleQuery.submissionId"
              placeholder="全部提报册"
              clearable
              filterable
              :loading="submissionOptionsLoading"
              style="width: 260px"
            >
              <el-option v-for="s in submissionOptions" :key="s.value" :label="s.label" :value="s.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="getRuleList">搜索</el-button>
            <el-button icon="Refresh" @click="resetRuleQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="Calculator" @click="handleCalcRuleScore" v-hasPermi="['sztb:verdict:calc']">按ID计算规则分</el-button>
          </el-col>
        </el-row>

        <el-table v-loading="ruleLoading" :data="ruleList">
          <el-table-column label="序号" type="index" :index="seqIndex(ruleQuery)" align="center" width="70" />
          <el-table-column label="批次" align="center" width="280" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.batchName || scope.row.batchId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="专业" align="center" width="200" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.majorName || scope.row.majorId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="提报册ID" align="center" prop="submissionId" width="100" />
          <el-table-column label="快照ID" align="center" prop="snapshotId" width="90" />
          <el-table-column label="师资" align="center" prop="facultyLevel" width="70" />
          <el-table-column label="课程" align="center" prop="courseLevel" width="70" />
          <el-table-column label="实训" align="center" prop="trainingLevel" width="70" />
          <el-table-column label="企业合作" align="center" prop="enterpriseLevel" width="90" />
          <el-table-column label="成本" align="center" prop="costLevel" width="70" />
          <el-table-column label="规则档位" align="center" prop="ruleLevel" width="100">
            <template #default="scope">
              <el-tag type="primary" size="small">{{ scope.row.ruleLevel }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="量表版本" align="center" prop="scaleVersion" width="110" />
          <el-table-column label="参数版本" align="center" prop="paramVersion" width="150" />
          <el-table-column label="计算时间" align="center" prop="calcTime"  />
        </el-table>

        <pagination v-show="ruleTotal > 0" :total="ruleTotal" v-model:page="ruleQuery.pageNum" v-model:limit="ruleQuery.pageSize" @pagination="getRuleList" />
      </el-tab-pane>

      <el-tab-pane label="审定记录" name="verdict">
        <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="filter-card">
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
              <el-option v-for="s in submissionOptions" :key="s.value" :label="s.label" :value="s.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="审定状态" prop="verdictStatus">
            <el-select v-model="queryParams.verdictStatus" placeholder="请选择审定状态" clearable style="width: 170px">
              <el-option v-for="dict in eval_verdict_status" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <!-- <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="MagicStick" @click="handleGenerate" v-hasPermi="['sztb:verdict:generate']">生成审定</el-button>
          </el-col>
          <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
        </el-row> -->

        <el-table v-loading="loading" :data="verdictList">
          <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
          <el-table-column label="学年" align="center" width="130" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.yearName || scope.row.yearId || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="批次" align="center" width="170" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.batchName || scope.row.batchId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="专业" align="center" width="120" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.majorName || scope.row.majorId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="学院" align="center" width="150" :show-overflow-tooltip="true">
            <template #default="scope">
              <span>{{ scope.row.collegeName || scope.row.collegeId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="规则档位" align="center" prop="ruleLevel" width="90" />
          <el-table-column label="专家均分档" align="center" prop="expertAvgLevel" width="100" />
          <el-table-column label="加权分" align="center" prop="weightedScore" width="90" />
          <el-table-column label="专家数" align="center" prop="expertCount" width="80" />
          <el-table-column label="L3 类别" align="center" prop="l3Category" width="110">
            <template #default="scope">
              <dict-tag :options="eval_verdict_category" :value="scope.row.l3Category" />
            </template>
          </el-table-column>
          <el-table-column label="系统建议" align="center" prop="sysSuggest" width="110">
            <template #default="scope">
              <dict-tag :options="eval_verdict_category" :value="scope.row.sysSuggest" />
            </template>
          </el-table-column>
          <el-table-column label="最终类别" align="center" prop="finalCategory" width="110">
            <template #default="scope">
              <dict-tag :options="eval_verdict_category" :value="scope.row.finalCategory" />
            </template>
          </el-table-column>
          <el-table-column label="清单类型" align="center" prop="listType" width="130">
            <template #default="scope">
              <dict-tag :options="eval_list_type" :value="scope.row.listType" />
            </template>
          </el-table-column>
          <el-table-column label="审定人" align="center" width="100">
            <template #default="scope">
              <span>{{ scope.row.decisionUserName || scope.row.decisionUserId || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" align="center" prop="verdictStatus" width="120">
            <template #default="scope">
              <dict-tag :options="eval_verdict_status" :value="scope.row.verdictStatus" />
            </template>
          </el-table-column>
          <el-table-column label="调整" align="center" prop="adjustFlag" width="80">
            <template #default="scope">
              <el-tag v-if="scope.row.adjustFlag === '1'" type="warning" size="small">已调整</el-tag>
              <el-tag v-else type="info" size="small">未调整</el-tag>
            </template>
          </el-table-column>
          <!-- ★ 2026-11-01：同「学院初审通过册子」表，操作列固定右边缘（生成决策单 / 详情） -->
          <el-table-column label="操作" align="center" width="186" fixed="right" class-name="small-padding">
            <template #default="scope">
              <div class="op-btns">
                <!-- 「生成决策单」= POST /sztb/output/order/generate/{verdictId}（决策单的起点）。
                     后端唯一业务前置是「审定记录已有最终结论」，故判据镜像成 finalCategory 非空；
                     幂等（同一审定记录只建一单，已有则返回既有），重复点不会重复建单。 -->
                <el-button
                  v-hasPermi="['sztb:order:generate']"
                  link
                  type="primary"
                  :disabled="!scope.row.finalCategory"
                  :loading="orderGeneratingId === scope.row.verdictId"
                  :title="scope.row.finalCategory ? '按本条审定记录生成决策单' : '该审定记录还没有最终结论，不能生成决策单'"
                  @click="handleGenerateOrderRow(scope.row)"
                >
                  生成决策单
                </el-button>
                <el-button link type="primary" icon="View" @click="handleDetail(scope.row)">详情</el-button>
              </div>
            </template>
          </el-table-column>
        </el-table>

        <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
      </el-tab-pane>
    </el-tabs>
    </div>

    <el-dialog title="按提报册ID计算规则分" v-model="calcOpen" width="520px" append-to-body>
      <el-form ref="calcRef" :model="calcForm" :rules="calcRules" label-width="100px">
        <el-form-item label="提报册" prop="submissionId">
          <el-select
            v-model="calcForm.submissionId"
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
          <el-button type="primary" :loading="calcLoading" @click="submitCalcForm">确 定</el-button>
          <el-button @click="calcOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="生成审定记录" v-model="generateOpen" width="520px" append-to-body>
      <el-form ref="generateRef" :model="generateForm" :rules="generateRules" label-width="100px">
        <el-form-item label="提报册" prop="submissionId">
          <el-select
            v-model="generateForm.submissionId"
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
          <el-button type="primary" :loading="generateLoading" @click="submitGenerateForm">确 定</el-button>
          <el-button @click="generateOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="审定详情" v-model="detailOpen" width="760px" append-to-body>
      <el-descriptions class="detail-desc" :column="2" border label-width="96px">
        <el-descriptions-item label="审定ID">{{ detail.verdictId }}</el-descriptions-item>
        <el-descriptions-item label="学年">{{ detail.yearName || detail.yearId || '—' }}</el-descriptions-item>
        <el-descriptions-item label="批次">{{ detail.batchName || detail.batchId }}</el-descriptions-item>
        <el-descriptions-item label="专业">{{ detail.majorName || detail.majorId }}</el-descriptions-item>
        <el-descriptions-item label="学院">{{ detail.collegeName || detail.collegeId }}</el-descriptions-item>
        <el-descriptions-item label="规则档位">{{ detail.ruleLevel }}</el-descriptions-item>
        <el-descriptions-item label="专家均分档">{{ detail.expertAvgLevel }}</el-descriptions-item>
        <el-descriptions-item label="加权分">{{ detail.weightedScore }}</el-descriptions-item>
        <el-descriptions-item label="专家数">{{ detail.expertCount }}</el-descriptions-item>
        <el-descriptions-item label="L3 类别">
          <dict-tag :options="eval_verdict_category" :value="detail.l3Category" />
        </el-descriptions-item>
        <el-descriptions-item label="系统建议">
          <dict-tag :options="eval_verdict_category" :value="detail.sysSuggest" />
        </el-descriptions-item>
        <el-descriptions-item label="最终类别">
          <dict-tag :options="eval_verdict_category" :value="detail.finalCategory" />
        </el-descriptions-item>
        <el-descriptions-item label="清单类型">
          <dict-tag :options="eval_list_type" :value="detail.listType" />
        </el-descriptions-item>
        <el-descriptions-item label="审定状态">
          <dict-tag :options="eval_verdict_status" :value="detail.verdictStatus" />
        </el-descriptions-item>
        <el-descriptions-item label="审定时间">{{ detail.decisionTime }}</el-descriptions-item>
        <el-descriptions-item label="系统建议理由" :span="2">{{ detail.sysSuggestReason }}</el-descriptions-item>
        <el-descriptions-item label="调整理由" :span="2">{{ detail.adjustReason }}</el-descriptions-item>
        <el-descriptions-item label="上年类别">
          <dict-tag :options="eval_verdict_category" :value="detail.prevCategory" />
        </el-descriptions-item>
        <el-descriptions-item label="观察期">{{ detail.observationYears }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup name="VerdictList">
import { listRuleScore, calcRuleScore, listVerdict, getVerdict, generateVerdict } from '@/api/sztb/snapshot/verdict'
// 「生成决策单」：决策单只能由审定记录生成（POST /sztb/output/order/generate/{verdictId}）
import { generateDecisionOrder } from '@/api/sztb/output/decisionOrder'
import { fetchPassedSubmissions } from '@/utils/passedSubmissions'
import { listSnapshot } from '@/api/sztb/snapshot/snapshot'
import { listScore } from '@/api/sztb/expert/score'
import { listCollege } from '@/api/sztb/org/college'
import { useSztbDict } from '@/utils/sztbDict'
import { loadBatchOptions, loadMajorOptions } from '@/utils/optionSources'
import { Document } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_verdict_status, eval_verdict_category, eval_list_type } = useSztbDict('eval_verdict_status', 'eval_verdict_category', 'eval_list_type')

/* 批次 / 专业下拉：规则分留痕与审定记录两个查询区共用，避免手填 ID */
const batchOptions = ref([])
const majorOptions = ref([])

function initOptionSources() {
  loadBatchOptions().then(list => { batchOptions.value = list })
  loadMajorOptions().then(list => { majorOptions.value = list })
}

/* 提报册下拉（算规则分 / 生成审定记录两个弹窗共用）：
 * 口径 = 学院初审已通过的册子（status ∈ {locked, snapshot}），与页面主体同一数据源，
 * 避免用户手填一个根本没通过初审的 submissionId。
 */
const submissionOptions = ref([])
const submissionOptionsLoading = ref(false)

function loadSubmissionOptions() {
  submissionOptionsLoading.value = true
  fetchPassedSubmissions(500).then(({ rows }) => {
    submissionOptions.value = (rows || []).map(s => ({
      value: s.submissionId,
      label: buildSubmissionOptionLabel(s)
    }))
  }).catch(() => {
    submissionOptions.value = []
  }).finally(() => {
    submissionOptionsLoading.value = false
  })
}

/** 提报册下拉文案：专业名 + 学年 + 批次，最少回落到 #ID */
function buildSubmissionOptionLabel(s) {
  const parts = []
  if (s.majorName) parts.push(s.majorName)
  if (s.yearCode) parts.push(s.yearCode)
  if (s.batchName) parts.push(s.batchName)
  if (!parts.length) return `提报册 #${s.submissionId}`
  return `${parts.join(' · ')}（#${s.submissionId}）`
}

/** 默认落在「学院初审通过册子」——教务处在这一页逐本算规则分 */
const activeTab = ref('pending')

/* ================= ① 学院初审通过册子（逐行算规则分） =================
 *
 * 与「快照管理」页同一套口径，故同样按册子台账取数（而不是按快照/留痕记录取数）：
 *   数据源 = `fetchPassedSubmissions()`（= 册子台账里 status ∈ {locked, snapshot} 的册子），
 *   再左连接两张 B 线记录表做状态列：
 *     · listSnapshot   → 快照状态（快照版本 / 定格时间），判据 submissionId 有记录
 *     · listRuleScore  → 规则分状态（规则档位 / 计算时间）
 * ★ 为什么状态列不能只看册子本身：冻结快照**不会改册子 status**（只回填 snapshot_id），
 *   算规则分更不动册子 —— 所以「有没有定格 / 有没有算分」只能去记录表比对。
 */

const colleges = ref([])
const submissions = ref([])
const snapshotMap = ref({})
const ruleScoreMap = ref({})
const verdictMap = ref({})
const scoreCountMap = ref({})
/** 专家评分是否「可据此硬拦」：请求成功 **且** 未被 500 条单页上限截断时才为 true */
const scoreGateReliable = ref(false)
const subLoading = ref(true)
const subError = ref('')
const recordLoadFailed = ref(false)
const recordLoadFailedNames = ref([])
const rawTotal = ref(0)
const calculatingId = ref(null)
const generatingId = ref(null)
/** 行内「生成决策单」的加载态：值是 verdictId（同一时刻只可能有一行在提交） */
const orderGeneratingId = ref(null)
const subQuery = ref({ collegeId: null, calcState: 'all', keyword: '' })
const subPage = reactive({ pageNum: 1, pageSize: 20 })

/** 册子 ID → 该册最新一条快照（同一册子跨日会有多条，只留最新） */
function buildSnapshotMap(rows) {
  const map = {}
  rows.forEach((s) => {
    const key = String(s.submissionId)
    const prev = map[key]
    if (!prev || Number(s.snapshotId) > Number(prev.snapshotId)) map[key] = s
  })
  return map
}

/** 册子 ID → 规则分留痕（后端一册只保留一条，直接覆盖即可） */
function buildRuleScoreMap(rows) {
  const map = {}
  rows.forEach((r) => { map[String(r.submissionId)] = r })
  return map
}

/** 册子 ID → 审定记录（后端一批次一专业只保留一条，直接覆盖即可） */
function buildVerdictMap(rows) {
  const map = {}
  rows.forEach((v) => {
    if (v.submissionId != null) map[String(v.submissionId)] = v
  })
  return map
}

/** 册子 ID → 已提交的专家评分份数（生成审定要拿它算「专家均分」） */
function buildScoreCountMap(rows) {
  const map = {}
  rows.forEach((s) => {
    if (s.submissionId == null) return
    const k = String(s.submissionId)
    map[k] = (map[k] || 0) + 1
  })
  return map
}

const snapOf = (submissionId) => (submissionId == null ? null : snapshotMap.value[String(submissionId)] || null)
const ruleOf = (submissionId) => (submissionId == null ? null : ruleScoreMap.value[String(submissionId)] || null)
const verdictOf = (submissionId) => (submissionId == null ? null : verdictMap.value[String(submissionId)] || null)
const scoreCountOf = (submissionId) => (submissionId == null ? 0 : scoreCountMap.value[String(submissionId)] || 0)

/** 是否已定格：优先看留痕表，回落到册子自身回填的 snapshotId */
function isFrozen(row) {
  return !!(snapOf(row?.submissionId) || row?.snapshotId != null)
}

/** 能否算规则分 —— 镜像后端 calcRuleScore 的两条前置校验 */
function canCalc(row) {
  return isFrozen(row) && !ruleOf(row?.submissionId)
}

/**
 * 能否生成审定 —— 镜像后端 `EvalVerdictServiceImpl.generateVerdict` 的四条前置校验：
 *   ① 已冻结快照（latestSnapshot != null）
 *   ② 已计算规则分（rule != null）
 *   ③ 该册还没有审定记录（一批次一专业只能一条）
 *   ④ 有「有效专家评分」（eval_score.score_status='submitted' 且所属分配单 is_final_flag='1'）
 *
 * ★★ 第 ④ 条只做**单向**镜像：前端 `listScore` 拿不到 `is_final_flag`
 *   （`EvalScoreQueryDto` 没有该过滤项），所以**能确定「一份已提交评分都没有」⇒ 终评均分必然为空
 *   ⇒ 后端必定拒绝**，这条可以硬拦；反之「有已提交评分」不等于「有终评评分」，
 *   这时放行、让后端报错。绝不反过来猜，否则会假性禁用按钮。
 * ★ 截断或请求失败时 `scoreGateReliable=false` ⇒ 该条不参与判断（只提示不拦），
 *   避免把「没查到」误当「没有」而整列按钮变灰。
 */
function canGenerate(row) {
  if (!isFrozen(row)) return false
  if (!ruleOf(row?.submissionId)) return false
  if (verdictOf(row?.submissionId)) return false
  if (scoreGateReliable.value && scoreCountOf(row?.submissionId) === 0) return false
  return true
}

/**
 * 操作列下方那一行说明（两个按钮共用一条，按「下一步该做什么」报）。
 *
 * 生成审定的前置是计算规则分的**超集**（快照 → 规则分 → 无审定 → 有终评评分），
 * 两条 hint 并列会把同一件事说两遍，故合并。
 */
function rowHint(row) {
  const sid = row?.submissionId
  if (!isFrozen(row)) return '未定格快照：请先到「快照管理」定格'
  if (!ruleOf(sid)) return '规则分 = 能力表五维自评加权（不依赖专家评分）'
  if (verdictOf(sid)) return '已生成审定记录，一批次一专业只能有一条'
  if (scoreGateReliable.value && scoreCountOf(sid) === 0) return '暂无已提交的专家评分，审定要算终评专家均分'
  if (!scoreGateReliable.value) return '专家评分份数未校验（接口失败或被截断），以提交后的报错为准'
  return `可生成审定：当前 ${scoreCountOf(sid)} 份已提交评分，加权后划三类`
}

/** hint 变红的判据：这一步（规则分 / 审定）确实都做不了；已全部完成的行保持灰字 */
function hintBlocked(row) {
  return !verdictOf(row?.submissionId) && !canCalc(row) && !canGenerate(row)
}

/** 顶部告警标题：点名是哪几个接口失败（别让用户猜） */
const recordLoadFailedTitle = computed(() => {
  const names = recordLoadFailedNames.value
  return names.length ? `${names.join(' / ')}加载失败` : '附属记录加载失败'
})

const filteredSubmissions = computed(() => {
  const q = subQuery.value
  const kw = (q.keyword || '').trim().toLowerCase()
  return submissions.value.filter((r) => {
    if (q.collegeId != null && String(r.collegeId) !== String(q.collegeId)) return false
    if (q.calcState === 'done' && !ruleOf(r.submissionId)) return false
    if (q.calcState === 'undone' && ruleOf(r.submissionId)) return false
    if (kw) {
      const hay = [r.submissionId, r.submissionCode, r.majorName, r.collegeName, r.batchName]
        .map((v) => String(v ?? '').toLowerCase())
        .join(' ')
      if (!hay.includes(kw)) return false
    }
    return true
  })
})

const pagedSubmissions = computed(() => {
  const start = (subPage.pageNum - 1) * subPage.pageSize
  return filteredSubmissions.value.slice(start, start + subPage.pageSize)
})

/** tab 上的待办数 = 学院初审已通过但还没算规则分的本数 */
const pendingCount = computed(() => submissions.value.filter((r) => !ruleOf(r.submissionId)).length)

/** 单页上限的兜底提示：命中数超了会被截断，别让用户以为「就这么多」（取数时算好） */
const truncated = ref(false)

const subEmptyText = computed(() => {
  if (subError.value) return '册子台账加载失败'
  if (!submissions.value.length) return '暂无已通过学院初审的册子'
  return '当前筛选条件下没有册子'
})

function formatDateTime(v) {
  if (!v) return '—'
  return String(v).replace('T', ' ').slice(0, 19)
}

/**
 * 拉取册子台账 + 四张附属记录表 + 学院下拉（全成功才清告警，任一失败都要点名）。
 *
 * ★ 附属记录 = 快照 / 规则分留痕 / 审定记录 / 已提交的专家评分。
 *   前两张决定「快照状态」「规则分状态」列，后两张决定「生成审定」按钮能不能点。
 * ★ 审定记录与专家评分单独查（不靠 tab ③ 的分页结果）：tab ③ 带筛选条件且只 10 条/页，
 *   拿它当按钮判据会在翻页/筛选后把按钮误判成「未生成」。
 */
async function loadBoard() {
  subLoading.value = true
  const [passed, snapRes, ruleRes, verdictRes, scoreRes, collegeRes] = await Promise.allSettled([
    fetchPassedSubmissions(),
    listSnapshot({ pageNum: 1, pageSize: 500 }),
    listRuleScore({ pageNum: 1, pageSize: 500 }),
    listVerdict({ pageNum: 1, pageSize: 500 }),
    listScore({ pageNum: 1, pageSize: 500, scoreStatus: 'submitted' }),
    listCollege({ pageNum: 1, pageSize: 999 })
  ])

  const errs = []
  if (passed.status === 'fulfilled') {
    // 服务端已按 status 过滤（locked / snapshot 两态合并），此处不再前端筛
    submissions.value = passed.value.rows
    rawTotal.value = passed.value.total
    truncated.value = passed.value.truncated
    // 「部分失败」与「真没有」分开说 —— 否则用户会把请求失败读成「一本都没有」
    subError.value = passed.value.failed.length
      ? `册子台账部分失败，列表可能不完整`
      : ''
    const maxPage = Math.max(1, Math.ceil(filteredSubmissions.value.length / subPage.pageSize))
    if (subPage.pageNum > maxPage) subPage.pageNum = maxPage
  } else {
    submissions.value = []
    rawTotal.value = 0
    truncated.value = false
    subError.value = '册子台账加载失败：' + (passed.reason?.message || '未知错误')
    errs.push('册子台账')
  }

  if (snapRes.status === 'fulfilled') {
    snapshotMap.value = buildSnapshotMap(snapRes.value?.data?.rows || [])
  } else {
    snapshotMap.value = {}
    errs.push('快照记录')
  }

  if (ruleRes.status === 'fulfilled') {
    ruleScoreMap.value = buildRuleScoreMap(ruleRes.value?.data?.rows || [])
  } else {
    ruleScoreMap.value = {}
    errs.push('规则分留痕')
  }

  if (verdictRes.status === 'fulfilled') {
    verdictMap.value = buildVerdictMap(verdictRes.value?.data?.rows || [])
  } else {
    verdictMap.value = {}
    errs.push('审定记录')
  }

  if (scoreRes.status === 'fulfilled') {
    const rows = scoreRes.value?.data?.rows || []
    const total = Number(scoreRes.value?.data?.total ?? rows.length)
    scoreCountMap.value = buildScoreCountMap(rows)
    // 只有「没失败 + 没被 500 上限截断」时才敢用「0 份评分」去禁用按钮
    scoreGateReliable.value = total <= rows.length
    if (!scoreGateReliable.value) errs.push('专家评分（超 500 条被截断）')
  } else {
    scoreCountMap.value = {}
    scoreGateReliable.value = false
    errs.push('专家评分')
  }

  if (collegeRes.status === 'fulfilled') {
    colleges.value = collegeRes.value?.rows || []
  }

  recordLoadFailedNames.value = errs
  recordLoadFailed.value = errs.length > 0
  subLoading.value = false
}

/** 行内「计算规则分」——写操作，先二次确认再调接口 */
async function handleCalcRow(row) {
  const target = `提报册 #${row.submissionId}${row.majorName ? '（' + row.majorName + '）' : ''}`
  const tip = ruleOf(row.submissionId)
    ? `该册已生成过规则分，后端「一册只保留一条计算留痕」会直接拒绝，确定继续？`
    : `将对 ${target} 以最新快照为输入计算规则分。\n确定执行？`
  try {
    await proxy.$modal.confirm(tip)
  } catch (e) {
    return
  }
  calculatingId.value = row.submissionId
  try {
    await calcRuleScore(row.submissionId)
    proxy.$modal.msgSuccess('规则分计算完成')
    // 写操作后必须回显：重载记录表，规则分状态列才会从「未计算」变成「档 X」
    await Promise.all([loadBoard(), getRuleList()])
  } catch (e) {
    /* 失败提示由 request 拦截器统一弹出 */
  } finally {
    calculatingId.value = null
  }
}

/** 行内「生成审定」——写操作，先二次确认再调接口 */
async function handleGenerateRow(row) {
  const target = `提报册 #${row.submissionId}${row.majorName ? '（' + row.majorName + '）' : ''}`
  const extra = scoreCountOf(row.submissionId)
    ? `当前有 ${scoreCountOf(row.submissionId)} 份已提交评分参与专家均分。`
    : '注意：本册未查到已提交的专家评分，若确实没有终评评分，后端会拒绝生成。'
  const tip = verdictOf(row.submissionId)
    ? '该册已生成过审定记录，确定继续？'
    : `将对 ${target} 生成审定记录，\n`
      + `${extra}\n`
      + '确定执行？'
  try {
    await proxy.$modal.confirm(tip)
  } catch (e) {
    return
  }
  generatingId.value = row.submissionId
  try {
    await generateVerdict(row.submissionId)
    proxy.$modal.msgSuccess('审定记录已生成')
    // 写操作后必须回显：审定状态列 + tab③ 审定记录都要跟着变
    await Promise.all([loadBoard(), getList()])
  } catch (e) {
    /* 失败提示由 request 拦截器统一弹出 */
  } finally {
    generatingId.value = null
  }
}

/**
 * 行内「生成决策单」——决策单的起点，源是**审定记录**（不是提报册）。
 *
 * ★ 前置只镜像后端 `DecisionOrderServiceImpl#generateByVerdict` 的那一条业务校验：
 *   `verdict.finalCategory` 非空（空则报「该审定记录还没有最终结论，不能生成决策单」）。
 *   后端不校验 verdictStatus，前端也不加，避免假性禁用。
 * ★ 幂等：同一审定记录只建一张单，已生成过直接返回既有单据 —— 重复点不会重复建单，
 *   所以这里不需要「已生成过就禁用」的本地判断（本页也拿不到 orderId）。
 * ★ 本页没有决策单相关列，生成后列表无可见变化，故把后端回填的 orderCode 报出来，
 *   用户才知道"点下去到底生成了哪一单"。
 */
async function handleGenerateOrderRow(row) {
  const ctx = [
    row.majorName ? row.majorName : `专业 #${row.majorId}`,
    row.batchName ? row.batchName : `批次 #${row.batchId}`
  ].join(' · ')
  const tip = `将按审定记录 #${row.verdictId}（${ctx}）生成决策单：\n`
    + '同一审定记录只会建一张单，已生成过则直接返回既有单据（幂等）。\n'
    + '确定执行？'
  try {
    await proxy.$modal.confirm(tip)
  } catch (e) {
    return
  }
  orderGeneratingId.value = row.verdictId
  try {
    const res = await generateDecisionOrder(row.verdictId)
    const code = res?.data?.orderCode
    proxy.$modal.msgSuccess(code ? `决策单 ${code} 已生成` : '决策单已生成')
  } catch (e) {
    /* 失败提示由 request 拦截器统一弹出 */
  } finally {
    orderGeneratingId.value = null
  }
}

/* ================= ② 规则分留痕 / ③ 审定记录 ================= */

const ruleList = ref([])
const verdictList = ref([])
const calcOpen = ref(false)
const generateOpen = ref(false)
const detailOpen = ref(false)
const ruleLoading = ref(true)
const calcLoading = ref(false)
const generateLoading = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ruleTotal = ref(0)
const total = ref(0)
const detail = ref({})

const data = reactive({
  calcForm: { submissionId: undefined },
  generateForm: { submissionId: undefined },
  ruleQuery: {
    pageNum: 1,
    pageSize: 10,
    batchId: undefined,
    majorId: undefined,
    submissionId: undefined
  },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    batchId: undefined,
    majorId: undefined,
    submissionId: undefined,
    verdictStatus: undefined
  },
  calcRules: {
    submissionId: [{ required: true, message: '提报册不能为空', trigger: 'change' }]
  },
  generateRules: {
    submissionId: [{ required: true, message: '提报册不能为空', trigger: 'change' }]
  }
})

const { ruleQuery, queryParams, calcForm, generateForm, calcRules, generateRules } = toRefs(data)

/**
 * 三张表的序号各自按自己的分页器算（见全局 `seqIndex`，`utils/tableIndex.js`）：
 *   · 册子表    前端切片分页（`pagedSubmissions`）→ `seqIndex(subPage)`
 *   · 规则分留痕 服务端分页 → `seqIndex(ruleQuery)`
 *   · 审定记录  服务端分页 → `seqIndex(queryParams)`
 * ★ 2026-11-03：三张表都不再展示「审定ID / 留痕ID」这类内部主键——
 *   对业务老师没有信息量，还容易被当成册子编号读。
 */


/** 查询规则分列表 */
function getRuleList() {
  ruleLoading.value = true
  return listRuleScore(ruleQuery.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    ruleList.value = page.rows || []
    ruleTotal.value = page.total || 0
    // 留痕表同时是「规则分状态」列的数据源之一，这里顺带刷新映射
    if (ruleList.value.length) ruleScoreMap.value = { ...ruleScoreMap.value, ...buildRuleScoreMap(ruleList.value) }
    ruleLoading.value = false
  }).catch(() => {
    ruleList.value = []
    ruleTotal.value = 0
    ruleLoading.value = false
  })
}

/** 查询审定记录列表 */
function getList() {
  loading.value = true
  listVerdict(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    verdictList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    verdictList.value = []
    total.value = 0
    loading.value = false
  })
}

/** 重置规则分查询条件 */
function resetRuleQuery() {
  proxy.resetForm('ruleQueryRef')
  ruleQuery.value.pageNum = 1
  getRuleList()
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

/** 查看审定详情 */
function handleDetail(row) {
  getVerdict(row.verdictId).then(response => {
    detail.value = response.data || {}
    detailOpen.value = true
  })
}

/** 打开「按ID计算规则分」弹窗 */
function handleCalcRuleScore() {
  calcForm.value = { submissionId: undefined }
  calcOpen.value = true
  proxy.resetForm('calcRef')
}

/** 提交计算规则分 */
function submitCalcForm() {
  proxy.$refs['calcRef'].validate(valid => {
    if (!valid) {
      return
    }
    calcLoading.value = true
    calcRuleScore(calcForm.value.submissionId).then(() => {
      proxy.$modal.msgSuccess('规则分计算完成')
      calcOpen.value = false
      calcLoading.value = false
      getRuleList()
      loadBoard()
    }).catch(() => {
      calcLoading.value = false
    })
  })
}

/** 打开生成审定弹窗 */
function handleGenerate() {
  generateForm.value = { submissionId: undefined }
  generateOpen.value = true
  proxy.resetForm('generateRef')
}

/** 提交生成审定 */
function submitGenerateForm() {
  proxy.$refs['generateRef'].validate(valid => {
    if (!valid) {
      return
    }
    generateLoading.value = true
    generateVerdict(generateForm.value.submissionId).then(() => {
      proxy.$modal.msgSuccess('审定记录已生成')
      generateOpen.value = false
      generateLoading.value = false
      getList()
    }).catch(() => {
      generateLoading.value = false
    })
  })
}

loadBoard()
getRuleList()
getList()
loadSubmissionOptions()
initOptionSources()
</script>

<style lang="scss" scoped>
.verdict-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 16px;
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

.cell-sub {
  font-size: 11px;
  color: var(--mju-text-muted);
  margin-top: 2px;
}

/* 操作列里的说明：可用状态是灰字，被前置挡住时变红字 */
.calc-hint {
  line-height: 1.4;
}

.calc-hint.is-block {
  color: var(--el-color-danger);
}

/* 操作列两个按钮同行。EP 给相邻 el-button 默认加 12px margin-left，
   与 gap 叠加会撑破 196px 列宽 → 统一归零后用 gap 控制间距 */
.op-btns {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  flex-wrap: wrap;

  :deep(.el-button + .el-button) {
    margin-left: 0;
  }
}

.foot-note {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

/* 「审定详情」弹窗 label 不换行：label-width 定宽 + nowrap + fixed 锁列宽，
   否则右侧长文本会按 max-content 把 label 列压窄（同快照载荷弹窗的坑） */
.detail-desc {
  :deep(.el-descriptions__table) {
    table-layout: fixed;
  }

  :deep(.el-descriptions__label) {
    white-space: nowrap;
  }
}
</style>
