<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">专家账号</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="登录名" prop="loginName">
        <el-input v-model="queryParams.loginName" placeholder="请输入登录名（模糊）" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="专家" prop="expertId">
        <el-select v-model="queryParams.expertId" placeholder="全部专家" clearable filterable :loading="expertOptionsLoading" style="width: 200px">
          <el-option v-for="opt in expertOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="批次" prop="batchId">
        <el-select v-model="queryParams.batchId" placeholder="全部批次" clearable filterable :loading="batchOptionsLoading" style="width: 210px">
          <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="账号状态" prop="accountStatus">
        <el-select v-model="queryParams.accountStatus" placeholder="请选择账号状态" clearable style="width: 160px">
          <el-option v-for="dict in eval_expert_account_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="登录方式" prop="loginMode">
        <el-select v-model="queryParams.loginMode" placeholder="请选择登录方式" clearable style="width: 160px">
          <el-option v-for="dict in eval_login_mode" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><User /></el-icon></span>
        <span class="card-title">账号列表</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:expertAccount:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Upload" @click="handleBatchAdd" v-hasPermi="['sztb:expertAccount:batchAdd']">批量建号</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate" v-hasPermi="['sztb:expertAccount:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['sztb:expertAccount:remove']">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="accountList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="专家" align="center" width="120">
        <template #default="scope">
          <span>{{ scope.row.expertName || scope.row.expertId }}</span>
        </template>
      </el-table-column>
      <el-table-column label="批次" align="center" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.batchName || scope.row.batchId }}</span>
        </template>
      </el-table-column>
      <el-table-column label="登录名" align="center" prop="loginName" width="140" />
      <el-table-column label="登录方式" align="center" prop="loginMode" width="110">
        <template #default="scope">
          <dict-tag :options="eval_login_mode" :value="scope.row.loginMode" />
        </template>
      </el-table-column>
      <el-table-column label="账号状态" align="center" prop="accountStatus" width="100">
        <template #default="scope">
          <dict-tag :options="eval_expert_account_status" :value="scope.row.accountStatus" />
        </template>
      </el-table-column>
      <el-table-column label="启用时间" align="center" prop="enableAt" width="160" />
      <el-table-column label="到期时间" align="center" prop="expireAt" width="160" />
      <el-table-column label="停用时间" align="center" prop="disabledAt" width="160" />
      <el-table-column label="若依用户ID" align="center" prop="userId" width="100" />
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:expertAccount:edit']">修改</el-button>
          <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:expertAccount:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="560px" append-to-body>
      <el-form ref="accountRef" :model="form" :rules="rules" label-width="100px">
        <!-- ★ 「批次」在弹窗里选（用户 2026-10-10 口径，回退到本版），且必须排在「专家」**前面**：
             候选 = 该批次已分配评审任务 ∩ 本批次未建号 ∩ 名下无有效账号，没有批次就算不出候选。
             改批次会清空已选专家并重拉候选（handleBatchChange）；
             编辑态不可改 —— 后端明确拒绝修改账号归属的专家/批次。
             未选批次时**不做任何提示**，只把专家下拉禁用（详见脚本里 loadCandidates 上方的注释）。 -->
        <el-form-item label="批次" prop="batchId">
          <el-select
            v-model="form.batchId"
            placeholder="请选择批次"
            :disabled="!isAddMode"
            filterable
            clearable
            :loading="batchOptionsLoading"
            style="width: 100%"
            @change="handleBatchChange"
          >
            <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="专家" prop="expertId">
          <el-select
            v-model="form.expertId"
            :placeholder="expertPlaceholder"
            :disabled="expertDisabled"
            filterable
            clearable
            :loading="expertOptionsLoading || candidateLoading"
            :no-data-text="expertEmptyText"
            style="width: 100%"
          >
            <el-option v-for="opt in expertSelectOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="登录名" prop="loginName">
          <el-input v-model="form.loginName" placeholder="批次内唯一，通常为手机号或专家编码" />
        </el-form-item>
        <el-form-item label="登录方式" prop="loginMode">
          <el-select v-model="form.loginMode" placeholder="请选择登录方式" style="width: 100%">
            <el-option v-for="dict in eval_login_mode" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="账号状态" prop="accountStatus">
          <el-select v-model="form.accountStatus" placeholder="请选择账号状态" style="width: 100%">
            <el-option v-for="dict in eval_expert_account_status" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="到期时间" prop="expireAt">
          <el-date-picker v-model="form.expireAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选填，不填则为永久有效" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="批量建号" v-model="batchOpen" width="720px" append-to-body>
      <el-form ref="batchRef" :model="batchForm" label-width="100px">
        <!-- ★ 「批次」在弹窗里选，且排在「专家」前：候选按批次收敛（与单条新增同一口径）。
             改批次会清空已选专家与清单并重拉候选（handleBatchBatchChange）。 -->
        <el-form-item label="批次" prop="batchId">
          <el-select
            v-model="batchForm.batchId"
            placeholder="请选择批次"
            filterable
            clearable
            :loading="batchOptionsLoading"
            style="width: 100%"
            @change="handleBatchBatchChange"
          >
            <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="登录方式" prop="loginMode">
          <el-select v-model="batchForm.loginMode" placeholder="请选择登录方式" style="width: 100%">
            <el-option v-for="dict in eval_login_mode" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="到期时间" prop="expireAt">
          <el-date-picker v-model="batchForm.expireAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="选填，不填则为永久有效" style="width: 100%" />
        </el-form-item>
        <!-- 「选人」而不是「填 ID」：候选与单条新增同一口径（排除仍有有效账号的专家），
             登录名按「手机号 → 专家编码 → 专家ID」自动带出，再让人逐行核对/改。 -->
        <el-form-item label="专家" prop="expertIds">
          <el-select
            v-model="batchForm.expertIds"
            :placeholder="batchForm.batchId ? '选择要建号的专家' : '请先选择批次'"
            :disabled="!batchForm.batchId"
            multiple
            filterable
            collapse-tags
            collapse-tags-tooltip
            :max-collapse-tags="6"
            :loading="expertOptionsLoading || candidateLoading"
            :no-data-text="batchExpertEmptyText"
            style="width: 100%"
            @change="handleBatchExpertsChange"
          >
            <el-option v-for="opt in batchExpertOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="batchRows.length" label="登录名">
          <el-table :data="batchRows" size="small" border max-height="240">
            <el-table-column label="专家" prop="expertLabel" min-width="180" show-overflow-tooltip />
            <el-table-column label="登录名（批次内唯一）" width="210">
              <template #default="{ row }">
                <el-input v-model="row.loginName" size="small" maxlength="64" :class="{ 'is-dup': batchDuplicateLogins.includes((row.loginName || '').trim()) }" />
              </template>
            </el-table-column>
            <el-table-column label="说明" width="150">
              <template #default="{ row }">
                <span class="row-note">{{ row.note }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="70" align="center">
              <template #default="{ row }">
                <el-button link type="danger" @click="removeBatchRow(row)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="batchConflicts.length" class="form-tip is-error">
            本批次已有账号：{{ batchConflicts.map(c => `${c.expertLabel}（#${c.accountId}，${c.statusText}）`).join('、') }} —— 同一批次不能重复建号，请先移除
          </div>
          <div v-if="batchDuplicateLogins.length" class="form-tip is-error">
            登录名重复：{{ batchDuplicateLogins.join('、') }}
          </div>
          <div v-if="!batchConflicts.length && !batchDuplicateLogins.length" class="form-tip">
            共 {{ batchRows.length }} 人；登录名按手机号自动带出，无手机号的用专家编码，请确认后提交
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitBatchForm">确 定</el-button>
          <el-button @click="batchOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ExpertAccount">
import { listExpertAccount, getExpertAccount, addExpertAccount, batchAddExpertAccount, updateExpertAccount, delExpertAccount } from '@/api/sztb/expert/expertAccount'
import { listReviewAssign } from '@/api/sztb/expert/reviewAssign'
import { useSztbDict } from '@/utils/sztbDict'
import {
  loadExpertOptions as fetchExpertOptions,
  loadBatchOptions as fetchBatchOptions
} from '@/utils/optionSources'
import { User } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_login_mode, eval_expert_account_status } = useSztbDict('eval_login_mode', 'eval_expert_account_status')

