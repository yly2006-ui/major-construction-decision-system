<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">闸门审定</h2>
      </div>
      <!-- 数据范围说明：学院管理员只看本院。范围由脚本 applyCollegeScope 裁定，
           此处只负责把「你现在看的是哪一片数据」说清楚，避免误以为能看到全校。 -->
      <p v-if="scopeHintText" class="mju-head-sub">{{ scopeHintText }}</p>
    </div>

    <!-- 学院范围未裁定：学院管理员但反查不到本院 → 不展示全校，明确告知原因 -->
    <data-fallback-alert
      :show="scopeFailed"
      title="未能确定当前账号所属学院"
    />

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="批次" prop="batchId">
        <el-select v-model="queryParams.batchId" placeholder="全部批次" clearable filterable style="width: 210px">
          <el-option v-for="b in batchOptions" :key="b.value" :label="b.label" :value="b.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="专业" prop="majorId">
        <!-- 学院管理员的专业下拉只列本院专业：后端不对本接口的专业选项做过筛，
             列出别院专业等于给了「选了必然查空」的假入口 -->
        <el-select
          v-model="queryParams.majorId"
          :placeholder="isCollegeAdmin ? '本院专业' : '全部专业'"
          clearable
          filterable
          style="width: 200px"
        >
          <el-option v-for="m in selectableMajors" :key="m.value" :label="m.label" :value="m.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="审定状态" prop="verdictStatus">
        <el-select v-model="queryParams.verdictStatus" placeholder="请选择审定状态" clearable style="width: 180px">
          <el-option v-for="dict in eval_verdict_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Lock /></el-icon></span>
        <span class="card-title">审定记录</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="CircleCheck" :disabled="single" @click="handleAudit" v-hasPermi="['sztb:verdict:gateAudit']">提交审核</el-button>
      </el-col>
      <el-col :span="1.5">
        <!-- ★ 2026-10-11 新增：批量提交（POST /sztb/verdict/gate/auditBatch）。
             与单条「提交审核」共用 `sztb:verdict:gateAudit` 权限串，后端逐单独立事务、
             允许部分成功。勾选 ≥1 条即可用（单条按钮仍是「恰好 1 条」）。 -->
        <el-button type="primary" plain icon="Finished" :disabled="!selectedRows.length" @click="openBatchAudit"
          v-hasPermi="['sztb:verdict:gateAudit']">批量提交审核{{ selectedRows.length ? '（' + selectedRows.length + '）' : '' }}</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="info" plain icon="Tickets" :disabled="single" @click="handleTrace">审核留痕</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <!-- <el-alert
      type="info"
      show-icon
      :closable="false"
      style="margin-bottom: 12px"
      title="双闸门：学院初审 → 教务处审定"
      :description="gateLayerHint"
    /> -->

    <!-- ★ 2026-10-10：数据源由 verdictList 换成 visibleList —— 学院管理员只出本院行。
         后端 selectVerdictList 已按 sys_user_ext.college_id 收窄，但该列为空时按
         「不受限」放行全校（学院管理员没绑学院 = 看到全校）；本页按 sys_dept.dept_id
         反查的本院再兜一道，见脚本 visibleList / applyCollegeScope。 -->
    <el-table
      ref="tableRef"
      v-loading="loading"
      :data="visibleList"
      :empty-text="emptyText"
      @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="55" align="center" />
      <!-- ★ 2026-11-03：审定ID 不再展示，改「序号」——内部主键对审批人没有信息量，
           却占着一列、还容易被误读成「第 49 册」。序号按分页连续计算（见 indexMethod）。 -->
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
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
      <el-table-column label="加权分" align="center" prop="weightedScore" width="90" />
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
      <el-table-column label="审定状态" align="center" prop="verdictStatus" width="130">
        <template #default="scope">
          <dict-tag :options="eval_verdict_status" :value="scope.row.verdictStatus" />
        </template>
      </el-table-column>
      <el-table-column label="调整理由" align="center" prop="adjustReason" :show-overflow-tooltip="true" />
      <el-table-column label="审定时间" align="center" prop="decisionTime" width="160" />
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog title="提交闸门审核" v-model="auditOpen" width="620px" append-to-body>
      <el-form ref="auditRef" :model="auditForm" :rules="auditRules" label-width="110px">
        <el-form-item label="闸门类型" prop="gateType">
          <!-- ★ 2026-10-08：单层角色锁死在自己那层（选项已由 gateOptions 收窄，
               这里再禁用，避免用户以为能改）——与 division/index.vue 同口径 -->
          <el-select v-model="auditForm.gateType" placeholder="请选择闸门类型" style="width: 100%" :disabled="gateLocked">
            <el-option v-for="dict in gateOptions" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="审核结果" prop="auditResult">
          <el-radio-group v-model="auditForm.auditResult">
            <el-radio v-for="dict in eval_audit_result" :key="dict.value" :value="dict.value">{{ dict.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <!-- ★ 2026-10-08：调整最终类别收窄为「教务处（office 层）专属」——
             后端只在 office+pass 时消费它，college 层填了会被静默忽略，
             故学院管理员与 college 层都不给这个入口（与 division/index.vue 同口径） -->
        <template v-if="canAdjustCategory">
          <el-form-item label="调整最终类别" prop="adjustCategory">
            <el-switch v-model="auditForm.adjustCategory" />
          </el-form-item>
          <template v-if="auditForm.adjustCategory">
            <el-form-item label="最终类别" prop="finalCategory">
              <el-select v-model="auditForm.finalCategory" placeholder="请选择最终类别" style="width: 100%">
                <el-option v-for="dict in eval_verdict_category" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
            <el-form-item label="调整理由" prop="adjustReason">
              <el-input v-model="auditForm.adjustReason" type="textarea" :rows="3" placeholder="请填写调整理由" />
            </el-form-item>
          </template>
        </template>
        <el-form-item label="审核意见" prop="reason">
          <el-input v-model="auditForm.reason" type="textarea" :rows="3" placeholder="请填写审核意见" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitAuditForm">确 定</el-button>
          <el-button @click="auditOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 批量提交闸门审核（POST /sztb/verdict/gate/auditBatch） -->
    <el-dialog title="批量提交闸门审核" v-model="batchOpen" width="660px" append-to-body>
      <!-- ★ 后端把影响面放大（一次最多过 50 册），提交前必须把「几册、哪些专业」摆在眼前 -->
      <el-alert type="warning" show-icon :closable="false" style="margin-bottom: 16px"
        :title="`将一次性提交 ${selectedRows.length} 册，影响面比单条大，请确认清单无误`" />

      <el-form :model="batchForm" label-width="110px">
        <!-- 本批构成：条数 / 涉及专业 / 涉及批次 —— 后端文档明确要求提交前回显确认 -->
        <el-form-item label="已选记录">
          <span>{{ selectedRows.length }} 条</span>
        </el-form-item>
        <el-form-item label="涉及专业">
          <span class="batch-scope">{{ batchMajors.join('、') || '—' }}</span>
        </el-form-item>
        <el-form-item label="涉及批次">
          <span class="batch-scope">{{ batchBatches.join('、') || '—' }}</span>
        </el-form-item>
        <el-form-item label="闸门类型" required>
          <!-- 单层角色锁死在自己那层（与单条弹窗同口径，选项已由 gateOptions 收窄） -->
          <el-select v-model="batchForm.gateType" placeholder="请选择闸门类型" style="width: 100%" :disabled="gateLocked">
            <el-option v-for="dict in gateOptions" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="审核结果" required>
          <el-radio-group v-model="batchForm.auditResult">
            <el-radio v-for="dict in eval_audit_result" :key="dict.value" :value="dict.value">{{ dict.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见" :required="batchForm.auditResult === 'reject'">
          <el-input v-model="batchForm.reason" type="textarea" :rows="3" maxlength="1000" show-word-limit
            :placeholder="batchForm.auditResult === 'reject' ? '退回必须填写意见（整批共用这一条）' : '整批共用一条，选填'" />
        </el-form-item>
      </el-form>

      <!-- 本层现在提交不了的行：只说清、不替用户勾掉（以免「选了 5 条只提交了 3 条」却无人告知） -->
      <el-alert v-if="batchBlockedRows.length" type="warning" show-icon :closable="false" style="margin-bottom: 12px"
        :title="`其中 ${batchBlockedRows.length} 条当前状态不满足本层闸门顺序`"
        :description="batchBlockedDesc" />

      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="batchSubmitting" @click="submitBatchAudit">确 定</el-button>
          <el-button @click="batchOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 批量提交结果（逐单明细：后端允许部分成功，必须逐条给结论） -->
    <el-dialog title="批量提交结果" v-model="batchResultOpen" width="760px" append-to-body>
      <el-alert :type="batchResult.failCount ? 'warning' : 'success'" show-icon :closable="false"
        :title="`共 ${batchResult.total} 条：成功 ${batchResult.successCount} 条，失败 ${batchResult.failCount} 条`" />
      <el-table :data="batchResult.results" size="small" border style="margin-top: 12px">
        <el-table-column label="序号" type="index" align="center" width="70" />
        <el-table-column label="册子" min-width="200" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ batchRowLabel(scope.row.verdictId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" align="center" width="90">
          <template #default="scope">
            <el-tag :type="scope.row.success ? 'success' : 'danger'" size="small">
              {{ scope.row.success ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="说明" prop="message" min-width="240" :show-overflow-tooltip="true" />
      </el-table>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="batchResultOpen = false">关 闭</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="审核留痕" v-model="traceOpen" width="820px" append-to-body>
      <el-table v-loading="traceLoading" :data="traceList" size="small" border>
        <el-table-column label="序号" type="index" align="center" width="70" />
        <el-table-column label="闸门类型" align="center" prop="gateType" width="120">
          <template #default="scope">
            <dict-tag :options="eval_gate_type" :value="scope.row.gateType" />
          </template>
        </el-table-column>
        <el-table-column label="审核结果" align="center" prop="auditResult" width="90">
          <template #default="scope">
            <dict-tag :options="eval_audit_result" :value="scope.row.auditResult" />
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
        <el-table-column label="审核人" align="center" width="100">
          <template #default="scope">
            <span>{{ scope.row.auditorName || scope.row.auditorUserId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="审核部门" align="center" prop="auditorDept" width="120" />
        <el-table-column label="轮次" align="center" prop="roundNo" width="70" />
        <el-table-column label="审核意见" align="center" prop="reason" :show-overflow-tooltip="true" />
        <el-table-column label="审核时间" align="center" prop="auditTime" width="160" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup name="VerdictGate">
import { listVerdict, auditVerdictGate, auditVerdictGateBatch, listVerdictGate } from '@/api/sztb/snapshot/verdict'
import { useSztbDict } from '@/utils/sztbDict'
import { Lock } from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import { gateLayerForRole, resolveMenuRole } from '@/utils/roleMenu'
import { gateBlockReason as verdictGateBlockReason } from '@/utils/verdictGate'
import { loadBatchOptions, loadMajorOptions, loadCollegeOptions, loadMajorScopeOptions, isMajorScopeUnrestricted } from '@/utils/optionSources'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'

const { proxy } = getCurrentInstance()
const userStore = useUserStore()
const { eval_verdict_status, eval_verdict_category, eval_gate_type, eval_audit_result } = useSztbDict('eval_verdict_status', 'eval_verdict_category', 'eval_gate_type', 'eval_audit_result')

/* 批次 / 专业 / 学院下拉（查询区） */
const batchOptions = ref([])
const majorOptions = ref([])
const colleges = ref([])
/**
 * 服务端权威的「专业候选可见范围」＝ `GET /sztb/org/major/options/major`
 * 返回的专业ID集合。`null` = 没取到（接口失败）⇒ 退回本地口径。
 */
const serverScopeMajorIds = ref(null)
/**
 * 服务端那一份**是否没做行级收窄**（结果里出现 >1 个学院）。
 * `true` ⇒ 两项绑定都为空、按教务处口径放行全校（即那颗「只绑 sys_dept、没绑
 * college_id」的缺口）⇒ 才需要本地兜底。见 `selectableMajors`。
 */
const serverScopeUnrestricted = ref(false)

/**
 * ★★ 2026-10-08：**补「角色 ↔ 闸门」收窄**（本页此前缺失，见下）。
 *
 * 【本页是什么】后端 `sys_menu` 下发的「双闸门审核」菜单（动态路由 `/gate`，
 *   component=snapshot/gate/index），与静态路由的「划分结果审定」
 *   （`views/division/index.vue`，`/division/index`）是**同一个双闸门的两个入口**。
 *
 * 【此前的问题】`division/index.vue` 早已按角色收窄（学院管理员只出 college、
 *   教务处只出 office），但本页 `gateOptions` **两级全开**、`handleAudit` 还把默认
 *   闸门**硬编码成 `'college'`** ⇒ 教务处处长从菜单点进本页，看到的是「学院初审」
 *   并且可以直接提交 —— 「教务处只能教务处审定」的约束在此形同虚设
 *   （后端只判闸门顺序、不判角色，前端是唯一约束点）。
 *
 * 【修法与口径】统一走 `utils/roleMenu.js#gateLayerForRole`（与 division 页同一份实现，
 *   避免两页各自 if-else 漂移）：教务处 → `office`、学院管理员 → `college`、
 *   其它（超管等）→ `''` 不限制、两级可选。
 */
const allowedGate = computed(() => gateLayerForRole(userStore.roles))
/** 闸门被角色锁死（单层角色 ⇒ 下拉禁用，避免误以为能改） */
const gateLocked = computed(() => !!allowedGate.value)

/**
 * 列表页顶部说明 —— 按本角色点明「你负责哪一层」。
 * 双闸门两个入口页（本页 / division 页）都要让用户一眼看出自己的那一层，
 * 否则教务处容易误提交学院层、学院容易误提交教务处层（后端不判角色，拦不住）。
 */
const gateLayerHint = computed(() => {
  if (allowedGate.value === 'college') {
    return '你当前是学院管理员，负责第一层「学院初审」：通过后转入教务处审定，不通过则打回学院审核中。'
  }
  if (allowedGate.value === 'office') {
    return '你当前是教务处，负责第二层「教务处审定」：通过即完成审定（可调整最终类别，须填写理由）；不通过则打回学院审核中。'
  }
  return '学院初审通过后进入教务处审定，教务处审定通过即完成。调整类别须填写理由，审定不通过则打回学院审核中。'
})

const verdictList = ref([])
const traceList = ref([])
const auditOpen = ref(false)
const traceOpen = ref(false)
const traceLoading = ref(false)
const loading = ref(true)
const showSearch = ref(true)
// 提交闸门审核要求 batchId / majorId 必填（WfVerdictAuditBo @NotNull），需从选中行带出
const selectedRow = ref(null)
/** 表格勾选的行（批量提交用；表格已设 ref="tableRef" 便于提交后清空勾选） */
const tableRef = ref(null)
const selectedRows = ref([])
const single = ref(true)
const total = ref(0)

/* ==================== 批量提交 ==================== */

/**
 * 单批上限 —— 与后端 `WfVerdictAuditBatchBo.MAX_BATCH_SIZE`（50）对齐。
 * ★ 前端先拦：超限后端是**整批拒绝**（400，一条都不提交），
 *   用户勾了 60 条却得到一句「单批最多 50 条」会很困惑，不如在勾选后立刻说清。
 */
const BATCH_MAX = 50

const batchOpen = ref(false)
const batchSubmitting = ref(false)
/** 整批共享的三个字段（后端就是按「闸门/结论/意见整批同一份」设计的） */
const batchForm = ref({ gateType: 'college', auditResult: 'pass', reason: '' })

const batchResultOpen = ref(false)
/** 后端逐单回执：{ total, successCount, failCount, results: [{ verdictId, success, message }] } */
const batchResult = ref({ total: 0, successCount: 0, failCount: 0, results: [] })
/**
 * 提交那一刻的 verdictId → 「批次 · 专业」快照。
 * ★ 必须**提交前**拍：失败明细要能定位是哪一册，而结果弹窗打开后列表可能已刷新。
 */
const batchRowMap = ref({})

/** 状态值 → 字典中文（提示语里报「当前是哪一步」，比裸英文状态值好读） */
function verdictStatusLabel(status) {
  const hit = (eval_verdict_status.value || []).find((dict) => dict.value === status)
  return hit ? hit.label : status || '未知'
}

/** 本批涉及的专业（去重，按选择顺序）—— 后端要求提交前回显确认 */
const batchMajors = computed(() => {
  const seen = new Map()
  selectedRows.value.forEach((row) => {
    const key = row.majorId == null ? '' : String(row.majorId)
    if (!seen.has(key)) seen.set(key, row.majorName || row.majorId || '—')
  })
  return [...seen.values()]
})

/** 本批涉及的批次（去重，按选择顺序） */
const batchBatches = computed(() => {
  const seen = new Map()
  selectedRows.value.forEach((row) => {
    const key = row.batchId == null ? '' : String(row.batchId)
    if (!seen.has(key)) seen.set(key, row.batchName || row.batchId || '—')
  })
  return [...seen.values()]
})

/**
 * 本批里**当前状态提交不了本层闸门**的行。
 *
 * ★ 只用于「提前说清」，**不作为提交过滤**：
 *   提交的 verdictIds 仍是用户勾选的全部 —— 后端逐单独立事务，本就允许部分成功，
 *   由它给出权威的逐条原因（如「学院初审限本院」「审定状态已被他人变更」）。
 *   前端若自行剔除，会出现「勾了 5 条只提交了 3 条」却与后端回执对不上的错觉。
 */
const batchBlockedRows = computed(() => {
  const gate = batchForm.value.gateType
  return selectedRows.value.filter(
    (row) => !!verdictGateBlockReason(row.verdictStatus, gate, verdictStatusLabel)
  )
})

/** 阻断原因摘要（按原因聚合，避免 50 行刷屏） */
const batchBlockedDesc = computed(() => {
  const gate = batchForm.value.gateType
  const buckets = new Map()
  batchBlockedRows.value.forEach((row) => {
    const reason = verdictGateBlockReason(row.verdictStatus, gate, verdictStatusLabel)
    if (!buckets.has(reason)) buckets.set(reason, [])
    buckets.get(reason).push(row.majorName || row.majorId || `#${row.verdictId}`)
  })
  return [...buckets.entries()]
    .map(([reason, names]) => `${reason}（${names.slice(0, 3).join('、')}${names.length > 3 ? ` 等 ${names.length} 条` : ''}）`)
    .join('；')
})

/** 结果回执里把 verdictId 显示成「批次 · 专业」；快照里没有就回落裸 ID */
function batchRowLabel(verdictId) {
  return batchRowMap.value[String(verdictId)] || `#${verdictId}`
}

/* ==================== 数据范围（学院隔离） ==================== */

/**
 * 是否学院管理员 —— 决定本页数据范围是否收窄到「本院」。
 *
 * 与 `views/major/index.vue` 同源（都走 `resolveMenuRole`，与顶部菜单 / 落地页一致）。
 * ★ 不能只看「有没有 deptId」：教务处 / 校领导账号同样挂在某个部门下，
 *   但他们的口径是全校，只看 deptId 会把教务处也误锁成某个学院。
 */
const isCollegeAdmin = computed(() => resolveMenuRole(userStore.roles) === 'college')

/** 反查出的本院档案（OrgCollegeVo）；未识别到为 null */
const scopeCollege = ref(null)
/** 学院管理员但未能反查出本院 → 不展示全校，改为空态 + 提示 */
const scopeFailed = ref(false)

/** 本院ID（学院管理员已裁定时有值，其余角色恒 null） */
const scopeCollegeId = computed(() => (scopeCollege.value ? scopeCollege.value.collegeId : null))

/**
 * 专业下拉可选项 —— 两级来源，**服务端优先**：
 *
 *   ① 服务端：`GET /sztb/org/major/options/major`（`loadMajorScopeOptions()`）按
 *      `sys_user_ext` 收窄 —— 专业负责人＝本专业、学院管理员＝本院、无绑定＝全校。
 *      与列表接口的收窄同源，是权威口径。
 *   ② 本地兜底：`/sztb/org/major/list` 不做行级过滤，故按 `deptId → org_college` 反查本院
 *      （`loadMajorOptions()` 的每一项都带 `collegeId`）。**只在服务端没做收窄时才用。**
 *
 * 【为什么不叠加取交集】本地那道是**启发式**（`user.deptId → org_college.dept_id`），
 * 与 `sys_user_ext.college_id` 可能指向不同学院（2026-10-11 实测 `test_college`：
 * ext.college_id=2，而 dept 100 反查得 8）—— 取交集会把下拉裁成空，
 * 比不收窄更糟：用户明明有权限，却一个专业都选不了。
 *
 * 【判据】服务端结果里出现 **>1 个学院** ⇒ 它没做行级收窄（两项绑定都为空，按教务处口径
 * 放行全校）⇒ 才退回本地兜底。`serverScopeMajorIds` 为 `null`（没取到）同理退回本地。
 */
const selectableMajors = computed(() => {
  // 服务端做了收窄 ⇒ 以它为准（本地反查是启发式，可能裁错学院）
  if (serverScopeMajorIds.value && !serverScopeUnrestricted.value) {
    return majorOptions.value.filter(m => serverScopeMajorIds.value.has(m.value))
  }
  // 服务端没收窄（缺口）或没取到 ⇒ 本地兜底
  return !isCollegeAdmin.value
    ? majorOptions.value
    : (scopeCollege.value ? majorOptions.value.filter(m => m.collegeId === scopeCollege.value.collegeId) : [])
})

/**
 * 表格数据 —— 学院管理员的第二道收窄。
 *
 * 【为什么后端收了还要再收一道】
 *   后端 `EvalVerdictServiceImpl#selectVerdictList` 按 `currentViewerCollegeId()`
 *   （= `sys_user_ext.college_id`）收窄，**该列为空时它返回 null 并按「不受限」放行全校**
 *   —— 2026-10-10 实测：未绑学院的学院管理员账号，接口返回全校 15 条（含别院 2 条）。
 *   本页改按 `sys_dept.dept_id → org_college.dept_id`（**另一来源**）反查本院，
 *   两道合起来才能封住「只绑了部门、没绑学院」这个缺口。
 *
 * 【fail-closed】学院管理员但反查不到本院 ⇒ 返回空数组，不展示全校 ——
 *   学院管理员的语义就是「只看本院」，静默放宽成全校属于越权展示。
 */
const visibleList = computed(() => {
  if (!isCollegeAdmin.value) return verdictList.value
  if (scopeCollegeId.value == null) return []
  return verdictList.value.filter(v => v.collegeId === scopeCollegeId.value)
})

/** 页头范围说明（空字符串 = 不渲染该行） */
const scopeHintText = computed(() => {
  if (!isCollegeAdmin.value) return '全校视角（教务处 / 校领导 / 超管不受学院收窄）'
  return scopeCollege.value
    ? `学院管理员 · 仅显示本院审定记录（${scopeCollege.value.collegeName}）`
    : '学院管理员 · 仅显示本院审定记录'
})

/** 表格空态文案：区分「范围没裁定出来」与「确实没有数据」 */
const emptyText = computed(() => {
  if (isCollegeAdmin.value && scopeFailed.value) {
    return '未能确定当前账号所属学院，暂不展示数据'
  }
  if (isCollegeAdmin.value) return '本院暂无审定记录'
  return '暂无数据'
})

/**
 * 学院范围裁定（必须在学院档案加载后调用）。
 *
 * 链路：`getInfo` 下发的 `user.deptId`（sys_dept）→ 在 org_college 里按 `deptId`
 * 反查 → 得 `collegeId` → 收窄列表与专业下拉。
 * ★ 反查不到时**不回落成全校**，而是置 `scopeFailed`，由 `getList()` 跳过取数。
 * ★ 同一个 `dept_id` 可能挂多条学院档案（测试库里 college 1 / 5 都是 dept 200，
 *   2 / 17 都是 dept 201），取 `collegeId` 最小的一条 —— 生产库一 dept 一学院，不受影响。
 * ★ 依赖 `boot()` 里已把 `colleges` 归一化成 `{ collegeId, collegeName, deptId }`
 *   （不能直接用 `loadCollegeOptions()` 的 `{ value, label, code, raw }`）。
 * 口径与 `views/major/index.vue#applyCollegeScope` 保持一致（两页同一件事，别各自漂移）。
 *
 * @returns {boolean} 是否可以按当前范围取数（false = 学院管理员但未裁定出本院）
 */
function applyCollegeScope() {
  if (!isCollegeAdmin.value) {
    // 教务处 / 校领导 / 超管等：口径为全校，不做任何锁定
    scopeCollege.value = null
    scopeFailed.value = false
    return true
  }
  const deptId = userStore.deptId
  const hit = deptId == null
    ? null
    : colleges.value
        .filter(c => String(c.deptId) === String(deptId))
        .sort((a, b) => a.collegeId - b.collegeId)[0] || null
  scopeCollege.value = hit
  scopeFailed.value = !hit
  return !!hit
}

const data = reactive({
  auditForm: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    batchId: undefined,
    majorId: undefined,
    verdictStatus: undefined
  },
  auditRules: {
    gateType: [{ required: true, message: '闸门类型不能为空', trigger: 'change' }],
    auditResult: [{ required: true, message: '审核结果不能为空', trigger: 'change' }],
    finalCategory: [{
      validator: function (rule, value, callback) {
        if (auditForm.value.adjustCategory && !value) {
          callback(new Error('调整类别时最终类别必填'))
        } else {
          callback()
        }
      },
      trigger: 'change'
    }],
    adjustReason: [{
      validator: function (rule, value, callback) {
        if (auditForm.value.adjustCategory && !value) {
          callback(new Error('调整类别时理由必填'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }]
  }
})

const { queryParams, auditForm, auditRules } = toRefs(data)

/**
 * 可选闸门 —— ★ 2026-10-08：**按角色收窄**（见文件内 allowedGate 注释）。
 *   原先两级全开 ⇒ 两个角色都能把对方的层提交掉（后端只判状态、不判角色）。
 *   与 `views/division/index.vue#gateOptions` 同一份口径（都基于 gateLayerForRole）。
 */
const gateOptions = computed(function () {
  const all = (eval_gate_type.value || []).filter(function (dict) {
    return dict.value === 'college' || dict.value === 'office'
  })
  return allowedGate.value ? all.filter(function (dict) { return dict.value === allowedGate.value }) : all
})

/**
 * 「调整最终类别」仅教务处（office 层）可用 —— 后端只在 `office + pass` 时消费
 * formalCheckJson，college 层填了会被**静默忽略**（finalCategory 不落、adjustFlag 不置位）。
 * 与 `division/index.vue#canAdjustCategory` 同口径：本页原先无条件显示
 * ⇒ 学院管理员填完以为改判了、其实什么都没发生（所见即所生效）。
 */
const canAdjustCategory = computed(function () {
  return allowedGate.value !== 'college' && auditForm.value.gateType === 'office'
})

/** 查询审定记录列表 */
function getList() {
  // 学院管理员但没能裁定出本院 ⇒ 不取数：后端此时会按「不受限」放行全校，取了就是越权展示
  if (isCollegeAdmin.value && scopeFailed.value) {
    verdictList.value = []
    total.value = 0
    loading.value = false
    return
  }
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
  selectedRows.value = selection || []
  selectedRow.value = selection.length === 1 ? selection[0] : null
  single.value = selection.length !== 1
}

/** 打开审核弹窗 */
function handleAudit() {
  const row = selectedRow.value
  if (!row) {
    proxy.$modal.msgWarning('请先选择一条审定记录')
    return
  }
  auditOpen.value = true
  // 先重置校验状态再赋值：反序会把刚填的字段清掉
  proxy.resetForm('auditRef')
  auditForm.value = {
    verdictId: row.verdictId,
    batchId: row.batchId,
    majorId: row.majorId,
    // ★ 2026-10-08：默认闸门 = **本角色那一层**（教务处 → office、学院管理员 → college）。
    //   原先硬编码 `'college'` ⇒ 教务处处长打开弹窗默认顶着「学院初审」，得手动改，
    //   一不小心就把学院那层替人提交了。不限制的角色（超管等）仍回落 college（原行为）。
    gateType: allowedGate.value || 'college',
    auditResult: 'pass',
    reason: undefined,
    adjustCategory: false,
    finalCategory: undefined,
    adjustReason: undefined
  }
}

/** 提交审核 */
function submitAuditForm() {
  proxy.$refs['auditRef'].validate(valid => {
    if (!valid) {
      return
    }
    const payload = {
      verdictId: auditForm.value.verdictId,
      // 契约必填：batchId / majorId 不能为空，缺失会被后端参数校验直接打回
      batchId: auditForm.value.batchId,
      majorId: auditForm.value.majorId,
      gateType: auditForm.value.gateType,
      auditResult: auditForm.value.auditResult,
      reason: auditForm.value.reason
    }
    // ★ 2026-10-08：与 `division/index.vue` 同口径 —— 调整类别只在教务处（office 层）生效，
    //   college 层即便带上后端也会**静默忽略** ⇒ 用同一个开关决定要不要发，避免「发了但没生效」。
    if (canAdjustCategory.value && auditForm.value.adjustCategory) {
      payload.formalCheckJson = JSON.stringify({
        finalCategory: auditForm.value.finalCategory,
        adjustReason: auditForm.value.adjustReason
      })
    }
    auditVerdictGate(payload).then(() => {
      proxy.$modal.msgSuccess('审核已提交')
      auditOpen.value = false
      getList()
    })
  })
}

/* ==================== 批量提交 ==================== */

/**
 * 打开批量提交弹窗。
 *
 * 前置两道：
 *   ① 至少勾 1 条（按钮本身已按 `selectedRows.length` 置灰，这里兜住键盘/程序调用）；
 *   ② 不超过 `BATCH_MAX` —— 超限后端**整批拒绝**，别等提交完才告诉用户。
 */
function openBatchAudit() {
  const rows = selectedRows.value
  if (!rows.length) {
    proxy.$modal.msgWarning('请先勾选要批量提交的审定记录')
    return
  }
  if (rows.length > BATCH_MAX) {
    proxy.$modal.msgWarning(`单批最多 ${BATCH_MAX} 条，当前已选 ${rows.length} 条，请分批提交`)
    return
  }
  // 默认闸门 = 本角色那一层（与单条弹窗同口径：教务处 → office、学院管理员 → college）
  batchForm.value = {
    gateType: allowedGate.value || 'college',
    auditResult: 'pass',
    reason: ''
  }
  batchOpen.value = true
}

/**
 * 提交批量审核（POST /sztb/verdict/gate/auditBatch）。
 *
 * ★ 提交的是**勾选的全部** verdictIds，不做本地过滤 —— 后端逐单独立事务、
 *   允许部分成功，它给出的逐条原因才是权威（「学院初审限本院」「审定状态已被他人变更」等）。
 *   本地只在提交前把「有几条当前状态不满足」说清（batchBlockedRows），不替用户剔除。
 * ★ 返回体结构与单条不同：`code` 仍是 200（哪怕有失败条目），**不能只看有没有 reject**，
 *   必须读 `data.failCount / data.results` 才有完整事实。
 */
function submitBatchAudit() {
  const form = batchForm.value
  if (!form.gateType) {
    proxy.$modal.msgWarning('请选择闸门类型')
    return
  }
  if (!form.auditResult) {
    proxy.$modal.msgWarning('请选择审核结果')
    return
  }
  if (form.auditResult === 'reject' && !String(form.reason || '').trim()) {
    proxy.$modal.msgWarning('退回必须填写审核意见')
    return
  }

  // ★ 结果弹窗要用它定位「是哪一册」，必须在列表刷新前拍快照
  const snapshot = {}
  selectedRows.value.forEach((row) => {
    snapshot[String(row.verdictId)] = `${row.batchName || row.batchId || '—'} · ${row.majorName || row.majorId || '—'}`
  })

  const payload = {
    verdictIds: selectedRows.value.map((row) => row.verdictId),
    gateType: form.gateType,
    auditResult: form.auditResult,
    reason: String(form.reason || '').trim()
  }

  batchSubmitting.value = true
  auditVerdictGateBatch(payload)
    .then((response) => {
      const vo = (response && response.data) || {}
      batchRowMap.value = snapshot
      batchResult.value = {
        total: vo.total || 0,
        successCount: vo.successCount || 0,
        failCount: vo.failCount || 0,
        results: vo.results || []
      }
      batchOpen.value = false
      // 全成功才用 toast 直给；有失败一律开结果弹窗逐条看（toast 3 秒会被冲掉）
      if (!batchResult.value.failCount) {
        proxy.$modal.msgSuccess(`批量提交完成：成功 ${batchResult.value.successCount} 条`)
      } else {
        batchResultOpen.value = true
      }
      // 提交后刷新列表并清空勾选：失败行仍是原状态，重勾一遍比留着一批「已变化的」选择更安全
      getList()
      tableRef.value && tableRef.value.clearSelection()
    })
    .catch(() => {
      // 整批被拒（如超限 400）由响应拦截器统一弹错；保持弹窗开着让人改完再提交
    })
    .finally(() => {
      batchSubmitting.value = false
    })
}

/** 查看审核留痕 */
function handleTrace() {
  const row = selectedRow.value
  if (!row) {
    proxy.$modal.msgWarning('请先选择一条审定记录')
    return
  }
  traceLoading.value = true
  traceOpen.value = true
  listVerdictGate(row.verdictId).then(response => {
    traceList.value = response.data || []
    traceLoading.value = false
  }).catch(() => {
    traceList.value = []
    traceLoading.value = false
  })
}

/**
 * 启动编排 —— 顺序有硬依赖，别改成各自并行发起：
 *   ① 学院档案必须先就位：学院管理员的「本院」靠 `deptId` 反查它算出；
 *   ② `applyCollegeScope()` 据此决定「列表取不取数」「专业下拉列哪些」；
 *   ③ 最后才是列表取数。
 * （选项本身走 `utils/optionSources` 的全局单例缓存，多页并发时不会重复请求；
 *   专业候选范围 `loadMajorScopeOptions()` 与服务端同权限、可与①并行。）
 */
async function boot() {
  const [loadedColleges, loadedMajors, loadedBatches, loadedScopeMajors] = await Promise.all([
    loadCollegeOptions(),
    loadMajorOptions(),
    loadBatchOptions(),
    loadMajorScopeOptions()
  ])
  // ★ 必须归一化成 `{ collegeId, collegeName, deptId }` 再用：
  //   `loadCollegeOptions()` 返回的是选项项 `{ value, label, code, raw }`，
  //   直接当学院档案用会让 `scopeCollege.collegeId / collegeName` 恒为 `undefined`
  //   —— 反查明明命中了（`deptId` 对得上），列表却被裁成空、页头还会显示「（undefined）」。
  //   口径与 `views/imp/row`、`views/imp/ticket`、`views/org/chainApply` 等页保持一致。
  colleges.value = loadedColleges.map(c => ({
    collegeId: c.value,
    collegeName: c.label,
    deptId: c.raw?.deptId ?? null
  }))
  majorOptions.value = loadedMajors
  batchOptions.value = loadedBatches
  // null（没取到）保持 null ⇒ selectableMajors 退回本地兜底
  serverScopeMajorIds.value = loadedScopeMajors == null
    ? null
    : new Set(loadedScopeMajors.map(m => m.value))
  serverScopeUnrestricted.value = isMajorScopeUnrestricted(loadedScopeMajors)
  applyCollegeScope()
  getList()
}
boot()
</script>

<style lang="scss" scoped>
.form-tip {
  margin-left: 12px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

/* 批量弹窗里「涉及专业 / 涉及批次」的长文本：允许折行，别把 label 挤变形 */
.batch-scope {
  display: inline-block;
  line-height: 1.5;
  word-break: break-all;
}

/* 批量不支持调整类别的说明（整批一条，放在表单与页脚之间） */
.batch-tip {
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}
</style>
