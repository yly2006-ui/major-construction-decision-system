<!-- 划分结果审定（原型见 mvp/web/src/views/Verdict.vue）
     数据源：模块 06 快照与审定（docs/module/MODULE-06-DESCRIPTION.md §3.2 / §4.2 / §4.3）
     注：L1 红线预扫描与滞回带已在 1.0 砍除（l1_* / hysteresis_note 列留表不消费），故不展示。

     ★ 本页是「双闸门」的**共同入口**，两个角色各做一层（2026-10-05 明确）：
         · 学院管理员（102）：顶栏「划分结果审定」进来，做第一层 college 学院初审
           （通过 → office_audit 送教务处；退回 → 打回 college_audit）
         · 教务处（107）：做第二层 office 教务处审定（通过即 approved，可调整最终类别）
       ⇒ 闸门选项、「调整最终类别」区块、默认闸门都按角色与当前状态收窄，
         后端 `submitGateAudit` 只判状态不判角色，这一层约束只能在前端做。

     ★ 顺序铁律（2026-10-05 补）：**教务处审定必须在学院初审通过之后**。
       college 层只认 draft / college_audit；office 层只认 office_audit（= 学院已初审通过）。
       前端三处同判据（均出自 `gateBlockReason`，单一真源，别各处抄一份）：
         · 列表「审定状态」列下方小字提示（如「待学院初审」），鼠标悬停出完整原因
         · 行内「审定处置」按钮 title + 点击拦截：学院没过就弹「学院还没审定…」并**不开弹窗**
         · 弹窗内 `gateOrderOk` 顶部 warning + 提交按钮置灰（并发下状态被他人变更时的兜底）
       ⚠ 后端硬校验同样只判状态（实测越级提交被 500 拒），所以前端只做「提前说清」，
         不是唯一防线。
     后台权限现状（2026-10-05 实测 `roleMenuTreeselect`）：102 持有 verdict:list + gateAudit；
     107 持有 verdict:calc + generate + gateAudit，**缺 verdict:list**（教务处打不开本页列表，
     会在 DataFallbackAlert 里降级 —— 属后端授权缺口，前端兜不住）。
     ⚠ 且 `/sztb/verdict/list` 服务层**无行级收窄**：学院管理员会看到全校审定结论。 -->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">划分结果审定</h2>
      </div>
    </div>

    <DataFallbackAlert :show="degraded" />

    <div class="page-card filter-card filters">
      <el-select v-model="filterBatchId" placeholder="按批次" clearable style="width: 300px; margin-right: 12px"
        @change="onBatchChange">
        <el-option v-for="b in batchOptions" :key="b.batchId" :label="batchLabel(b)" :value="b.batchId" />
      </el-select>
      <el-select v-model="filterCategory" placeholder="按 L3 类别" clearable style="width: 160px; margin-right: 12px">
        <el-option v-for="d in eval_verdict_category" :key="d.value" :label="d.label" :value="d.value" />
      </el-select>
      <el-select v-model="filterStatus" placeholder="按审定状态" clearable style="width: 170px; margin-right: 12px">
        <el-option v-for="d in eval_verdict_status" :key="d.value" :label="d.label" :value="d.value" />
      </el-select>
      <el-input v-model="search" placeholder="搜索批次ID / 专业ID" style="width: 220px" clearable />
      <span class="filters-count">共 {{ filtered.length }} / {{ list.length }} 条</span>
    </div>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon>
            <List />
          </el-icon></span>
        <span class="card-title">审定结果列表</span>
      </div>
      <el-table :data="filtered" border v-loading="loading" highlight-current-row :empty-text="emptyText"
        style="width: 100%" @row-click="openDetail">
        <el-table-column label="序号" type="index" width="62" align="center" />
        <el-table-column label="批次" width="180" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.batchName || row.batchId }}</template>
        </el-table-column>
        <el-table-column label="专业" width="130" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.majorName || row.majorId }}</template>
        </el-table-column>
        <el-table-column label="学院" width="160" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.collegeName || row.collegeId }}</template>
        </el-table-column>
        <el-table-column prop="ruleLevel" label="规则档位" width="100" />
        <el-table-column prop="expertAvgLevel" label="专家均分档" width="110" />
        <el-table-column label="加权分" width="100">
          <template #default="{ row }">{{ row.weightedScore ?? '—' }}</template>
        </el-table-column>
        <el-table-column prop="expertCount" label="专家数" width="90" align="center" />
        <el-table-column label="L3 类别" width="120">
          <template #default="{ row }">
            <dict-tag :options="eval_verdict_category" :value="row.l3Category" />
          </template>
        </el-table-column>
        <el-table-column label="最终类别" width="120">
          <template #default="{ row }">
            <dict-tag :options="eval_verdict_category" :value="row.finalCategory" />
          </template>
        </el-table-column>
        <el-table-column label="清单类型" width="140">
          <template #default="{ row }">
            <dict-tag v-if="row.listType" :options="eval_list_type" :value="row.listType" />
            <span v-else class="muted">不进清单</span>
          </template>
        </el-table-column>
        <el-table-column label="审定状态" width="150">
          <template #default="{ row }">
            <dict-tag :options="eval_verdict_status" :value="row.verdictStatus" />
            <!-- 本角色在这行上到底能不能提交：教务处看到的是「待学院初审」，
                 学院管理员看到的是「学院层已完成」（已进教务处那层就不再重复提交） -->
            <div v-if="rowBlockShort(row)" class="row-block-hint" :title="rowAuditBlockReason(row)">
              {{ rowBlockShort(row) }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="审定人" width="110" align="center">
          <template #default="{ row }">
            <span>{{ row.decisionUserName || row.decisionUserId || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="调整" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="String(row.adjustFlag) === '1'" type="warning" size="small">已调整</el-tag>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link @click.stop="openDetail(row)">详情</el-button>
            <!-- 本层不可提交时按钮转灰（但仍可点 —— 点了会弹出完整原因，
                 比 el-button:disabled 更好：原生 disabled 会吞掉 hover 的 title 与 click） -->
            <el-button link :type="rowAuditBlockReason(row) ? 'info' : 'primary'" v-hasPermi="['sztb:verdict:gateAudit']"
              :title="rowAuditBlockReason(row) || '提交闸门审核（学院初审 → 教务处审定）'" @click.stop="openAudit(row)">
              审定处置
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 审定详情 -->
    <el-dialog v-model="detailVisible" :title="detail.verdictId ? `审定详情 · #${detail.verdictId}` : '审定详情'" width="780px">
      <div v-loading="detailLoading">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="批次">{{ detail.batchName || detail.batchId }}</el-descriptions-item>
          <el-descriptions-item label="专业">{{ detail.majorName || detail.majorId }}</el-descriptions-item>
          <el-descriptions-item label="学院">{{ detail.collegeName || detail.collegeId }}</el-descriptions-item>
          <!-- <el-descriptions-item label="提报册ID">{{ detail.submissionId }}</el-descriptions-item> -->
          <!-- <el-descriptions-item label="快照ID">{{ detail.snapshotId }}</el-descriptions-item> -->
          <el-descriptions-item label="专家数">{{ detail.expertCount }}</el-descriptions-item>
          <el-descriptions-item label="规则档位">{{ detail.ruleLevel ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="专家均分档">{{ detail.expertAvgLevel ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="加权分">{{ detail.weightedScore ?? '—' }}</el-descriptions-item>
          <el-descriptions-item label="量表/参数版本">
            {{ detail.scaleVersion || '—' }} / {{ detail.paramVersion || '—' }}
          </el-descriptions-item>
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
            <dict-tag v-if="detail.listType" :options="eval_list_type" :value="detail.listType" />
            <span v-else>不进清单</span>
          </el-descriptions-item>
          <el-descriptions-item label="审定状态">
            <dict-tag :options="eval_verdict_status" :value="detail.verdictStatus" />
          </el-descriptions-item>
          <el-descriptions-item label="审定时间">{{ detail.decisionTime || '—' }}</el-descriptions-item>
          <el-descriptions-item label="系统建议理由" :span="2">{{ detail.sysSuggestReason || '—' }}</el-descriptions-item>
          <el-descriptions-item label="调整理由" :span="2">{{ detail.adjustReason || '—' }}</el-descriptions-item>
        </el-descriptions>

        <h4 class="section-title">闸门审核留痕（最新在前）</h4>
        <el-table :data="gateList" border size="small" style="width: 100%">
          <el-table-column label="序号" type="index" width="62" align="center" />
          <el-table-column prop="gateType" label="闸门" width="150">
            <template #default="{ row }">
              <dict-tag :options="eval_gate_type" :value="row.gateType" />
            </template>
          </el-table-column>
          <el-table-column prop="auditResult" label="结果" width="100">
            <template #default="{ row }">
              <dict-tag :options="eval_audit_result" :value="row.auditResult" />
            </template>
          </el-table-column>
          <el-table-column prop="auditorDept" label="审核人所属" width="150">
            <template #default="{ row }">{{ row.auditorDept || row.auditorName || '—' }}</template>
          </el-table-column>
          <el-table-column prop="auditTime" label="审核时间" width="170">
            <template #default="{ row }">{{ row.auditTime || '—' }}</template>
          </el-table-column>
          <el-table-column prop="reason" label="意见" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">{{ row.reason || '—' }}</template>
          </el-table-column>
        </el-table>
        <p v-if="!gateList.length" class="empty-line">暂无闸门审核留痕</p>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button type="primary" v-hasPermi="['sztb:verdict:gateAudit']" @click="openAudit(detail, true)">
          审定处置
        </el-button>
      </template>
    </el-dialog>

    <!-- 审定处置（POST /sztb/verdict/gate/audit） -->
    <el-dialog v-model="auditVisible" title="提交闸门审核" width="620px">
      <!-- 闸门与当前状态不匹配：提前说清，别让用户填完才被后端拒 -->
      <el-alert v-if="!gateOrderOk" type="warning" show-icon :closable="false" style="margin-bottom: 16px"
        :title="gateOrderHint" />

      <el-form :model="auditForm" label-width="110px">
        <el-form-item label="审定记录">
          <span>#{{ auditForm.verdictId }}（批次 {{ auditForm.batchName || auditForm.batchId }} · 专业 {{ auditForm.majorName
            ||
            auditForm.majorId }}）</span>
        </el-form-item>
        <el-form-item label="当前状态">
          <dict-tag :options="eval_verdict_status" :value="auditForm.verdictStatus" />
        </el-form-item>
        <el-form-item label="闸门" required>
          <!-- 单层角色锁死在自己那层：选项已由 gateOptions 收窄，这里再禁用避免误以为能改 -->
          <el-select v-model="auditForm.gateType" placeholder="请选择闸门" style="width: 100%" :disabled="gateLocked">
            <el-option v-for="d in gateOptions" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="审核结果" required>
          <el-radio-group v-model="auditForm.auditResult">
            <el-radio v-for="d in eval_audit_result" :key="d.value" :value="d.value">{{ d.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见" :required="auditForm.auditResult === 'reject'">
          <el-input v-model="auditForm.reason" type="textarea" :rows="3" maxlength="1000" show-word-limit
            :placeholder="auditForm.auditResult === 'reject' ? '退回必须填写意见' : '选填'" />
        </el-form-item>
        <!-- 调整最终类别：教务处（office 层）专属 —— 后端只在 office+pass 时消费它，
             college 层填了也会被静默忽略，故学院管理员与 college 层都不给这个入口 -->
        <template v-if="canAdjustCategory">
          <el-form-item label="调整最终类别">
            <el-select v-model="auditForm.finalCategory" placeholder="不调整则采纳系统建议" clearable style="width: 100%">
              <el-option v-for="d in eval_verdict_category" :key="d.value" :label="d.label" :value="d.value" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="auditForm.finalCategory" label="调整理由" required>
            <el-input v-model="auditForm.adjustReason" type="textarea" :rows="2" maxlength="1000" show-word-limit />
          </el-form-item>
        </template>
      </el-form>

      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" :disabled="!gateOrderOk" @click="submitAudit">
          提交
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="DivisionReview">
import { List } from '@element-plus/icons-vue'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useBusinessData } from '@/composables/useBusinessData'
import { listVerdict, getVerdict, listVerdictGate, auditVerdictGate } from '@/api/sztb/snapshot/verdict'
import { listBatch } from '@/api/sztb/batch/batch'
import useYearStore from '@/store/modules/year'
import useUserStore from '@/store/modules/user'
import { resolveMenuRole, gateLayerForRole } from '@/utils/roleMenu'
import { gateBlockReason as verdictGateBlockReason } from '@/utils/verdictGate'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
const yearStore = useYearStore()
const userStore = useUserStore()

/**
 * 本角色在双闸门里**负责哪一层** —— 双向绑定，各做各的，互不越界。
 *
 *   · college_admin（学院管理员，102）→ `college` 学院初审
 *   · academic      （教务处，107）   → `office`  教务处审定
 *   · 其它（超管 / 系统管理员 / 未识别）→ `''` 不限制，两级都可选（兜底口径）
 *
 * ★ 为什么必须收窄：后端 `submitGateAudit` **不校验「角色 ↔ 闸门」**，只校验闸门顺序
 *   —— college 层要 draft/college_audit，office 层要 office_audit。
 *   而「学院初审通过后」状态恰好就是 office_audit ⇒ 只要持同一枚
 *   `sztb:verdict:gateAudit`，两个角色**都能把对方的层提交掉**：
 *     学院管理员 → 接着提交 office 层（越权，本轮已封堵）
 *     教务处     → 对 draft 状态的记录直接提交 college 层（越权，2026-10-05 补封）
 *   ⇒ 前端是这套「角色 ↔ 闸门」约束的**唯一落点**，别为了「顺手」放开。
 * ★ 数据范围（全院 / 全校）**前端不裁**：与 college/audit 页同口径 ——
 *   范围应由服务层按 college_id 收窄，前端再裁一遍只会与后端漂移。
 *   ⚠ 现状：`EvalVerdictServiceImpl.selectVerdictList` **无行级收窄**，
 *     学院管理员实际能看到全校审定结论（待后端补，见文件头注释）。
 */
const menuRole = computed(() => resolveMenuRole(userStore.roles))
const isCollegeAdmin = computed(() => menuRole.value === 'college')
const isAcademic = computed(() => menuRole.value === 'academic')

/**
 * 本角色唯一可提交的闸门；`''` = 不限制（超管等）
 * ★ 2026-10-08：改调 `roleMenu.js#gateLayerForRole` —— 与 `/gate`（双闸门审核页）
 *   共用同一份口径，避免两页各自 if-else 漂移（后端不判角色，前端是唯一约束点）。
 */
const allowedGate = computed(() => gateLayerForRole(userStore.roles))

/** 闸门是否被角色锁死（单层角色 ⇒ 下拉禁用 + 展示说明） */
const gateLocked = computed(() => !!allowedGate.value)

const { eval_verdict_category, eval_verdict_status, eval_list_type, eval_gate_type, eval_audit_result } = useSztbDict(
  'eval_verdict_category',
  'eval_verdict_status',
  'eval_list_type',
  'eval_gate_type',
  'eval_audit_result'
)

// 1.0 双层闸门只认 college（学院初审）/ office（教务处审定）；
// college_cross 字典值按设计稿保留，供留痕里历史记录正常渲染，但不作为可选闸门
//
// ★ 再按角色收窄（allowedGate）：学院管理员只出 college、教务处只出 office。
//   若两级全开，两个角色都能把对方的层提交掉（后端只判状态、不判角色，
//   见上方 allowedGate 注释）。⇒ 这里是「角色 ↔ 闸门」的唯一约束点，别放开。
const gateOptions = computed(() => {
  const all = (eval_gate_type.value || []).filter((d) => d.value === 'college' || d.value === 'office')
  return allowedGate.value ? all.filter((d) => d.value === allowedGate.value) : all
})

// ---------- 批次维度 ----------
// ★ 必须带批次：`eval_verdict` 不带批次维度时，本页会把**全库全学年**的审定记录平铺出来
//   （历史归档批次、手工测试批次都会混进来），于是与「批次管理」里正在审定的批次对不上。
//   默认落在当前学年最新批次上；清空选择 = 查看全部（后端 batchId 为空即不过滤）。
const batchOptions = ref([])
const filterBatchId = ref(null)

/** 批次下拉文案：批次号 + 规范名（单看 batchName 认不出是哪个批次） */
function batchLabel(b) {
  const code = b.batchCode || ''
  const name = b.batchName || ''
  if (code && name) return `${code} · ${name}`
  return code || name || `#${b.batchId}`
}

/** 传给后端的 batchId；未选 / 清空时不传（el-select clearable 会把值置为空串） */
const batchIdParam = computed(() =>
  filterBatchId.value === '' || filterBatchId.value == null ? undefined : filterBatchId.value
)

/**
 * 默认落点：优先「进行中的批次」（stage 非 archived）里最新那个，全归档时退回最新批次。
 *
 * ★ 为什么不直接取列表第一行：学年未限定（顶部学年接口 403 / 尚未就位）时 `listBatch`
 *   会把**跨学年**的批次一起返回（实测 6 条里混着 2025-2026 的验证批次），
 *   那时第一行是个早已归档的旧批次，默认值就跑了。
 */
function pickDefaultBatchId(rows) {
  if (!rows.length) return null
  const active = rows.filter((b) => b.stage && b.stage !== 'archived')
  const pool = active.length ? active : rows
  return pool.reduce(
    (best, b) => (Number(b.batchId) > Number(best.batchId) ? b : best),
    pool[0]
  ).batchId
}

/** 批次下拉取数（A 线平铺信封取 rows；listBatch 已标 yearScope，自动跟随顶部学年） */
async function loadBatches() {
  try {
    const res = await listBatch({ pageNum: 1, pageSize: 200 })
    const rows = res.rows || []
    batchOptions.value = rows
    // 已选批次仍在下拉里则保留，否则落到默认批次
    const stillValid = rows.some((b) => b.batchId === filterBatchId.value)
    if (!stillValid) filterBatchId.value = pickDefaultBatchId(rows)
  } catch (e) {
    batchOptions.value = []
    filterBatchId.value = null
  }
}

/**
 * 等学年 store 真正就位。
 *
 * ★ `yearStore.ensureLoaded()` 在 `loading` 期间被并发调用会**立即 return 而不等待**
 *   （顶部学年切换器通常先发起），此时 `selectedYearId` 还是 null，
 *   `listBatch` 就不会带 yearId —— 批次下拉会跨学年全量。这里补一次等待兜住。
 */
async function ensureYearReady() {
  try {
    await yearStore.ensureLoaded()
    const t0 = Date.now()
    while (!yearStore.loaded && Date.now() - t0 < 4000) {
      await new Promise((r) => setTimeout(r, 100))
    }
  } catch (e) {
    /* 学年不可用（403 角色）→ 不限定学年，后端按全量返回，由默认落点兜住 */
  }
}

/** 切换批次 → 重新取审定记录 */
function onBatchChange() {
  load()
}

// 一次取足（默认 pageSize=10 会把统计口径截断）；后端返回 R<PageResult<T>>
const { data, loading, degraded, load } = useBusinessData(() =>
  listVerdict({ batchId: batchIdParam.value, pageNum: 1, pageSize: 200 })
)

const list = computed(() => {
  const wrapper = data.value
  return (wrapper && wrapper.data && wrapper.data.rows) || []
})

const filterCategory = ref('')
const filterStatus = ref('')
const search = ref('')

const filtered = computed(() =>
  list.value.filter((v) => {
    if (filterCategory.value && v.l3Category !== filterCategory.value) return false
    if (filterStatus.value && v.verdictStatus !== filterStatus.value) return false
    if (search.value) {
      const q = search.value.trim().toLowerCase()
      return (
        String(v.batchName || v.batchId || '').toLowerCase().includes(q) ||
        String(v.majorName || v.majorId || '').toLowerCase().includes(q) ||
        String(v.collegeName || v.collegeId || '').toLowerCase().includes(q)
      )
    }
    return true
  })
)

/** 空态文案：区分「该批次尚无审定记录」与「筛选后无结果」 */
const emptyText = computed(() => {
  if (list.value.length && !filtered.value.length) return '没有符合筛选条件的审定记录'
  return batchIdParam.value ? '该批次暂无审定记录' : '暂无审定记录'
})

// ---------- 详情 ----------
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref({})
const gateList = ref([])

function openDetail(row) {
  if (!row || !row.verdictId) return
  detailVisible.value = true
  detailLoading.value = true
  detail.value = row
  gateList.value = []
  Promise.all([getVerdict(row.verdictId), listVerdictGate(row.verdictId)])
    .then(([verdictRes, gateRes]) => {
      detail.value = (verdictRes && verdictRes.data) || row
      gateList.value = (gateRes && gateRes.data) || []
    })
    .catch(() => {
      gateList.value = []
    })
    .finally(() => {
      detailLoading.value = false
    })
}

// ---------- 审定处置 ----------
const auditVisible = ref(false)
const submitting = ref(false)
const auditForm = ref({
  verdictId: undefined,
  batchId: undefined,
  batchName: '',
  majorId: undefined,
  majorName: '',
  verdictStatus: '',
  gateType: 'college',
  auditResult: 'pass',
  reason: '',
  finalCategory: '',
  adjustReason: ''
})

/** 「调整最终类别」是否可见：教务处（office 层）专属
 *
 * ★ 为什么跟闸门绑而不只看角色：后端只在 `office + pass` 时才解析 formalCheckJson，
 *   college 层即便填了也会被**静默忽略**（finalCategory 不落、adjustFlag 不置位）。
 *   原先无条件显示 ⇒ 用户填完以为改判了、结果什么都没发生。收紧后所见即所生效。 */
const canAdjustCategory = computed(() => !isCollegeAdmin.value && auditForm.value.gateType === 'office')

/** 状态值 → 字典中文（提示语里要报「当前是哪一步」，比裸英文状态值好读） */
function verdictStatusLabel(status) {
  const hit = (eval_verdict_status.value || []).find((d) => d.value === status)
  return hit ? hit.label : status || '未知'
}

/**
 * 闸门顺序判据（本页取词器）—— 判据本体在 `utils/verdictGate.js`。
 *
 * ★ 2026-10-11：抽到公共模块，与「双闸门审核」页（`views/snapshot/gate/index.vue`）共用
 *   同一份实现 —— 本页新增的**批量提交**也要用同一句「为什么不能提交」，
 *   各页各写一份必然漂移（历史上就出过「A 页锁死、B 页两级全开」）。
 *   这里只负责把状态值翻成中文再交给判据（提示语里要报「当前是哪一步」）。
 * ★ 本页四处（列表行提示、按钮 title + 点击拦截、弹窗顶部 warning + 提交置灰）
 *   全调这一个函数，保证「列表说不能提交」与「弹窗说不能提交」永远同一句话。
 */
function gateBlockReason(status, gate) {
  return verdictGateBlockReason(status, gate, verdictStatusLabel)
}

/** 弹窗当前选择的闸门能否提交（= 顶部 warning 是否出现、提交按钮是否可点） */
const auditBlockReason = computed(() => gateBlockReason(auditForm.value.verdictStatus, auditForm.value.gateType))
const gateOrderOk = computed(() => !auditBlockReason.value)

/** 闸门顺序不满足时给用户的阻断说明（弹窗顶部 warning 用） */
const gateOrderHint = computed(() => auditBlockReason.value)

/**
 * 列表行级：本角色在这行上能不能提交本层闸门。
 * ★ 闸门按 `defaultGateFor` 推（单层角色就是他自己那层；超管按状态落合法那层）——
 *   所以超管不会因为「学院那层还没走」被误标阻断，而教务处会在 draft 行上明确看到「待学院初审」。
 */
function rowAuditBlockReason(row) {
  if (!row || row.verdictId == null) return ''
  return gateBlockReason(row.verdictStatus, defaultGateFor(row.verdictStatus))
}

/** 行内短提示（状态列宽度有限，这里只给关键词，完整原因挂 title / 点击时弹出）
 *  ★ 已审定/已发布的记录不挂小字 —— 状态列本身的 tag 已说清，几十行都挂「已完成审定」纯属噪声。
 *    但按钮 title 与点击拦截仍走 rowAuditBlockReason（那是「为什么不能提交」的说明，要留）。 */
function rowBlockShort(row) {
  const reason = rowAuditBlockReason(row)
  if (!reason) return ''
  if (reason.startsWith('该审定已完成')) return ''
  if (reason.startsWith('学院还没审定')) return '待学院初审'
  if (reason.startsWith('学院初审已通过')) return '学院层已完成'
  return '本层不可提交'
}

/**
 * 打开处置弹窗时的默认闸门 —— 先落「本角色那一层」，不限制的角色才按状态推断。
 *   · 学院管理员 / 教务处：直接落 allowedGate（他们各自只有一项）
 *   · 其它（超管等）：状态已是 office_audit ⇒ 落 office（正是该做的那层）；
 *     否则落 college（学院那层还没走完，此时提交 office 也会被后端拒）
 * ★ 与 `gateOrderOk` 同源：默认值必须落在「该状态下合法的那个闸门」上，
 *   否则弹窗一打开就顶着一条 warning，用户还得自己猜该选哪个。
 */
function defaultGateFor(status) {
  if (allowedGate.value) return allowedGate.value
  return status === 'office_audit' ? 'office' : 'college'
}

function openAudit(row, fromDetail) {
  if (!row || !row.verdictId) return
  // ★ 顺序铁律前置拦截：本角色在这行上做不了这一层，就直接说清原因、**不开弹窗**
  //   （弹窗里闸门锁死、提交按钮灰着，等于让用户白填一遍再被拒）
  const blocked = gateBlockReason(row.verdictStatus, defaultGateFor(row.verdictStatus))
  if (blocked) {
    proxy.$modal.msgWarning(blocked)
    return
  }
  if (fromDetail) detailVisible.value = false
  auditForm.value = {
    verdictId: row.verdictId,
    batchId: row.batchId,
    batchName: row.batchName || '',
    majorId: row.majorId,
    majorName: row.majorName || '',
    verdictStatus: row.verdictStatus || '',
    gateType: defaultGateFor(row.verdictStatus),
    auditResult: 'pass',
    reason: '',
    finalCategory: '',
    adjustReason: ''
  }
  auditVisible.value = true
}

function submitAudit() {
  const f = auditForm.value
  if (!f.gateType) {
    proxy.$modal.msgWarning('请选择闸门')
    return
  }
  if (!f.auditResult) {
    proxy.$modal.msgWarning('请选择审核结果')
    return
  }
  // 闸门与当前状态的顺序（与 gateOrderOk 同判据）——前端先拦一道，别让用户填完白提交
  if (!gateOrderOk.value) {
    proxy.$modal.msgWarning(gateOrderHint.value || '当前状态不允许提交该闸门审核')
    return
  }
  if (f.auditResult === 'reject' && !String(f.reason || '').trim()) {
    proxy.$modal.msgWarning('退回必须填写审核意见')
    return
  }
  // ★ 调整类别只在教务处（office 层）生效：college 层即便带上，后端也会静默忽略
  //   （见 canAdjustCategory 注释）⇒ 这里用同一个开关决定要不要发，避免「发了但没生效」
  const adjust = canAdjustCategory.value && f.finalCategory
  if (adjust && !String(f.adjustReason || '').trim()) {
    proxy.$modal.msgWarning('调整类别必须填写调整理由')
    return
  }

  const payload = {
    verdictId: f.verdictId,
    batchId: f.batchId,
    majorId: f.majorId,
    gateType: f.gateType,
    auditResult: f.auditResult,
    reason: String(f.reason || '').trim()
  }
  // 调整类别走 formalCheckJson（契约：{"finalCategory":"xx","adjustReason":"xx"}）
  if (adjust) {
    payload.formalCheckJson = JSON.stringify({
      finalCategory: f.finalCategory,
      adjustReason: String(f.adjustReason || '').trim()
    })
  }

  submitting.value = true
  auditVerdictGate(payload)
    .then(() => {
      proxy.$modal.msgSuccess('审核已提交')
      auditVisible.value = false
      load()
    })
    .catch(() => { })
    .finally(() => {
      submitting.value = false
    })
}

// 批次下拉先就位（含默认选中）再取审定记录；学年切换时页面会被 /redirect 重挂，
// 这里额外 watch switchSeq 以支持原地刷新
onMounted(async () => {
  // 学年先就位：批次下拉走 yearScope，学年未就位会把其它学年的批次也列进来、默认值跑偏
  await ensureYearReady()
  await loadBatches()
  await load()
})

watch(
  () => yearStore.switchSeq,
  async () => {
    filterBatchId.value = null
    await loadBatches()
    load()
  }
)
</script>

<style lang="scss" scoped>
.filters {
  display: flex;
  align-items: center;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.filters-count {
  margin-left: auto;
  font-size: 13px;
  color: var(--mju-text-secondary, #6b7280);
}

.section-title {
  margin: 20px 0 12px;
  font-size: 15px;
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
}

.empty-line {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--mju-text-secondary, #6b7280);
}

/* 闸门被角色锁死时的说明（跟在下拉下面，别撑坏 form-item 行高） */
.gate-locked-hint {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--mju-text-secondary, #6b7280);
}

/* 状态列下方的「本角色能否提交」小字（如「待学院初审」），完整原因在 title 里 */
.row-block-hint {
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.4;
  color: var(--el-color-warning);
  cursor: help;
}

.muted {
  color: var(--mju-text-muted, #9ca3af);
}
</style>