/* 专家 / 批次下拉（原为裸 ID 上下选） */
const expertOptions = ref([])
const expertOptionsLoading = ref(false)
const batchOptions = ref([])
const batchOptionsLoading = ref(false)

function initOptionSources() {
  expertOptionsLoading.value = true
  fetchExpertOptions().then(list => { expertOptions.value = list }).finally(() => { expertOptionsLoading.value = false })
  batchOptionsLoading.value = true
  fetchBatchOptions().then(list => { batchOptions.value = list }).finally(() => { batchOptionsLoading.value = false })
}

/* ------------------------------------------------------------------ *
 * 「批次」在弹窗里选（用户 2026-10-10 口径，回退到本版）
 * 候选 = **所选批次已分配评审任务、且尚未建号**的专家
 *
 * 【业务顺序（用户 2026-10-10 口径）】
 *   ① 教务处在「专家档案」建专家 —— 此时专家没有账号；
 *   ② 批次进入评审期后，在「任务分配」把专家分给专业（写 eval_review_assign）；
 *   ③ 再回到「专家账号」给**已经分配了任务**的专家发登录凭据。
 *   ⇒ 账号不是发给"全体专家"的，只发给该批次真的要用的人。所以下拉必须来自**分配记录**：
 *     既不能用专家档案全量（会给没分配的专家建号），也不能只做"排除已建号"（那是另一个方向）。
 *
 * 【批次从哪来】弹窗里的「批次」字段（`form.batchId` / `batchForm.batchId`），必填、排在专家前。
 *   曾做过"批次放列表筛选栏、弹窗不再选"的版本，用户同日回退 ⇒ 回到弹窗内选择。
 *   未选批次时**不给任何提示**（用户口径）：只把专家下拉 `disabled` 掉，由控件本身表达
 *   "没有批次就没有候选"；此时两个请求都不发（loadCandidates 收到空值直接清场返回）。
 *   改批次必须清空已选专家并重拉候选，否则界面上看着能选、提交才被后端打回。
 *
 * 【两个弹窗共享一份候选状态】单条新增与批量建号各自的批次下拉写同一组 refs
 *   （assignedExpertIds / batchTakenExpertIds / batchAccountRows）。el-dialog 是模态的，
 *   两个弹窗不可能被同时操作；且 loadCandidates 每次进来先清空再拉，不会有残留串味。
 *
 * 【再排除本批次已建号的】后端唯一性 `countByBatchAndExpert`（`uk_ea_batch_login`）是纯 count、
 *   **不看账号状态**：该专家在本批次已有过一行（哪怕已 expired/disabled），再建号必被拒，
 *   且不能在原批次重建（只能改那条的到期时间/状态，或换批次）。所以已建号的人不再出现在候选里。
 *
 * 【再排除名下已有"有效账号"的（用户 2026-10-10 口径）】
 *   账号是**跨批次**可用的登录凭据：只要这名专家名下还有一条 created/enabled 的行
 *   （= 之前建过号且未过期，含 expire_at 为 NULL 的永久账号），他就能直接登录评审端，
 *   不该再给他发第二个号 ⇒ 从候选里去掉（**不限本批次**，任何批次都算）。
 *   反向：expired / disabled 视为已失效，仍会列出，方便重新建号。
 *
 * 【数据源与降级】
 *   - 已分配：GET /sztb/expert/assign/list?batchId=（`sztb:assign:list`，教务处持有）
 *   - 账号：GET /sztb/expert/account/list（**不带 batchId，全量**）
 *   账号这份要顺带算出"名下有无有效账号"，所以不能按 batchId 收窄；"本批次已建号"改由本地
 *   按 row.batchId 过滤得到。当前量级很小（全库个位数），pageSize 999 足够；
 *   若将来涨到上千条，需要后端补一个"按 expertId 批量查账号状态"的接口再改。
 *   ★ 两个请求的降级方向**故意不同**（见 loadCandidates）：
 *   「已分配」是硬条件，拉不到就不能放全量进去；「账号」拉不到才放宽（重复建号另有兜底）。
 * ------------------------------------------------------------------ */
