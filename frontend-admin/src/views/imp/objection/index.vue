<!-- 口径异议（模块 09 数据导入与质量）
     接口契约：ruoyi-sztb/.../imp/controller/DqObjectionController.java  @RequestMapping("/sztb/imp/objection")
       GET  /sztb/imp/objection/list                 权限 sztb:dqObjection:list  分页列表（A 线：res.rows）
       GET  /sztb/imp/objection/options/indicator    权限 sztb:dqObjection:list  「指标编码」下拉（R&lt;List&gt; ⇒ res.data）
       GET  /sztb/imp/objection/{objectionId}        权限 sztb:dqObjection:query 详情
     ⚠ 「发起专业」的候选范围另借两个接口（**不在本模块**）：`/sztb/batch/batchMajor/list`
       （参评范围，权限 sztb:batchMajor:list —— 专业负责人没有）与 `/sztb/fill/submission/list`
       （该批次已建册），取并集；任一路成功即可用，两路都失败时不下发全量专业。
       POST /sztb/imp/objection                      权限 sztb:dqObjection:add   发起（专业提报，无需审核）
       POST /sztb/imp/objection/reply/{objectionId}  权限 sztb:dqObjection:reply 核复（仅教务处，仅 pending 可核复）
     后端菜单 menu_id=2286（visible=0，侧边栏不显示，入口走 roleMenu.js 顶栏矩阵）。
     ⚠ 同一批次同一专业同一指标只能有一条待核复的异议，重复发起会被拦下；
       核复只登记结论，**不修改任何已定格数据**（BR-DQ-05）。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">口径异议</h2>
      </div>
      <!-- 数据范围说明：学院管理员只看本院专业的异议。范围由脚本 applyCollegeScope 裁定，
           此处只负责把「你现在看的是哪一片数据」说清楚，避免误以为能看到全校。 -->
      <p v-if="scopeHintText" class="mju-head-sub">{{ scopeHintText }}</p>
    </div>

    <!-- 学院范围未裁定：学院管理员但反查不到本院 → 不展示全校，明确告知原因 -->
    <data-fallback-alert
      :show="scopeFailed"
      title="未能确定当前账号所属学院"
    />

    <!-- 后端未按本院收窄：账号没绑 sys_user_ext.college_id，后端按「不受限」放行全校
         → 行数据已由本页按本院过滤，但「共 N 条」仍是后端口径，必须说清楚 -->
    <data-fallback-alert
      :show="scopeBackendOpen"
      title="该账号尚未绑定学院，条数合计可能仍是全校口径"
    />

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px"  class="page-card filter-card">
      <el-form-item label="评审批次" prop="batchId">
        <el-select v-model="queryParams.batchId" placeholder="请选择批次" clearable filterable style="width: 200px">
          <el-option v-for="item in batchOptions" :key="item.batchId" :label="item.batchName" :value="item.batchId" />
        </el-select>
      </el-form-item>
      <el-form-item label="发起专业" prop="majorId">
        <!-- 学院管理员的专业下拉只列本院专业：后端不对本接口的专业选项做过筛，
             列出别院专业等于给了「选了必然查空」的假入口 -->
        <el-select v-model="queryParams.majorId" :placeholder="isCollegeAdmin ? '请选择本院专业' : '请选择专业'" clearable filterable style="width: 170px">
          <el-option v-for="item in selectableMajors" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
        </el-select>
      </el-form-item>
      <el-form-item label="核复状态" prop="replyStatus">
        <el-select v-model="queryParams.replyStatus" placeholder="请选择状态" clearable style="width: 140px">
          <el-option v-for="dict in eval_objection_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="只看超时" prop="overdueFlag">
        <!-- ★ 2026-10-10：与脏数据工单页同款 —— el-checkbox 改 el-switch（搜索栏统一开关形态）。
             开 = 只看超时未核复（queryParams.overdueFlag=1）；关 = 全部（不传该参数）。
             状态文字跟着开关走，避免「开关没开、旁边却写着只看超时未核复」的歧义。 -->
        <el-switch
          v-model="overdueOnly"
          :active-text="overdueOnly ? '只看超时未核复' : '查看全部异议'"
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
        <span class="card-title-icon"><el-icon><ChatDotSquare /></el-icon></span>
        <span class="card-title">口径异议</span>
        <span class="card-head-extra">共 {{ total }} 条异议</span>
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:dqObjection:add']">发起异议</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="visibleList">
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="批次" align="left" min-width="170" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ batchName(scope.row.batchId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="发起专业" align="left" min-width="150" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ scope.row.majorName || majorName(scope.row.majorId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="指标编码" align="center" prop="indicatorCode" width="150" />
        <el-table-column label="异议内容" align="left" prop="content" min-width="240" :show-overflow-tooltip="true" />
        <el-table-column label="发起人" align="center" width="120">
          <template #default="scope">
            <span>{{ scope.row.applyUserName || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="发起时间" align="center" prop="applyTime" width="130" />
        <el-table-column label="核复时限" align="center" prop="slaDueAt" width="130" />
        <el-table-column label="核复状态" align="center" width="110">
          <template #default="scope">
            <dict-tag :options="eval_objection_status" :value="scope.row.replyStatus" />
          </template>
        </el-table-column>
        <el-table-column label="核复说明" align="left" prop="replyContent" min-width="200" :show-overflow-tooltip="true" />
        <el-table-column label="操作" align="center" width="120" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button
              link type="primary" icon="EditPen"
              v-if="scope.row.replyStatus === 'pending'"
              @click="handleReply(scope.row)" v-hasPermi="['sztb:dqObjection:reply']"
            >核复</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">{{ emptyText }}</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <!-- 发起异议 -->
    <el-dialog title="发起口径异议" v-model="open" width="640px" append-to-body>
      <el-form ref="objectionRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="评审批次" prop="batchId">
          <el-select v-model="form.batchId" placeholder="请选择评审批次" filterable style="width: 100%" @change="handleFormBatchChange">
            <el-option v-for="item in batchOptions" :key="item.batchId" :label="item.batchName" :value="item.batchId" />
          </el-select>
        </el-form-item>
        <el-form-item label="发起专业" prop="majorId">
          <!-- ★ 专业随批次收窄：只能选「该批次参评范围 ∪ 该批次已建册」里的专业（口径见 batchMajorIds 注释）。
               未选批次时禁用而不是给全量 —— 全量会让用户选出该批次根本没有的专业。 -->
          <el-select
            v-model="form.majorId"
            placeholder="请选择发起专业"
            filterable
            :disabled="!form.batchId || majorScopeLoading"
            :loading="majorScopeLoading"
            style="width: 100%"
          >
            <el-option v-for="item in dialogMajorOptions" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
            <!-- 空态：直接用文本，继承 EP `.el-select-dropdown__empty` 自带的居中浅色样式。
                 ⚠ 不要塞自定义 class —— 下拉是 teleport 到 body 的 popper，本页 scoped 样式够不到。 -->
            <template #empty>{{ dialogMajorEmptyText }}</template>
          </el-select>
        </el-form-item>
        <el-form-item label="提报册" prop="submissionId">
          <el-select
            v-model="form.submissionId"
            placeholder="选填：请选择关联提报册"
            filterable
            clearable
            :loading="submissionOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in submissionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="指标编码" prop="indicatorCode">
          <!-- 下拉取异议专用选项接口（/sztb/imp/objection/options/indicator）：
               与列表同权限（教务处/学院管理员/专业负责人都有），且后端已按归属图分好组，
               `el-option-group` 直接渲染即可（招生图/就业图置顶，勿前端重排）。
               后端 create 会校验编码必须存在于指标字典中 ⇒ 能选就不会填错。 -->
          <el-select
            v-model="form.indicatorCode"
            :placeholder="indicatorDenied ? '选填：直接输入指标编码' : '选填：请选择指标'"
            filterable
            clearable
            :allow-create="indicatorDenied"
            default-first-option
            :loading="indicatorLoading"
            style="width: 100%"
          >
            <el-option-group v-for="g in indicatorGroups" :key="g.label" :label="g.label">
              <el-option v-for="opt in g.options" :key="opt.value" :label="opt.label" :value="opt.value" />
            </el-option-group>
          </el-select>
        </el-form-item>
        <el-form-item label="异议内容" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="说明口径异议的具体内容与依据" />
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 核复 -->
    <el-dialog title="核复口径异议" v-model="replyOpen" width="620px" append-to-body>
      <el-form ref="replyRef" :model="replyForm" :rules="replyRules" label-width="110px" style="margin-top: 12px">
        <el-form-item label="异议内容">
          <span class="plain-text">{{ (current.content || '').slice(0, 200) }}</span>
        </el-form-item>
        <el-form-item label="核复结论" prop="replyStatus">
          <el-radio-group v-model="replyForm.replyStatus">
            <el-radio v-for="dict in replyOptions" :key="dict.value" :value="dict.value">{{ dict.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="核复说明" prop="replyContent">
          <el-input v-model="replyForm.replyContent" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="必填：核复依据与结论说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitReply">确 定</el-button>
          <el-button @click="replyOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ImpObjection">
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { ChatDotSquare, EditPen } from '@element-plus/icons-vue'
import { listDqObjection, addDqObjection, replyDqObjection, listObjectionIndicatorOptions } from '@/api/sztb/imp/dqObjection'
import { listBatch } from '@/api/sztb/batch/batch'
import { listBatchMajor } from '@/api/sztb/batch/batchMajor'
import { listMajor } from '@/api/sztb/org/major'
import { listSubmission } from '@/api/sztb/fill/submission'
import { resolveMyMajorId } from '@/utils/myMajor'
import { useSztbDict } from '@/utils/sztbDict'
import { resolveMenuRole } from '@/utils/roleMenu'
import useUserStore from '@/store/modules/user'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { loadSubmissionOptions as fetchSubmissionOptions, loadCollegeOptions, loadMajorScopeOptions, isMajorScopeUnrestricted } from '@/utils/optionSources'

const { proxy } = getCurrentInstance()
const userStore = useUserStore()
const { eval_objection_status } = useSztbDict('eval_objection_status')

const objectionList = ref([])
const batchOptions = ref([])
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

const batchMajorIds = ref(null)
const majorScopeLoading = ref(false)
const majorScopeError = ref('')

const indicatorGroups = ref([])
const indicatorLoading = ref(false)
const indicatorDenied = ref(false)
/* 提报册下拉（原为裸 ID 上下选） */
const submissionOptions = ref([])
const submissionOptionsLoading = ref(false)
fetchSubmissionOptions().then(list => {
  submissionOptions.value = list
}).finally(() => { submissionOptionsLoading.value = false })
const open = ref(false)
const replyOpen = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const total = ref(0)
const overdueOnly = ref(false)
const current = ref({})

const data = reactive({
  form: {},
  replyForm: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    batchId: undefined,
    majorId: undefined,
    replyStatus: undefined,
    overdueFlag: undefined
  },
  rules: {
    batchId: [{ required: true, message: '评审批次不能为空', trigger: 'change' }],
    majorId: [{ required: true, message: '发起专业不能为空', trigger: 'change' }],
    content: [
      { required: true, message: '异议内容不能为空', trigger: 'blur' },
      { max: 1000, message: '异议内容长度不能超过 1000 个字符', trigger: 'blur' }
    ]
  },
  replyRules: {
    replyStatus: [{ required: true, message: '核复结论不能为空', trigger: 'change' }],
    replyContent: [
      { required: true, message: '核复说明不能为空', trigger: 'blur' },
      { max: 1000, message: '核复说明长度不能超过 1000 个字符', trigger: 'blur' }
    ]
  }
})

const { form, replyForm, queryParams, rules, replyRules } = toRefs(data)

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
/** 后端疑似未按本院收窄（取回来的行里出现了别院专业）→ 一次性置位，用于解释「共 N 条」口径 */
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
 *   后端 `ImpPermissionSupport#applyObjectionScope` 按 `sys_user_ext.college_id` 收窄，
 *   **该列为空时按「不受限」放行全校**（与教务处同一分支）—— 2026-10-10 实测：
 *   只绑了部门、没绑学院的学院管理员账号，本接口返回的是全校异议。
 *   本页按 `sys_dept.dept_id → org_college.dept_id`（**另一来源**）反查本院，
 *   两道合起来才能封住这个缺口。
 *
 * 【fail-closed】学院管理员但反查不到本院 ⇒ 返回空数组，不展示全校 ——
 *   学院管理员的语义就是「只看本院」，静默放宽成全校属于越权展示。
 * （`dq_objection.major_id` 是 NOT NULL，不存在「专业未识别」那种 null 归属行。）
 */
const visibleList = computed(() => {
  if (!isCollegeAdmin.value) return objectionList.value
  if (!myMajorIds.value) return []
  return objectionList.value.filter((r) => r.majorId != null && myMajorIds.value.has(r.majorId))
})

/** 页头范围说明（空字符串 = 不渲染该行） */
const scopeHintText = computed(() => {
  if (!isCollegeAdmin.value) return ''
  return scopeCollege.value
    ? `学院管理员 · 仅显示本院专业（${scopeCollege.value.collegeName}）的异议`
    : '学院管理员 · 仅显示本院专业的异议'
})

/** 表格空态文案：区分「范围没裁定出来」与「确实没有数据」 */
const emptyText = computed(() => {
  if (isCollegeAdmin.value && scopeFailed.value) return '未能确定当前账号所属学院，暂不展示数据'
  if (isCollegeAdmin.value) return '本院暂无口径异议'
  return '暂无口径异议'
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

/** 采样判断后端是否真的按本院收窄（出现别院专业 ⇒ 没收到），命中一次即置位 */
function markScopeBackendOpen() {
  if (scopeBackendOpen.value || !myMajorIds.value) return
  const open = objectionList.value.some((r) => r.majorId != null && !myMajorIds.value.has(r.majorId))
  if (open) scopeBackendOpen.value = true
}

/** 核复结论只取「采纳 / 不采纳」，排除 pending（后端不接受改回待核复） */
const replyOptions = computed(() =>
  (eval_objection_status.value || []).filter((d) => String(d.value) !== 'pending')
)

function batchName(batchId) {
  if (batchId === null || batchId === undefined) return '—'
  const hit = batchOptions.value.find((b) => b.batchId === batchId)
  return hit ? hit.batchName : String(batchId)
}

function majorName(majorId) {
  if (majorId === null || majorId === undefined) return '—'
  const hit = majorOptions.value.find((m) => m.majorId === majorId)
  return hit ? hit.majorName : String(majorId)
}

function onOverdueChange(val) {
  queryParams.value.overdueFlag = val ? 1 : undefined
  handleQuery()
}

/**
 * 弹窗「发起专业」选项 = 该批次范围 ∩ `selectableMajors`（本院/本专业 ∩ 服务端候选范围）。
 *
 * ★ 学院那一项是 2026-10-10 补的：后端的发起接口会经 `ImpPermissionSupport#majorError`
 *   校验「不能代别院专业办理」（学院管理员）—— 下拉里若照旧列出别院专业，
 *   用户是**选完点了确定才被拒**。这里提前裁掉，与列表 / 查询栏同一口径。
 * ★ 直接以 `selectableMajors` 为底（而不是各自再算一遍），两级收窄（本地反查 + 服务端）
 *   与查询栏同源，避免两处口径漂移。
 */
const dialogMajorOptions = computed(() => {
  if (!form.value.batchId || !batchMajorIds.value) return []
  const ids = batchMajorIds.value
  return selectableMajors.value.filter((m) => ids.has(m.majorId))
})

/** 弹窗「发起专业」空态文案（区分「没选批次」「没加载完」「加载失败」「批次下确实没有」） */
const dialogMajorEmptyText = computed(() => {
  if (!form.value.batchId) return '请先选择评审批次'
  if (majorScopeLoading.value) return '加载中…'
  if (majorScopeError.value) return majorScopeError.value
  if (!batchMajorIds.value) return '请先选择评审批次'
  if (!batchMajorIds.value.size) return '该批次暂无参评专业'
  if (!dialogMajorOptions.value.length) {
    return isCollegeAdmin.value ? '该批次没有本院的参评专业' : '该批次的参评专业不在专业档案中'
  }
  return '暂无匹配的专业'
})

/** 批次一旦变更，已选专业大概率不在新范围内 —— 直接清空，避免留下越界值 */
function handleFormBatchChange(val) {
  form.value.majorId = undefined
  loadBatchMajorScope(val)
}

/**
 * 拉取「该批次可发起异议的专业」
 *
 * 两路各自独立降级（原因见 batchMajorIds 注释）；用 token 防竞态（连点批次时旧响应可能后到）。
 */
let majorScopeToken = 0
function loadBatchMajorScope(batchId) {
  majorScopeError.value = ''
  if (batchId === undefined || batchId === null || batchId === '') {
    batchMajorIds.value = null
    return Promise.resolve()
  }
  const token = ++majorScopeToken
  majorScopeLoading.value = true
  batchMajorIds.value = null
  return Promise.allSettled([
    // 参评范围。★ 显式 yearId:null —— 已有 batchId 收窄，再跟随顶部学年切换器只会帮倒忙
    //   （切到别的学年时同一批次会查出空集）；listBatchMajor 声明了 yearScope:true，必须显式关闭。
    listBatchMajor({ batchId, inScopeFlag: '1', yearId: null, pageNum: 1, pageSize: 999 }),
    // 该批次已建册的专业（本接口未声明 yearScope，不跟随切换器）
    listSubmission({ batchId, pageNum: 1, pageSize: 999 })
  ]).then((results) => {
    if (token !== majorScopeToken) return
    const ids = new Set()
    let okCount = 0
    const [scopeRes, subRes] = results
    if (scopeRes.status === 'fulfilled') {
      okCount++
      ;(scopeRes.value.rows || []).forEach((m) => ids.add(m.majorId))
    }
    if (subRes.status === 'fulfilled') {
      okCount++
      // 兼容两种信封（fill 模块是 A 线平铺 res.rows）
      const rows = (subRes.value && subRes.value.data && subRes.value.data.rows) || subRes.value.rows || []
      rows.forEach((s) => ids.add(s.majorId))
    }
    if (!okCount) {
      majorScopeError.value = '该批次的参评专业加载失败，请刷新重试'
      batchMajorIds.value = null
      return
    }
    batchMajorIds.value = ids
  }).finally(() => {
    if (token === majorScopeToken) majorScopeLoading.value = false
  })
}

function getList() {
  // 学院管理员但没能裁定出本院 ⇒ 不取数：后端此时按「不受限」放行全校，取了就是越权展示
  if (isCollegeAdmin.value && scopeFailed.value) {
    objectionList.value = []
    total.value = 0
    loading.value = false
    return
  }
  loading.value = true
  listDqObjection(queryParams.value)
    .then((res) => {
      objectionList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
      markScopeBackendOpen()
    })
    .catch(() => {
      objectionList.value = []
      total.value = 0
      loading.value = false
    })
}

function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  overdueOnly.value = false
  queryParams.value.overdueFlag = undefined
  handleQuery()
}

function cancel() {
  open.value = false
  reset()
}

function reset() {
  form.value = {
    batchId: undefined,
    majorId: undefined,
    submissionId: undefined,
    indicatorCode: undefined,
    content: undefined,
    remark: undefined
  }
  // 批次范围随弹窗关闭一并作废，下次新增重拉（同时让在途响应失效）
  majorScopeToken++
  batchMajorIds.value = null
  majorScopeLoading.value = false
  majorScopeError.value = ''
  proxy.resetForm('objectionRef')
}


async function handleAdd() {
  reset()
  const myMajorId = await resolveMyMajorId()
  if (myMajorId != null) {
    const subs = await fetchSubmissionOptions()
    const mine = subs.filter((s) => s.majorId === myMajorId)
    const hit = mine.find((s) => s.raw && s.raw.current) || mine[0]
    if (hit && hit.batchId != null) {
      form.value.batchId = hit.batchId
      await loadBatchMajorScope(hit.batchId)
      if (batchMajorIds.value && batchMajorIds.value.has(myMajorId)) form.value.majorId = myMajorId
    }
  }
  open.value = true
}

function submitForm() {
  proxy.$refs['objectionRef'].validate((valid) => {
    if (!valid) return
    // 兜底：专业必须落在所选批次的范围内。下拉已做限制，这里防「勾选后批次范围又变了」这类竞态
    if (batchMajorIds.value && form.value.majorId != null && !batchMajorIds.value.has(form.value.majorId)) {
      proxy.$modal.msgError('所选专业不在该批次的参评范围内，请重新选择')
      return
    }
    addDqObjection(form.value).then(() => {
      proxy.$modal.msgSuccess('已发起异议')
      open.value = false
      getList()
    })
  })
}

function handleReply(row) {
  current.value = row
  replyForm.value = { replyStatus: undefined, replyContent: undefined }
  proxy.resetForm('replyRef')
  replyOpen.value = true
}

function submitReply() {
  proxy.$refs['replyRef'].validate((valid) => {
    if (!valid) return
    replyDqObjection(current.value.objectionId, replyForm.value).then(() => {
      proxy.$modal.msgSuccess('已核复')
      replyOpen.value = false
      getList()
    })
  })
}

/** 指标下拉 → 分组选项（按后端给的 groupName 分组，保持后端次序：招生图/就业图置顶）；
    取不到时退化为可自由输入（网络异常兜底，权限与列表同串不会再 403） */
function loadIndicatorOptions() {
  indicatorLoading.value = true
  listObjectionIndicatorOptions()
    .then((res) => {
      const rows = res.data || []
      const groups = []
      const byLabel = new Map()
      rows.forEach((i) => {
        const label = i.groupName || '其他'
        if (!byLabel.has(label)) {
          const g = { label, options: [] }
          byLabel.set(label, g)
          groups.push(g)
        }
        byLabel.get(label).options.push({
          value: i.indicatorCode,
          label: i.indicatorName ? `${i.indicatorName}（${i.indicatorCode}）` : i.indicatorCode
        })
      })
      indicatorGroups.value = groups
      indicatorDenied.value = false
    })
    .catch(() => {
      indicatorGroups.value = []
      indicatorDenied.value = true
    })
    .finally(() => { indicatorLoading.value = false })
}

function loadOptions() {
  listBatch({ pageNum: 1, pageSize: 200 }).then((res) => { batchOptions.value = res.rows || [] }).catch(() => { batchOptions.value = [] })
  loadIndicatorOptions()
}

/** 专业档案：既是「发起专业」列名的映射源，也是本院专业集合的来源（每行带 collegeId） */
function loadMajorList() {
  return listMajor({ pageNum: 1, pageSize: 200 })
    .then((res) => { majorOptions.value = res.rows || [] })
    .catch(() => { majorOptions.value = []; proxy.$modal.msgError('专业列表加载失败（GET /sztb/org/major/list），相关专业暂显示为数字，请刷新重试') })
}

/**
 * 启动编排 —— 顺序有硬依赖，别改成各自并行发起：
 *   ① 学院档案必须先就位：学院管理员的「本院」靠 `deptId` 反查它算出；
 *   ② 专业档案（每行带 `collegeId`）就位后才能算出「本院专业集合」；
 *   ③ `applyCollegeScope()` 据此决定「列表取不取数」「专业下拉列哪些」；
 *   ④ 最后才是列表取数。
 * （学院档案走 `utils/optionSources` 的全局单例缓存，多页并发时不会重复请求；
 *   专业候选范围 `loadMajorScopeOptions()` 只喂下拉、不参与范围裁定，可与①②并行；
 *   `loadOptions()` 里的批次 / 指标下拉与学院范围无关，可并行发起。）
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
}

boot()
</script>

<style lang="scss" scoped>
/* 表单行内说明（与 org/major、output/lists 等页同款，本工程为逐页 scoped 定义） */
.form-tip {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  line-height: 18px;
  color: var(--el-text-color-secondary);
}
</style>
