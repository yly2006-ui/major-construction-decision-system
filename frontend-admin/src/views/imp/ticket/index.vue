<!-- 脏数据工单（模块 09 数据导入与质量）
     接口契约：ruoyi-sztb/.../imp/controller/DqTicketController.java  @RequestMapping("/sztb/imp/ticket")
       GET  /sztb/imp/ticket/list                权限 sztb:dqTicket:list     分页列表（A 线：res.rows）
       GET  /sztb/imp/ticket/stats               权限 sztb:dqTicket:list     统计（总/四状态/超时/闭环率）
       GET  /sztb/imp/ticket/options/importBatch 权限 sztb:dqTicket:list     筛选框批次下拉（只出我可见范围内有工单的批次）
       GET  /sztb/imp/ticket/{ticketId}          权限 sztb:dqTicket:query    详情
       POST /sztb/imp/ticket                     权限 sztb:dqTicket:dispatch 派单
       POST /sztb/imp/ticket/start/{ticketId}    权限 sztb:dqTicket:handle   开始处理
       POST /sztb/imp/ticket/close/{ticketId}    权限 sztb:dqTicket:close    闭环
       POST /sztb/imp/ticket/escalate/{ticketId} 权限 sztb:dqTicket:escalate 升级（仅超时未闭环）
     后端菜单 menu_id=2285（visible=0，侧边栏不显示，入口走 roleMenu.js 顶栏矩阵）。
     ⚠ 闭环只登记「办完了」，**不校验数据是否真补进来**（数据修正走驳回批次后重传）；
       升级是人工动作：先按「只看超时」筛出 overdue 工单再点升级，未超时的会被后端拒。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">脏数据工单</h2>
      </div>
      <!-- 数据范围说明：学院管理员只看本院专业的工单。范围由脚本 applyCollegeScope 裁定，
           此处只负责把「你现在看的是哪一片数据」说清楚，避免误以为能看到全校。 -->
      <p v-if="scopeHintText" class="mju-head-sub">{{ scopeHintText }}</p>
    </div>

    <!-- 学院范围未裁定：学院管理员但反查不到本院 → 不展示全校，明确告知原因 -->
    <data-fallback-alert
      :show="scopeFailed"
      title="未能确定当前账号所属学院"
    />

    <!-- 后端未按本院收窄：账号没绑 sys_user_ext.college_id，后端按「不受限」放行全校
         → 行数据已由本页按本院过滤，但统计条 / 合计仍是后端口径，必须说清楚 -->
    <data-fallback-alert
      :show="scopeBackendOpen"
      title="该账号尚未绑定学院，统计条可能仍是全校口径"
    />

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px" class="page-card filter-card">
      <el-form-item label="导入批次" prop="importId">
        <el-select v-model="queryParams.importId" placeholder="请选择导入批次" clearable filterable no-data-text="当前可见范围内暂无待筛选的导入批次" style="width: 200px">
          <!-- ★ 2026-10-10：ImpBatchVo 没有 batchName（后端只下发 importId/batchId/yearId），
               原写法 `batchName || '#' + importId` 恒回退成 #8007 这种裸 ID，没法选；
               改用后端确有值的「数据类型 · 源文件名（上传时间）」，见 batchLabel()。
               ★★ 同日再改：**筛选框不再吃全量批次清单**，改走 /sztb/imp/ticket/options/importBatch
               —— 只出「我可见范围内确实有工单」的批次（学院管理员＝本院）。原先用全量清单时，
               受限账号能在下拉里看到别的学院/别的批次的批次名，选中却是空表。 -->
          <el-option v-for="item in filterBatchOptions" :key="item.importId" :label="batchLabel(item)" :title="batchLabel(item)" :value="item.importId" />
        </el-select>
      </el-form-item>
      <el-form-item label="涉及专业" prop="majorId">
        <!-- 学院管理员的专业下拉只列本院专业：后端不对本接口的专业选项做过筛，
             列出别院专业等于给了「选了必然查空」的假入口 -->
        <el-select v-model="queryParams.majorId" :placeholder="isCollegeAdmin ? '请选择本院专业' : '请选择专业'" clearable filterable style="width: 170px">
          <el-option v-for="item in selectableMajors" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
        </el-select>
      </el-form-item>
      <el-form-item label="命中规则" prop="ruleCode">
        <el-select v-model="queryParams.ruleCode" placeholder="请选择规则" clearable style="width: 100px">
          <el-option v-for="dict in eval_dq_rule" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="工单状态" prop="ticketStatus">
        <el-select v-model="queryParams.ticketStatus" placeholder="请选择状态" clearable style="width: 100px">
          <el-option v-for="dict in eval_ticket_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="优先级" prop="priority">
        <el-select v-model="queryParams.priority" placeholder="请选择优先级" clearable style="width: 130px">
          <el-option v-for="dict in eval_priority" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="只看超时" prop="overdueFlag">
        <!-- ★ 2026-10-10：由 el-checkbox 改为 el-switch（搜索栏统一用开关形态）。
             开 = 只看超时未闭环（queryParams.overdueFlag=1）；关 = 全部（不传该参数）。
             状态文字跟着开关走，避免「开关没开、旁边却写着只看超时未闭环」的歧义。
             switch 默认高度比 el-select 小，用 vertical-align:middle 让它在表单项内居中。 -->
        <el-switch
          v-model="overdueOnly"
          :active-text="overdueOnly ? '只看超时未闭环' : '查看全部工单'"
          @change="onOverdueChange"
          style="vertical-align: middle"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Warning /></el-icon></span>
        <span class="card-title">脏数据工单</span>
      </div>

      <!-- 统计条：闭环率在「一张工单都没有」时后端返回 null，前端显示 — 而不是 0% -->
      <div class="stat-bar">
        <span class="stat-item">总计 <b>{{ nz(stats.total) }}</b></span>
        <span class="stat-item">待处理 <b>{{ nz(stats.open) }}</b></span>
        <span class="stat-item">处理中 <b>{{ nz(stats.processing) }}</b></span>
        <span class="stat-item">已升级 <b>{{ nz(stats.escalated) }}</b></span>
        <span class="stat-item">已闭环 <b>{{ nz(stats.closed) }}</b></span>
        <span class="stat-item is-warn">超时未闭环 <b>{{ nz(stats.overdue) }}</b></span>
        <span class="stat-item">闭环率 <b>{{ closeRateText }}</b></span>
      </div>
      <!-- 账号未绑学院时，统计条走的是后端「不受限」分支（全校口径），与下面已按本院
           过滤的列表不一致 —— 不解释的话会像是「数出来 17 条却只看到 6 条」的 bug -->
      <p v-if="scopeBackendOpen" class="scope-note">
        统计条为后端全校口径（该账号未绑定学院），下方列表已按本院范围过滤
      </p>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleDispatch" v-hasPermi="['sztb:dqTicket:dispatch']">派单</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <!-- ★ 2026-10-10：数据源由 ticketList 换成 visibleList —— 学院管理员只出本院专业的行。
           后端 DqTicketServiceImpl 经 ImpPermissionSupport#applyTicketScope 按
           sys_user_ext.college_id 收窄，但该列为空时按「不受限」放行全校；
           本页按 sys_dept.dept_id 反查的本院再兜一道，见脚本 visibleList / applyCollegeScope。 -->
      <el-table v-loading="loading" :data="visibleList">
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="工单编号" align="center" prop="ticketCode" width="150" />
        <el-table-column label="标题" align="left" prop="title" min-width="200" :show-overflow-tooltip="true" />
        <el-table-column label="涉及专业" align="left" min-width="150" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ scope.row.majorName || majorName(scope.row.majorId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="命中规则" align="center" width="140">
          <template #default="scope">
            <dict-tag :options="eval_dq_rule" :value="scope.row.ruleCode" />
          </template>
        </el-table-column>
        <el-table-column label="挂住行数" align="center" prop="rowCount" width="100" />
        <el-table-column label="责任人" align="center" width="120">
          <template #default="scope">
            <span>{{ scope.row.ownerName || scope.row.ownerUserId || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="责任部门" align="center" prop="ownerDept" width="130" />
        <el-table-column label="优先级" align="center" width="100">
          <template #default="scope">
            <dict-tag :options="eval_priority" :value="scope.row.priority" />
          </template>
        </el-table-column>
        <el-table-column label="整改时限" align="center" prop="slaDueAt" width="160" />
        <el-table-column label="状态" align="center" width="110">
          <template #default="scope">
            <dict-tag :options="eval_ticket_status" :value="scope.row.ticketStatus" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="230" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button
              link type="primary" icon="VideoPlay"
              v-if="scope.row.ticketStatus === 'open'"
              @click="handleStart(scope.row)" v-hasPermi="['sztb:dqTicket:handle']"
            >开始</el-button>
            <el-button
              link type="success" icon="CircleCheck"
              v-if="['open', 'processing', 'escalated'].includes(scope.row.ticketStatus)"
              @click="handleClose(scope.row)" v-hasPermi="['sztb:dqTicket:close']"
            >闭环</el-button>
            <!-- ★ 2026-11-01：补 v-if 收口。原写法无条件渲染 —— 已闭环的工单上照样挂着「升级」，
                 点下去才被后端以「该工单已闭环，无需升级」拒掉（业务侧已反馈「已经完成的工单还有升级是啥玩意」）。
                 条件与后端 DqTicketServiceImpl#escalate 的三道守卫一一对应，
                 前端只负责不给假入口，最终判定仍以服务端为准：
                 ① closed 不可升级；② escalate_level 上限 1（升过的不再重复显示）；③ 未超时不可升级。 -->
            <el-button
              link type="warning" icon="Top"
              v-if="canEscalate(scope.row)"
              @click="handleEscalate(scope.row)" v-hasPermi="['sztb:dqTicket:escalate']"
            >升级</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">{{ emptyText }}</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <!-- 派单 -->
    <el-dialog title="派发脏数据工单" v-model="dispatchOpen" width="640px" append-to-body>
      <el-form ref="dispatchRef" :model="dispatchForm" :rules="dispatchRules" label-width="120px">
        <el-form-item label="导入批次" prop="importId">
          <el-select v-model="dispatchForm.importId" placeholder="请选择导入批次" filterable style="width: 100%">
            <!-- ★ 与筛选栏**故意不同源**：派单要能选到「还没派过单」的批次，
                 那种批次一条工单都没有，/options/importBatch 出不来 ⇒ 这里必须用全量清单。
                 标签口径（batchLabel）两处共用，避免各写一份而漂移。 -->
            <el-option v-for="item in dispatchBatchOptions" :key="item.importId" :label="batchLabel(item)" :title="batchLabel(item)" :value="item.importId" />
          </el-select>
        </el-form-item>
        <el-form-item label="责任人" prop="ownerUserId">
          <el-select v-model="dispatchForm.ownerUserId" placeholder="请选择责任人" filterable style="width: 100%">
            <el-option v-for="u in userOptions" :key="u.userId" :label="(u.nickName || u.userName) + '（#' + u.userId + '）'" :value="u.userId" />
          </el-select>
        </el-form-item>
        <el-form-item label="责任部门" prop="ownerDept">
          <el-input v-model="dispatchForm.ownerDept" placeholder="不填按导入数据类型自动推导" maxlength="100" />
        </el-form-item>
        <el-form-item label="规则" prop="ruleCode">
          <el-select v-model="dispatchForm.ruleCode" placeholder="不填按该批次全部未派单失败行" clearable style="width: 100%">
            <el-option v-for="dict in eval_dq_rule" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="优先级" prop="priority">
          <el-select v-model="dispatchForm.priority" placeholder="不填默认 normal" clearable style="width: 100%">
            <el-option v-for="dict in eval_priority" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="整改工作日" prop="slaWorkdays">
          <el-input-number v-model="dispatchForm.slaWorkdays" :min="1" :max="60" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="dispatchForm.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitDispatch">确 定</el-button>
          <el-button @click="dispatchOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 闭环 -->
    <el-dialog title="工单闭环" v-model="closeOpen" width="560px" append-to-body>
      <el-form ref="closeRef" :model="closeForm" label-width="120px" style="margin-top: 12px">
        <el-form-item label="工单" prop="ticketCode">
          <span class="plain-text">{{ current.ticketCode || ('#' + current.ticketId) }}</span>
        </el-form-item>
        <el-form-item label="佐证附件" prop="closeEvidenceFileId">
          <el-select
            v-model="closeForm.closeEvidenceFileId"
            placeholder="选填：请选择闭环佐证附件"
            filterable
            clearable
            :loading="fileOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in fileOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="办理说明" prop="remark">
          <el-input v-model="closeForm.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitClose">确 定</el-button>
          <el-button @click="closeOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ImpTicket">
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { CircleCheck, Top, VideoPlay, Warning } from '@element-plus/icons-vue'
import { listDqTicket, statsDqTicket, dispatchDqTicket, startDqTicket, closeDqTicket, escalateDqTicket, listTicketImportBatchOptions } from '@/api/sztb/imp/dqTicket'
import { listImpBatch } from '@/api/sztb/imp/impBatch'
import { listMajor } from '@/api/sztb/org/major'
import { listUser } from '@/api/system/user'
import { useSztbDict } from '@/utils/sztbDict'
import { selectDictLabel } from '@/utils/ruoyi'
import { resolveMenuRole } from '@/utils/roleMenu'
import useUserStore from '@/store/modules/user'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { loadBizFileOptions as fetchBizFileOptions, loadCollegeOptions, loadMajorScopeOptions, isMajorScopeUnrestricted } from '@/utils/optionSources'

const { proxy } = getCurrentInstance()
const userStore = useUserStore()
// eval_imp_data_type：导入批次下拉要显示「数据类型」中文名（字典 label 权威源在库里）
const { eval_dq_rule, eval_ticket_status, eval_priority, eval_imp_data_type } = useSztbDict('eval_dq_rule', 'eval_ticket_status', 'eval_priority', 'eval_imp_data_type')

/* 闭环佐证附件下拉（原为裸 ID 上下选） */
const fileOptions = ref([])
const fileOptionsLoading = ref(false)
function loadFileOptions() {
  fileOptionsLoading.value = true
  fetchBizFileOptions().then(list => { fileOptions.value = list }).finally(() => { fileOptionsLoading.value = false })
}

const ticketList = ref([])
/**
 * 筛选框的批次下拉：**只出「我可见范围内确实有工单」的批次**
 * （GET /sztb/imp/ticket/options/importBatch，收窄口径与工单列表/统计同源）。
 * 用途与 dispatchBatchOptions 不同，别合并。
 */
const filterBatchOptions = ref([])
/**
 * 派单弹窗的批次下拉：**全量批次清单**（GET /sztb/imp/import/list）。
 * 派单要能选到「还没派过单」的批次 —— 那种批次没有工单，filterBatchOptions 出不来。
 */
const dispatchBatchOptions = ref([])
const majorOptions = ref([])
/**
 * 服务端权威的「专业候选可见范围」＝ `GET /sztb/org/major/options/major`
 * 返回的专业ID集合。`null` = 没取到（接口失败）⇒ 退回本地口径。
 */
const serverScopeMajorIds = ref(null)
/**
 * 服务端那一份**是否没做行级收窄**（结果里出现 >1 个学院）。
 * `true` ⇒ 两项绑定都为空、放行全校 ⇒ 才需要本地兜底。见 `selectableMajors`。
 */
const serverScopeUnrestricted = ref(false)
const userOptions = ref([])
const loading = ref(true)
const showSearch = ref(true)
const total = ref(0)
const overdueOnly = ref(false)

const dispatchOpen = ref(false)
const closeOpen = ref(false)
const current = ref({})
const stats = ref({})

const data = reactive({
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    importId: undefined,
    majorId: undefined,
    ruleCode: undefined,
    ticketStatus: undefined,
    priority: undefined,
    overdueFlag: undefined
  },
  dispatchForm: {},
  closeForm: {},
  dispatchRules: {
    importId: [{ required: true, message: '导入批次不能为空', trigger: 'change' }],
    ownerUserId: [{ required: true, message: '责任人不能为空', trigger: 'change' }]
  }
})

const { queryParams, dispatchForm, closeForm, dispatchRules } = toRefs(data)

/* ==================== 数据范围（学院隔离） ==================== */

/**
 * 是否学院管理员 —— 决定本页数据范围是否收窄到「本院」。
 *
 * 与 `views/major/index.vue` / `views/snapshot/gate/index.vue` 同源（都走 `resolveMenuRole`）。
 * ★ 不能只看「有没有 deptId」：教务处 / 校领导账号同样挂在某个部门下，
 *   但他们的口径是全校，只看 deptId 会把教务处也误锁成某个学院。
 */
const isCollegeAdmin = computed(() => resolveMenuRole(userStore.roles) === 'college')

/** 学院档案（归一化成 { collegeId, collegeName, deptId } —— deptId 是反查的挂接点） */
const colleges = ref([])
/** 反查出的本院档案；未识别到为 null */
const scopeCollege = ref(null)
/** 学院管理员但未能反查出本院 → 不展示全校，改为空态 + 提示 */
const scopeFailed = ref(false)
/** 后端疑似未按本院收窄（取回来的行里出现了别院专业）→ 一次性置位，用于解释统计条口径 */
const scopeBackendOpen = ref(false)

/** 本院专业ID集合；未裁定或非学院管理员时为 null（= 不做前端收窄） */
const myMajorIds = computed(() => {
  if (!isCollegeAdmin.value || !scopeCollege.value) return null
  const ids = new Set()
  majorOptions.value.forEach((m) => {
    if (m.collegeId === scopeCollege.value.collegeId) ids.add(m.majorId)
  })
  return ids
})

/**
 * 专业下拉可选项 —— 两级来源，**服务端优先**：
 *
 *   ① 服务端：`GET /sztb/org/major/options/major`（`loadMajorScopeOptions()`）按
 *      `sys_user_ext` 收窄 —— 专业负责人＝本专业、学院管理员＝本院、无绑定＝全校。
 *      与列表接口的收窄同源，是权威口径。
 *   ② 本地兜底：`/sztb/org/major/list` 不做行级过滤，故按 `deptId → org_college` 反查本院
 *      （每行都带 `collegeId`）。**只在服务端没做收窄时才用。**
 *
 * 【为什么不叠加取交集】本地那道是**启发式**（`user.deptId → org_college.dept_id`），
 * 与 `sys_user_ext.college_id` 可能指向不同学院（2026-10-11 实测 `test_college`：
 * ext.college_id=2，而 dept 100 反查得 8）—— 取交集会把下拉裁成空，
 * 比不收窄更糟：用户明明有权限，却一个专业都选不了。
 *
 * 【判据】服务端结果里出现 **>1 个学院** ⇒ 它没做行级收窄 ⇒ 才退回本地兜底。
 * `serverScopeMajorIds` 为 `null`（没取到）同理退回本地。
 */
const selectableMajors = computed(() => {
  // 服务端做了收窄 ⇒ 以它为准（本地反查是启发式，可能裁错学院）
  if (serverScopeMajorIds.value && !serverScopeUnrestricted.value) {
    return majorOptions.value.filter((m) => serverScopeMajorIds.value.has(m.majorId))
  }
  // 服务端没收窄（缺口）或没取到 ⇒ 本地兜底
  return !isCollegeAdmin.value
    ? majorOptions.value
    : (scopeCollege.value ? majorOptions.value.filter((m) => m.collegeId === scopeCollege.value.collegeId) : [])
})

/**
 * 表格数据 —— 学院管理员的第二道收窄。
 *
 * 【为什么后端收了还要再收一道】
 *   后端 `ImpPermissionSupport#applyTicketScope` 按 `sys_user_ext.college_id` 收窄，
 *   **该列为空时按「不受限」放行全校**（与教务处同一分支）—— 2026-10-10 实测：
 *   只绑了部门、没绑学院的学院管理员账号，本接口返回的是全校工单。
 *   本页按 `sys_dept.dept_id → org_college.dept_id`（**另一来源**）反查本院，
 *   两道合起来才能封住这个缺口。
 *
 * 【与后端口径对齐的两点】
 *   ① `major_id` 为 null 的行（「专业未识别」那类）归不到任何学院，学院管理员一律看不到；
 *   ② **责任人是我自己的单必须保留** —— 后端的学院分支是
 *      `major_id IN (本院专业) OR owner_user_id = 我`，派单是教务处指派的，
 *      只按专业收窄会让被指派的人看不到自己的单。前端这一道不能比后端更严。
 *
 * 【fail-closed】学院管理员但反查不到本院 ⇒ 返回空数组，不展示全校。
 */
const visibleList = computed(() => {
  if (!isCollegeAdmin.value) return ticketList.value
  if (!myMajorIds.value) return []
  const me = userStore.id
  return ticketList.value.filter(
    (r) =>
      (r.majorId != null && myMajorIds.value.has(r.majorId)) ||
      (me != null && me !== '' && String(r.ownerUserId) === String(me))
  )
})

/** 页头范围说明（空字符串 = 不渲染该行） */
const scopeHintText = computed(() => {
  if (!isCollegeAdmin.value) return ''
  return scopeCollege.value
    ? `学院管理员 · 仅显示本院专业（${scopeCollege.value.collegeName}）的工单`
    : '学院管理员 · 仅显示本院专业的工单'
})

/** 表格空态文案：区分「范围没裁定出来」与「确实没有数据」 */
const emptyText = computed(() => {
  if (isCollegeAdmin.value && scopeFailed.value) return '未能确定当前账号所属学院，暂不展示数据'
  if (isCollegeAdmin.value) return '本院暂无脏数据工单'
  return '暂无脏数据工单'
})

/**
 * 学院范围裁定（必须在学院档案与专业档案都加载后调用）。
 *
 * 链路：`getInfo` 下发的 `user.deptId`（sys_dept）→ 在 org_college 里按 `deptId` 反查
 * → 得 `collegeId` → 收窄列表与专业下拉。
 * ★ 反查不到时**不回落成全校**，而是置 `scopeFailed`，由 `getList()` 短路不取数。
 *   口径与 `views/major/index.vue#applyCollegeScope` 保持一致（多页同一件事，别各自漂移）。
 * ★ 同一个 `dept_id` 可能挂多条学院档案（测试库里 college 1 / 5 都是 dept 200，
 *   2 / 17 都是 dept 201），取 `collegeId` 最小的一条 —— 生产库一 dept 一学院，不受影响。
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
        .filter((c) => String(c.deptId) === String(deptId))
        .sort((a, b) => a.collegeId - b.collegeId)[0] || null
  scopeCollege.value = hit
  scopeFailed.value = !hit
  return !!hit
}

/** 采样判断后端是否真的按本院收窄（出现别院专业的工单 ⇒ 没收到），命中一次即置位 */
function markScopeBackendOpen() {
  if (scopeBackendOpen.value || !myMajorIds.value) return
  const open = ticketList.value.some((r) => r.majorId != null && !myMajorIds.value.has(r.majorId))
  if (open) scopeBackendOpen.value = true
}

/**
 * 闭环率显示。
 *
 * ★ 2026-11-01 修：后端 `DqTicketStatsVo#closeRate` 下发的是 **0~1 的比率**
 *   （VO 字段注释原文「闭环率（0~1，保留 2 位；工单总数为 0 时为 null）」），不是百分数。
 *   原写法 `r + '%'` 直接拼串，8/17 算出 0.47 就显示成「0.47%」（应为 47.06%）——
 *   业务侧看到「8 张已闭环 / 总计 17 / 闭环率 0.47%」当场就发现了。
 *   这里 ×100 换算成百分数，再去掉无意义的 .00（47.00% → 47%），保留两位小数。
 *   ⚠️ 若后端日后改成直接下发百分数，本处必须同步去掉 ×100 —— 契约见上述 VO 字段注释。
 * ★ 工单总数为 0 时后端返回 null，保持「—」：区分「没数据」与「一张都没闭环」。
 */
const closeRateText = computed(() => {
  const r = stats.value?.closeRate
  if (r === null || r === undefined) return '—'
  const rate = Number(r)
  if (Number.isNaN(rate)) return '—'
  const pct = (rate * 100).toFixed(2)
  return (pct.endsWith('.00') ? pct.slice(0, -3) : pct) + '%'
})

function nz(v) {
  return v === null || v === undefined ? 0 : v
}

function majorName(majorId) {
  if (majorId === null || majorId === undefined) return '—'
  const hit = majorOptions.value.find((m) => m.majorId === majorId)
  return hit ? hit.majorName : String(majorId)
}

/**
 * 导入批次下拉的可读标签（筛选栏与派单弹窗共用一份，避免两处各写一遍而漂移）。
 *
 * ★ 2026-10-10：后端 `ImpBatchVo` **没有 batchName**（只下发 importId / batchId / yearId，
 *   批次名与学年名都刻意不下发），原写法 `item.batchName || '#' + item.importId` 因此
 *   恒回退成 `#8007` 这种裸 ID —— 人能选中，但不知道选的是哪一批。
 *   改用后端确实有值的三件套拼成人话：**数据类型 · 源文件名（上传时间）**。
 *   `dataType` 走字典 `eval_imp_data_type`（enroll 招生数据 / employ 就业数据 / …），
 *   文件名同批重传时靠「上传时间」区分（如 import 9005、9006 是同一份文件传了两次）。
 */
function batchLabel(item) {
  if (!item) return ''
  const type = selectDictLabel(eval_imp_data_type.value, item.dataType) || item.dataType || '未分类'
  const name = item.fileName || '未命名文件'
  // uploadTime 可能是 'YYYY-MM-DD HH:mm:ss' 也可能是 ISO 串，统一截成「MM-DD HH:mm」
  const time = item.uploadTime ? String(item.uploadTime).slice(5, 16).replace('T', ' ') : ''
  return time ? `${type} · ${name}（${time}）` : `${type} · ${name}`
}

function onOverdueChange(val) {
  queryParams.value.overdueFlag = val ? 1 : undefined
  handleQuery()
}

function getList() {
  // 学院管理员但没能裁定出本院 ⇒ 不取数：后端此时按「不受限」放行全校，取了就是越权展示
  if (isCollegeAdmin.value && scopeFailed.value) {
    ticketList.value = []
    total.value = 0
    stats.value = {}
    loading.value = false
    return
  }
  loading.value = true
  listDqTicket(queryParams.value)
    .then((res) => {
      ticketList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
      markScopeBackendOpen()
    })
    .catch(() => {
      ticketList.value = []
      total.value = 0
      loading.value = false
    })
}

/** 统计失败不阻断列表（failure ≠ 无数据），只把统计位显示成 0 —— 但闭环率保持 — */
function loadStats() {
  // 同 getList 的短路：范围没裁定出来时，统计条会显示全校数字，比不显示更误导
  if (isCollegeAdmin.value && scopeFailed.value) {
    stats.value = {}
    return
  }
  statsDqTicket(queryParams.value)
    .then((res) => {
      stats.value = res.data || {}
    })
    .catch(() => {
      stats.value = {}
    })
}

function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
  loadStats()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  overdueOnly.value = false
  queryParams.value.overdueFlag = undefined
  handleQuery()
}

/**
 * 筛选框批次下拉：只出「我可见范围内确实有工单」的批次（学院管理员＝本院）。
 * ★ 失败时**不降级成全量批次清单** —— 那等于把别的学院的批次又摆回下拉里，正是要修的问题。
 */
function loadFilterBatchOptions() {
  return listTicketImportBatchOptions()
    .then((res) => { filterBatchOptions.value = res.data || [] })
    .catch(() => {
      filterBatchOptions.value = []
      proxy.$modal.msgError('导入批次筛选列表加载失败（GET /sztb/imp/ticket/options/importBatch），请刷新重试')
    })
}

/**
 * 派单弹窗批次下拉：全量批次（要能选到「还没派过单」的批次，故不能用筛选框那个接口）。
 * ★ **懒加载**：只在真正打开派单弹窗时调（见 handleDispatch），不在 loadOptions 里预拉 ——
 *   这份清单是全校批次，学院管理员 / 专业负责人没有派单权限、进不了那个弹窗，
 *   页面加载时替他拉一遍，等于又把人家的全校批次摆出来了。
 */
function loadDispatchBatchOptions() {
  return listImpBatch({ pageNum: 1, pageSize: 200 })
    .then((res) => { dispatchBatchOptions.value = res.rows || [] })
    .catch(() => { dispatchBatchOptions.value = [] })
}

function loadOptions() {
  loadFilterBatchOptions()
  listUser({ pageNum: 1, pageSize: 200 }).then((res) => { userOptions.value = res.rows || [] }).catch(() => { userOptions.value = [] })
}

/** 专业档案：既是「涉及专业」列名的映射源，也是本院专业集合的来源（每行带 collegeId） */
function loadMajorList() {
  return listMajor({ pageNum: 1, pageSize: 200 })
    .then((res) => { majorOptions.value = res.rows || [] })
    .catch(() => { majorOptions.value = []; proxy.$modal.msgError('专业列表加载失败（GET /sztb/org/major/list），相关专业暂显示为数字，请刷新重试') })
}

function handleDispatch() {
  dispatchForm.value = {
    importId: undefined,
    ownerUserId: undefined,
    ownerDept: undefined,
    ruleCode: undefined,
    priority: undefined,
    slaWorkdays: undefined,
    remark: undefined
  }
  proxy.resetForm('dispatchRef')
  dispatchOpen.value = true
  // 到这里才拉全量批次清单（懒加载，见 loadDispatchBatchOptions 注释）
  loadDispatchBatchOptions()
}

function submitDispatch() {
  proxy.$refs['dispatchRef'].validate((valid) => {
    if (!valid) return
    dispatchDqTicket(dispatchForm.value).then(() => {
      proxy.$modal.msgSuccess('派单成功')
      dispatchOpen.value = false
      getList()
      loadStats()
      // 刚派单的批次现在「有工单」了，筛选下拉可能因此多出一项
      loadFilterBatchOptions()
    })
  })
}

function handleStart(row) {
  proxy.$modal.confirm('开始处理工单「' + (row.ticketCode || row.ticketId) + '」？').then(function () {
    return startDqTicket(row.ticketId)
  }).then(() => {
    getList()
    loadStats()
    proxy.$modal.msgSuccess('已开始处理')
  }).catch(() => {})
}

function handleClose(row) {
  current.value = row
  closeForm.value = { closeEvidenceFileId: undefined, remark: undefined }
  closeOpen.value = true
  // 佐证附件下拉不进页面看不到，弹窗一开就补拉
  if (!fileOptions.value.length) loadFileOptions()
}

function submitClose() {
  closeDqTicket(current.value.ticketId, closeForm.value).then(() => {
    proxy.$modal.msgSuccess('已闭环')
    closeOpen.value = false
    getList()
    loadStats()
  })
}

/**
 * 「升级」按钮是否出现 —— 与后端 escalate 的三道守卫逐条对齐（顺序也一致，便于比对）：
 *   ① 已闭环：`该工单已闭环，无需升级`
 *   ② 已升级过（escalate_level 上限 1）：`该工单已升级过（升级层级上限 1），请直接办理并闭环`
 *   ③ 未超时 / 没定过时限：`该工单尚未超时`
 * 三个条件任一不满足就不渲染按钮，避免点进去才报错（原本已闭环的工单也照样显示升级）。
 *
 * ★ 日期解析：后端下发 `YYYY-MM-DD HH:mm:ss`，原生 Date 对这种格式在部分浏览器（旧 Safari）
 *   不认，先换成 `YYYY/MM/DD HH:mm:ss` 再比较 —— 全平台都认这一种。
 * ★ 前端判定只用于「显不显示」，不作为放行依据：后端仍会再校验一遍。
 *
 * @param {object} row 工单行数据（DqTicketVo）
 * @returns {boolean} true = 显示升级按钮
 */
function canEscalate(row) {
  if (!row) return false
  if (row.ticketStatus === 'closed') return false
  if ((row.escalateLevel || 0) >= 1) return false
  if (!row.slaDueAt) return false
  const due = new Date(String(row.slaDueAt).replace(/-/g, '/'))
  if (Number.isNaN(due.getTime())) return false
  return due.getTime() < Date.now()
}

function handleEscalate(row) {
  proxy.$modal.confirm('升级工单「' + (row.ticketCode || row.ticketId) + '」？').then(function () {
    return escalateDqTicket(row.ticketId)
  }).then(() => {
    getList()
    loadStats()
    proxy.$modal.msgSuccess('已升级')
  }).catch(() => {})
}

/**
 * 启动编排 —— 顺序有硬依赖，别改成各自并行发起：
 *   ① 学院档案必须先就位：学院管理员的「本院」靠 `deptId` 反查它算出；
 *   ② 专业档案（每行带 `collegeId`）就位后才能算出「本院专业集合」；
 *   ③ `applyCollegeScope()` 据此决定「列表 / 统计取不取数」「专业下拉列哪些」；
 *   ④ 最后才是列表与统计取数。
 * （学院档案走 `utils/optionSources` 的全局单例缓存，多页并发时不会重复请求；
 *   专业候选范围 `loadMajorScopeOptions()` 只喂下拉、不参与范围裁定，可与①②并行；
 *   `loadOptions()` 里的批次 / 人员下拉与学院范围无关，可并行发起。）
 */
async function boot() {
  const [loadedColleges, loadedScopeMajors] = await Promise.all([
    loadCollegeOptions(),
    loadMajorScopeOptions()
  ])
  colleges.value = loadedColleges.map((c) => ({
    collegeId: c.value,
    collegeName: c.label,
    deptId: c.raw?.deptId ?? null
  }))
  serverScopeMajorIds.value = loadedScopeMajors == null
    ? null
    : new Set(loadedScopeMajors.map((m) => m.value))
  serverScopeUnrestricted.value = isMajorScopeUnrestricted(loadedScopeMajors)
  await loadMajorList()
  applyCollegeScope()
  loadOptions()
  getList()
  loadStats()
}

boot()
</script>

<style scoped>
.stat-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 18px;
  padding: 10px 4px 14px;
  font-size: 13px;
  color: var(--mju-text-secondary, #6b7280);
}
.stat-item b {
  font-size: 15px;
  color: var(--mju-text-primary, #111827);
  margin-left: 2px;
}
.stat-item.is-warn b {
  color: #d97706;
}
/* 统计条口径提示（仅学院管理员未绑学院时出现，见 scopeBackendOpen） */
.scope-note {
  margin: -6px 0 10px;
  font-size: 12px;
  line-height: 18px;
  color: var(--mju-text-muted, #9ca3af);
}
</style>