/** 该批次已分配评审任务的专家（候选范围） */
const assignedExpertIds = ref(new Set())
/** 该批次已建过号的专家（候选要排掉的） */
const batchTakenExpertIds = ref(new Set())
/** 该批次下的账号行快照：给「同批次是否已有该专家」的提交前兜底校验用（见 batchConflicts） */
const batchAccountRows = ref([])
/** 名下仍有"有效账号"的专家（created/enabled，**跨批次**）：候选要排掉的 */
const activeExpertIds = ref(new Set())
/**
 * 「有效账号」口径 = 字典 eval_expert_account_status 的 created(已建号) / enabled(已启用)。
 * 二者都是"建过号且未过期"（含 expire_at 为 NULL 的永久账号）⇒ 专家已能登录评审端，不再建号。
 * expired(已过期) / disabled(已停用) 视为失效，仍会列进候选，方便重新发号。
 */
const ACTIVE_ACCOUNT_STATUSES = ['created', 'enabled']
const candidateLoading = ref(false)
/** 「已分配」拉取失败时置文案：下拉恒空必须说明原因，否则看起来像"这个批次没有专家" */
const candidateError = ref('')
/** 防竞态：连点新增时只认最后一次请求的结果 */
let candidateToken = 0

/**
 * 按批次拉候选（参数化：两个弹窗各自把**自己**的批次传进来）
 * 传空值 = 只清场不发请求（未选批次时专家下拉已被禁用，没必要打接口）
 */
function loadCandidates(batchId) {
  assignedExpertIds.value = new Set()
  batchTakenExpertIds.value = new Set()
  batchAccountRows.value = []
  activeExpertIds.value = new Set()
  candidateError.value = ''
  if (batchId === undefined || batchId === null || batchId === '') return Promise.resolve()
  const token = ++candidateToken
  candidateLoading.value = true
  // 用 allSettled 而不是各带 catch：两个接口的失败后果不同，必须分开判、分别降级
  return Promise.allSettled([
    listReviewAssign({ pageNum: 1, pageSize: 999, batchId }),
    // 账号**不带 batchId**：要一次拿到全量，才能判断"名下是否还剩有效账号"（跨批次，用户 2026-10-10 口径）
    listExpertAccount({ pageNum: 1, pageSize: 999 })
  ]).then(results => {
    if (token !== candidateToken) return
    const assignRes = results[0]
    const accountRes = results[1]
    if (assignRes.status === 'fulfilled') {
      // 信封：本接口是 R<PageResult>，分页主体在 data.rows
      const rows = (assignRes.value && assignRes.value.data && assignRes.value.data.rows) || []
      assignedExpertIds.value = new Set(rows.map(r => r.expertId))
    } else {
      // 「已分配」是硬条件：拉不到**不能**降级成全量专家档案，否则会给没分配的人建号
      candidateError.value = '该批次已分配的专家加载失败，请刷新重试'
    }
    if (accountRes.status === 'fulfilled') {
      const rows = (accountRes.value && accountRes.value.data && accountRes.value.data.rows) || []
      // 本批次那几行：本地按 batchId 过滤（VO 回传 batchId；统一转字符串比，防 number/string 混）
      const inBatch = rows.filter(r => String(r.batchId) === String(batchId))
      batchAccountRows.value = inBatch
      batchTakenExpertIds.value = new Set(inBatch.map(r => r.expertId))
      // 跨批次的有效账号：名下有任意一条 created/enabled 的，就不再出现在候选里
      activeExpertIds.value = new Set(
        rows.filter(r => ACTIVE_ACCOUNT_STATUSES.includes(r.accountStatus)).map(r => r.expertId)
      )
    }
    // account 拉不到**不排除**（仍在"已分配"范围内放宽），重复建号由 batchConflicts 兜底
  }).finally(() => {
    if (token === candidateToken) candidateLoading.value = false
  })
}

/** 单条新增：改批次 ⇒ 清空已选专家并重拉候选（候选随批次变，不清会选出该批次已建号的人） */
function handleBatchChange(batchId) {
  form.value.expertId = undefined
  loadCandidates(batchId)
}

/** 是否「新增」态（编辑态有 id） */
const isAddMode = computed(() => form.value.id === undefined || form.value.id === null)

/**
 * 未选批次时**禁用**专家下拉（用户 2026-10-10 口径：不要弹提示，直接在弹窗里限制控件）。
 * 批次是候选的唯一判据，没有它就算不出"该给谁建号"；禁用控件本身即表达了这个约束。
 * 编辑态不禁用 —— 编辑态不按批次筛候选（见 expertSelectOptions）。
 */
const expertDisabled = computed(() => isAddMode.value && !form.value.batchId)
const expertPlaceholder = computed(() => (expertDisabled.value ? '请先选择批次' : '请选择专家'))

/**
 * 编辑态**不筛**：该账号自己的那条行就在这个批次里，过滤会把当前值筛掉，
 * el-select 命不中 option 就会显示裸 expertId。
 * （另：后端不允许改账号归属的专家/批次，编辑这个字段本就无意义。）
 */
const expertSelectOptions = computed(() => {
  if (!isAddMode.value) return expertOptions.value
  const assigned = assignedExpertIds.value
  const taken = batchTakenExpertIds.value
  const active = activeExpertIds.value
  // 交集：已分配 ∩ 本批次未建号 ∩ 名下无有效账号（跨批次）
  return expertOptions.value.filter(o => assigned.has(o.value) && !taken.has(o.value) && !active.has(o.value))
})

const expertEmptyText = computed(() => {
  if (!form.value.batchId) return '请先选择批次'
  if (candidateError.value) return candidateError.value
  if (!expertOptions.value.length) return '暂无专家档案'
  if (!assignedExpertIds.value.size) return '该批次尚未分配评审专家，请先到「任务分配」分配'
  if (!expertSelectOptions.value.length) return '该批次已分配的专家均已有有效账号（已建号/已启用）'
  return '暂无匹配的专家'
})

const accountList = ref([])
const open = ref(false)
const batchOpen = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref('')

const data = reactive({
  form: {},
  batchForm: {
    batchId: undefined,
    loginMode: 'password',
    expireAt: undefined,
    expertIds: []
  },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    loginName: undefined,
    expertId: undefined,
    batchId: undefined,
    accountStatus: undefined,
    loginMode: undefined
  },
  rules: {
    batchId: [{ required: true, message: '批次不能为空', trigger: 'change' }],
    expertId: [{ required: true, message: '专家不能为空', trigger: 'change' }],
    loginName: [{ required: true, message: '登录名不能为空', trigger: 'blur' }],
    loginMode: [{ required: true, message: '登录方式不能为空', trigger: 'change' }]
  }
})

const { queryParams, form, batchForm, rules } = toRefs(data)

/** 查询专家账号列表 */
function getList() {
  loading.value = true
  listExpertAccount(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    accountList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    accountList.value = []
    total.value = 0
    loading.value = false
  })
}

/** 取消按钮 */
function cancel() {
  open.value = false
  reset()
}

/** 表单重置 */
function reset() {
  form.value = {
    id: undefined,
    expertId: undefined,
    batchId: undefined,
    loginName: undefined,
    loginMode: 'password',
    accountStatus: 'created',
    expireAt: undefined
  }
  // 关弹窗即作废候选集合，并让在途请求的结果失效（防竞态）；下次新增会重拉
  candidateToken++
  assignedExpertIds.value = new Set()
  batchTakenExpertIds.value = new Set()
  batchAccountRows.value = []
  activeExpertIds.value = new Set()
  candidateLoading.value = false
  candidateError.value = ''
  proxy.resetForm('accountRef')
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
  ids.value = selection.map(item => item.id)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

/**
 * 新增按钮操作
 *
 * ★ 批次在弹窗里选（用户 2026-10-10 口径，回退到本版）：这里**不预填**、也不再依赖列表筛选栏，
 *   只做清场，等用户选了批次再拉候选（handleBatchChange）。
 *   未选批次时专家下拉由 expertDisabled 禁用，不额外给任何提示文案。
 */
function handleAdd() {
  reset()
  loadCandidates() // 传空 = 只清场（未选批次时不发请求）
  open.value = true
  title.value = '新增专家账号'
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  const id = row.id || ids.value[0]
  getExpertAccount(id).then(response => {
    form.value = response.data
    open.value = true
    title.value = '修改专家账号'
  })
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['accountRef'].validate(valid => {
    if (!valid) {
      return
    }
    if (form.value.id !== undefined) {
      updateExpertAccount(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addExpertAccount(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

/* ------------------------------------------------------------------ *
 * 批量建号：与单条新增同一套候选口径（批次沿用列表筛选栏，候选 = 该批次已分配 ∩ 未建号），
 * 但**选人**而不是填 ID
 *
 * 【为什么改】原来是「专家ID,登录名」的文本清单 —— 要人肉去别处查 expertId，
 *   等于把主键当交互，实际没法用（用户 2026-10-10 反馈）。
 *   现在：多选专家 → 登录名自动带出 → 逐行核对/可改。
 *
 * 【登录名默认值】手机号 → 专家编码(EXP-0xx) → 专家ID，三级兜底。
 *   全库不少专家 `phone` 为空（含新加的守卫/测试数据），不能只认手机号；
 *   带出后仍允许逐行改，所以下面那行「说明」会标出"已用专家编码"的原因。
 *
 * 【批次内唯一】后端唯一键 `uk_ea_batch_login`，同一批次内登录名不能重复。
 *   ★ 手机号在专家档案里**并不唯一**（实测 EXP-014/EXP-015 都填 13696838512），
 *   所以自动带出后必须在前端点出重复项 —— 否则提交才被后端打回，整批回滚。
 *   这里只提示、不自动改（改了用户以为是自己填的，反而更难查）。
 * ------------------------------------------------------------------ */
/** 后端 `EvalExpertAccountServiceImpl#BATCH_MAX_SIZE`（超了整批报「一次最多创建 200 个账号，请分批提交」） */
const MAX_BATCH_SIZE = 200

/** 批量建号的候选与单条新增**同一口径**：该批次已分配 ∩ 未建号 */
const batchExpertOptions = computed(() => expertSelectOptions.value)

const batchExpertEmptyText = computed(() => expertEmptyText.value)

/** 已选专家的编辑清单（登录名可改，故单独持有，不直接绑在 batchForm 上） */
const batchRows = ref([])

/** 登录名默认值：手机号 → 专家编码 → 专家ID */
function defaultLoginName(opt) {
  const phone = String(((opt.raw || {}).phone) || '').trim()
  if (phone) return { loginName: phone, note: '' }
  const code = String(opt.expertCode || '').trim()
  if (code) return { loginName: code, note: '无手机号，已用专家编码' }
  return { loginName: String(opt.value), note: '无手机号，已用专家ID' }
}

/** 选中项变化：重建清单，但**保留已改过的登录名**（按 expertId 对回） */
function handleBatchExpertsChange(ids) {
  const picked = new Map(batchRows.value.map(r => [r.expertId, r.loginName]))
  batchRows.value = (ids || []).map(id => {
    const opt = batchExpertOptions.value.find(o => o.value === id) || { value: id }
    const fallback = defaultLoginName(opt)
    return {
      expertId: id,
      expertLabel: opt.label || `专家 #${id}`,
      loginName: picked.has(id) ? picked.get(id) : fallback.loginName,
      note: fallback.note
    }
  })
}

/** 本批内重复的登录名（只提示；后端 uk_ea_batch_login 会整批打回） */
const batchDuplicateLogins = computed(() => {
  const counter = new Map()
  batchRows.value.forEach(r => {
    const v = String(r.loginName || '').trim()
    if (!v) return
    counter.set(v, (counter.get(v) || 0) + 1)
  })
  return Array.from(counter.entries()).filter(item => item[1] > 1).map(item => item[0])
})

/** 从清单里剔掉一行（同时取消它的选中态，避免下拉里还留着） */
function removeBatchRow(row) {
  batchForm.value.expertIds = (batchForm.value.expertIds || []).filter(id => id !== row.expertId)
  batchRows.value = batchRows.value.filter(r => r.expertId !== row.expertId)
}

/** 字典值 → 文本（取不到就退回原值，不静默成空） */
function statusLabel(value) {
  const list = (eval_expert_account_status && eval_expert_account_status.value) || []
  const hit = list.find(item => item.value === value)
  return (hit && hit.label) || value
}

/**
 * 提交前查冲突：后端唯一性 `countByBatchAndExpert` **只按 batchId + expertId 计数、不看状态**
 *   ⇒ 该专家在本批次**已有过**一条行时（哪怕已过期/已停用），建号必被拒，且**不能在原批次重建**
 *   （只能去改那一条的到期时间/状态，或换批次）。这里提前点出来。
 *
 * ★ 正常路径下候选已经排除了这批人，这个校验**不该有命中**；留着是兜住两种意外：
 *   ① 账号快照拉取失败（catch 里放开成全量候选）；② 打开弹窗后别人抢先给同一专家建了号。
 */
const batchConflicts = computed(() => {
  const inBatch = new Map()
  batchAccountRows.value.forEach(row => inBatch.set(row.expertId, row))
  if (!inBatch.size) return []
  return batchRows.value
    .filter(row => inBatch.has(row.expertId))
    .map(row => {
      const account = inBatch.get(row.expertId)
      return {
        expertLabel: row.expertLabel,
        accountId: account.id,
        statusText: statusLabel(account.accountStatus)
      }
    })
})

/** 打开批量建号弹窗（批次在弹窗里选，不预填；未选批次时专家多选由控件禁用，不给提示） */
function handleBatchAdd() {
  batchForm.value = {
    batchId: undefined,
    loginMode: 'password',
    expireAt: undefined,
    expertIds: []
  }
  batchRows.value = []
  loadCandidates() // 传空 = 只清场
  batchOpen.value = true
}

/** 批量建号：改批次 ⇒ 清空已选专家与下方卡片清单，并重拉候选（候选随批次变） */
function handleBatchBatchChange(batchId) {
  batchForm.value.expertIds = []
  batchRows.value = []
  loadCandidates(batchId)
}

/** 提交批量建号 */
function submitBatchForm() {
  if (!batchRows.value.length) {
    proxy.$modal.msgWarning('请选择要建号的专家')
    return
  }
  if (batchRows.value.length > MAX_BATCH_SIZE) {
    proxy.$modal.msgWarning(`一次最多建 ${MAX_BATCH_SIZE} 个账号，当前已选 ${batchRows.value.length} 个`)
    return
  }
  const blank = batchRows.value.find(row => !String(row.loginName || '').trim())
  if (blank) {
    proxy.$modal.msgWarning(`「${blank.expertLabel}」的登录名不能为空`)
    return
  }
  if (batchDuplicateLogins.value.length) {
    proxy.$modal.msgWarning(`登录名重复：${batchDuplicateLogins.value.join('、')}，同一批次内登录名必须唯一`)
    return
  }
  if (batchConflicts.value.length) {
    const detail = batchConflicts.value
      .map(c => `${c.expertLabel}（本批次已有账号 #${c.accountId}，${c.statusText}）`)
      .join('；')
    proxy.$modal.msgError(`以下专家在本批次已有账号，同一批次不能重复建号：${detail}。请改为修改该账号的到期时间或状态，或换到别的批次`)
    return
  }
  const payload = batchRows.value.map(row => ({
    expertId: row.expertId,
    loginName: String(row.loginName).trim(),
    batchId: batchForm.value.batchId,
    loginMode: batchForm.value.loginMode,
    expireAt: batchForm.value.expireAt
  }))
  batchAddExpertAccount(payload).then(response => {
    proxy.$modal.msgSuccess('成功创建 ' + (response.data !== undefined && response.data !== null ? response.data : payload.length) + ' 个账号')
    batchOpen.value = false
    getList()
  })
}

/** 删除按钮操作 */
function handleDelete(row) {
  const delIds = row.id || ids.value
  proxy.$modal.confirm('是否确认删除专家账号编号为"' + delIds + '"的数据项？').then(function () {
    return delExpertAccount(delIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

getList()
initOptionSources()
</script>

<style scoped>
/* 字段下方的口径说明：中性灰，不抢表单注意力 */
.form-tip {
  display: block;
  margin-top: 4px;
  font-size: 12px;
  line-height: 18px;
  color: #909399;
}

/* 提示性的错误态（如登录名重复）：整批提交会被后端打回，先在本地标红 */
.form-tip.is-error {
  color: var(--el-color-danger);
}

/* 表格行内备注：中性灰，比正文小一号 */
.row-note {
  font-size: 12px;
  color: #909399;
}

/* 登录名重复的那一格标红，方便一眼定位 */
.is-dup :deep(.el-input__wrapper) {
  box-shadow: 0 0 0 1px var(--el-color-danger) inset;
}
</style>
