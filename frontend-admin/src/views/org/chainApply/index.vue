
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">产业链新增申请单</h2>
      </div>
      <!-- 数据范围说明：学院管理员只看本院、专业负责人只看本专业。范围由脚本 applyScope 裁定，
           此处只负责把「你现在看的是哪一片数据」说清楚，避免误以为能看到全校。 -->
      <p v-if="scopeHintText" class="mju-head-sub">{{ scopeHintText }}</p>
    </div>

    <!-- 范围未裁定：受限角色但反查/解析不出归属 → 不展示全校，明确告知原因 -->
    <data-fallback-alert
      :show="scopeFailed"
      title="未能确定当前账号所属学院"
    />
    <data-fallback-alert
      :show="majorFailed"
      title="未能确定当前账号所属专业"
    />

    <!-- 后端未按归属收窄：账号没绑 sys_user_ext.college_id / major_id，后端按「不受限」放行全校
         → 行数据已由本页按归属过滤，但分页合计仍是后端口径，必须说清楚 -->
    <data-fallback-alert
      :show="scopeBackendOpen"
      title="该账号尚未绑定归属，分页合计可能仍是全校口径"
    />

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="申请链名" prop="chainName">
        <el-input v-model="queryParams.chainName" placeholder="请输入链名" clearable style="width: 190px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="审批状态" prop="applyStatus">
        <el-select v-model="queryParams.applyStatus" placeholder="全部状态" clearable style="width: 150px">
          <el-option v-for="dict in eval_apply_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="发起专业" prop="applyMajorId">
        <!-- 受限角色的专业下拉只列自己范围内的专业：列出范围外的专业等于给了
             「选了必然查空」的假入口（后端 applyScope 与前端过滤都会把它滤没） -->
        <el-select v-model="queryParams.applyMajorId" :placeholder="majorPlaceholder" clearable filterable style="width: 200px">
          <el-option v-for="item in selectableMajors" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Connection /></el-icon></span>
        <span class="card-title">申请单列表</span>
        <!-- <span class="card-head-extra">共 {{ total }} 条</span> -->
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:chainApply:add']">新增申请</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <!-- ★ 2026-10-10：数据源由 applyList 换成 visibleList —— 学院管理员只出本院专业、
           专业负责人只出本人专业发起的申请单。后端已按 sys_user_ext 收窄一道，
           这里再从「部门→学院」/「我的专业」另一来源兜一道，见脚本 visibleList / applyScope。 -->
      <el-table v-loading="loading" :data="visibleList">
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="申请链名" align="left" prop="chainName" min-width="180" :show-overflow-tooltip="true" />
        <el-table-column label="拟挂行业" align="left" min-width="180" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ gbText(scope.row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="环节数" align="center" width="90">
          <template #default="scope">
            <span>{{ linkCount(scope.row) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="发起专业" align="left" min-width="160" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ majorName(scope.row.applyMajorId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" prop="applyStatus" width="110">
          <template #default="scope">
            <dict-tag :options="eval_apply_status" :value="scope.row.applyStatus" />
          </template>
        </el-table-column>
        <el-table-column label="审批意见 / 驳回理由" align="left" prop="auditReason" min-width="200" :show-overflow-tooltip="true" />
        <el-table-column label="落地链ID" align="center" prop="createdChainId" width="100">
          <template #default="scope">
            <span>{{ scope.row.createdChainId || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" align="center" prop="createTime" width="160" />
        <el-table-column label="操作" align="center" width="200" class-name="small-padding fixed-width">
          <template #default="scope">
            <el-button link type="primary" icon="View" v-hasPermi="['sztb:chainApply:query']" @click="handleDetail(scope.row)">详情</el-button>
            <!-- 改 / 撤 / 审 都只能对 pending 行：后端有状态收窄，这里镜像以免白点报错 -->
            <el-button
              v-if="scope.row.applyStatus === 'pending'"
              link type="primary" icon="Edit"
              v-hasPermi="['sztb:chainApply:edit']"
              @click="handleUpdate(scope.row)"
            >修改</el-button>
            <el-button
              v-if="scope.row.applyStatus === 'pending'"
              link type="success" icon="Select"
              v-hasPermi="['sztb:chainApply:audit']"
              @click="openAudit(scope.row, 'approve')"
            >通过</el-button>
            <el-button
              v-if="scope.row.applyStatus === 'pending'"
              link type="danger" icon="Close"
              v-hasPermi="['sztb:chainApply:audit']"
              @click="openAudit(scope.row, 'reject')"
            >驳回</el-button>
            <el-button
              v-if="scope.row.applyStatus === 'pending'"
              link type="danger" icon="Delete"
              v-hasPermi="['sztb:chainApply:remove']"
              @click="handleDelete(scope.row)"
            >删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="empty-text">{{ emptyText }}</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <!-- 新增 / 修改 -->
    <el-dialog :title="title" v-model="open" width="960px" append-to-body destroy-on-close>
      <el-form ref="applyRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="申请链名" prop="chainName">
          <el-input v-model="form.chainName" maxlength="100" show-word-limit placeholder="如 海洋装备产业链" />
        </el-form-item>
        <el-form-item label="拟挂行业" prop="gbId">
          <el-select v-model="form.gbId" placeholder="请选择拟挂行业（GB/T 4754）" clearable filterable style="width: 100%" @change="onGbChange">
            <el-option v-for="item in gbOptions" :key="item.gbId" :label="gbLabel(item)" :value="item.gbId" />
          </el-select>
        </el-form-item>
        <el-form-item label="拟建环节序列" prop="linksJson">
          <div class="links-editor">
            <el-table :data="linkRows" size="small" border max-height="260">
              <el-table-column label="序号" align="center" width="90">
                <template #default="scope">
                  <el-input-number v-model="scope.row.link_order" :min="1" :max="99" controls-position="right" size="small" style="width: 100%" />
                </template>
              </el-table-column>
              <el-table-column label="环节编码" min-width="110">
                <template #default="scope">
                  <el-input v-model="scope.row.link_code" size="small" placeholder="选填，留空自动生成" />
                </template>
              </el-table-column>
              <el-table-column label="环节名称" min-width="250">
                <template #default="scope">
                  <el-input v-model="scope.row.link_name" size="small" placeholder="请输入环节名称" />
                </template>
              </el-table-column>
              <el-table-column label="操作" align="center" width="70">
                <template #default="scope">
                  <el-button link type="danger" icon="Delete" size="small" @click="removeLinkRow(scope.$index)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
            <el-button class="links-add" size="small" icon="Plus" @click="addLinkRow">增加环节</el-button>
          </div>
        </el-form-item>
        <el-form-item label="发起专业" prop="applyMajorId">
          <!-- 同样只列范围内专业：后端 submitError 会拒「代其他学院 / 其他专业提报」，
               列出来等于让用户填完才被拒 -->
          <el-select v-model="form.applyMajorId" placeholder="请选择发起专业" filterable :disabled="majorLocked" style="width: 100%">
            <el-option v-for="item in selectableMajors" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="选填，可填写产业链建设目标、申报依据、建设规划等内容，最多500字符" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="submitLoading" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog title="申请单详情" v-model="detailOpen" width="760px" append-to-body>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="申请ID">{{ detail.applyId }}</el-descriptions-item>
        <el-descriptions-item label="申请链名">{{ detail.chainName || '—' }}</el-descriptions-item>
        <el-descriptions-item label="拟挂行业">{{ gbText(detail) }}</el-descriptions-item>
        <el-descriptions-item label="发起专业">{{ majorName(detail.applyMajorId) }}</el-descriptions-item>
        <el-descriptions-item label="审批状态">
          <dict-tag :options="eval_apply_status" :value="detail.applyStatus" />
        </el-descriptions-item>
        <el-descriptions-item label="落地链ID">{{ detail.createdChainId || '—' }}</el-descriptions-item>
        <el-descriptions-item label="审批意见 / 驳回理由" :span="2">{{ detail.auditReason || '—' }}</el-descriptions-item>
        <el-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</el-descriptions-item>
      </el-descriptions>

      <div class="detail-links-title">拟建环节序列（{{ detailLinks.length }} 条）</div>
      <el-table :data="detailLinks" size="small" border>
        <el-table-column label="序号" align="center" prop="link_order" width="90" />
        <el-table-column label="环节编码" align="center" prop="link_code" width="120" />
        <el-table-column label="环节名称" align="left" prop="link_name" min-width="180" />
        <template #empty>
          <span class="empty-text">该申请单未填写环节序列</span>
        </template>
      </el-table>
    </el-dialog>

    <!-- 审批（通过 / 驳回） -->
    <el-dialog :title="auditMode === 'approve' ? '审批通过' : '审批驳回'" v-model="auditOpen" width="560px" append-to-body destroy-on-close>
      <el-form ref="auditRef" :model="auditForm" :rules="auditRules" label-width="90px">
        <el-form-item label="申请链名">
          <span>{{ auditForm.chainName || '—' }}</span>
        </el-form-item>
        <el-form-item label="审批意见" prop="reason">
          <el-input
            v-model="auditForm.reason"
            type="textarea" :rows="4" maxlength="500" show-word-limit
            :placeholder="auditMode === 'approve' ? '选填，如 符合区域产业规划，同意入库' : '必填：请写清楚驳回理由（提报方可见）'"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button :type="auditMode === 'approve' ? 'success' : 'danger'" :loading="submitLoading" @click="submitAudit">
            {{ auditMode === 'approve' ? '确认通过' : '确认驳回' }}
          </el-button>
          <el-button @click="auditOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="OrgChainApply">
import {
  listChainApply, getChainApply, addChainApply, updateChainApply,
  delChainApply, approveChainApply, rejectChainApply
} from '@/api/sztb/org/chainApply'
import { listGbIndustry } from '@/api/sztb/org/gbIndustry'
import { listMajor } from '@/api/sztb/org/major'
import { loadCollegeOptions, loadMajorScopeOptions, isMajorScopeUnrestricted } from '@/utils/optionSources'
import { resolveMenuRole } from '@/utils/roleMenu'
import { useSztbDict } from '@/utils/sztbDict'
import { resolveMyMajorId } from '@/utils/myMajor'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
// ⚠ 本仓 user store 是**默认导出**（`export default useUserStore`），不是命名导出 ——
//   写成 `import { useUserStore }` 会直接 SyntaxError ⇒ 路由导航失败、整页空白
import useUserStore from '@/store/modules/user'
import { Connection } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_apply_status } = useSztbDict('eval_apply_status')
const userStore = useUserStore()

const applyList = ref([])
const gbOptions = ref([])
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
const open = ref(false)
const detailOpen = ref(false)
const auditOpen = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const submitLoading = ref(false)
const total = ref(0)
const title = ref('')
const auditMode = ref('approve')
const detail = ref({})
const linkRows = ref([])

const data = reactive({
  form: {},
  auditForm: { applyId: undefined, chainName: '', reason: '' },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    chainName: undefined,
    applyStatus: undefined,
    applyMajorId: undefined
  },
  rules: {
    chainName: [
      { required: true, message: '申请链名不能为空', trigger: 'blur' },
      { max: 100, message: '申请链名长度不能超过 100 个字符', trigger: 'blur' }
    ],
    applyMajorId: [{ required: true, message: '发起专业不能为空', trigger: 'change' }],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  },
  auditRules: {}
})

const { queryParams, form, auditForm, rules, auditRules } = toRefs(data)

/** 专业负责人锁定发起专业（后端只认本人绑定的专业）；其他角色可选（代提报） */
const majorLocked = ref(false)

/* ==================== 数据范围（学院 / 专业两级隔离） ==================== */

/**
 * 本页的业务角色 —— 决定数据范围收窄到哪一级。
 *
 * 与 `views/major/index.vue` / `views/snapshot/gate/index.vue` / `views/imp/*` 同源
 * （都走 `resolveMenuRole`，与顶部菜单 / 落地页一致）。
 * ★ 不能只看「有没有 deptId」：教务处 / 校领导账号同样挂在某个部门下，
 *   但他们的口径是全校，只看 deptId 会把教务处也误锁成某个学院。
 */
const menuRole = computed(() => resolveMenuRole(userStore.roles))
/** 学院管理员：按「本院专业」收窄 */
const isCollegeAdmin = computed(() => menuRole.value === 'college')
/** 专业负责人：按「本人专业」收窄 */
const isMajorLeader = computed(() => menuRole.value === 'major')

/** 学院档案（归一化成 { collegeId, collegeName, deptId } —— deptId 是反查的挂接点） */
const colleges = ref([])
/** 反查出的本院档案；未识别到为 null */
const scopeCollege = ref(null)
/** 学院管理员但未能反查出本院 → 不展示全校，改为空态 + 提示 */
const scopeFailed = ref(false)
/** 解析出的本人专业ID；未识别到为 null */
const myMajorId = ref(null)
/** 专业负责人但解析不出本专业 → 不展示全校，改为空态 + 提示 */
const majorFailed = ref(false)
/**
 * 后端疑似未按归属收窄（取回来的行里出现了范围外的专业）→ 一次性置位。
 * 用于给出「分页合计仍是全校口径」的提示：后端 total 是它自己算的，
 * 前端收窄不了它，只能把口径差异说出来，不能装作一致。
 */
const scopeBackendOpen = ref(false)

/**
 * 当前受限的专业ID集合。
 *
 * · 学院管理员 → 本院全部专业（由 `majorOptions` 里每行的 `collegeId` 算出）
 * · 专业负责人 → 只有本人专业
 * · 其他角色（教务处 / 校领导 / 超管）→ `null` = 不做前端收窄（口径本就是全校）
 */
const scopeMajorIds = computed(() => {
  if (isCollegeAdmin.value) {
    if (!scopeCollege.value) return null
    const ids = new Set()
    majorOptions.value.forEach((m) => {
      if (m.collegeId === scopeCollege.value.collegeId) ids.add(m.majorId)
    })
    return ids
  }
  if (isMajorLeader.value) {
    return myMajorId.value == null ? null : new Set([myMajorId.value])
  }
  return null
})

/**
 * 专业下拉可选项 —— 两级来源，**服务端优先**：
 *
 *   ① 服务端：`GET /sztb/org/major/options/major`（`loadMajorScopeOptions()`）按
 *      `sys_user_ext` 收窄 —— 专业负责人＝本专业、学院管理员＝本院、无绑定＝全校。
 *      与列表接口的收窄同源，是权威口径。
 *   ② 本地兜底：`/sztb/org/major/list` 不做行级过滤，故学院管理员按
 *      `deptId → org_college` 反查的本院 `collegeId` 收窄、专业负责人按 `resolveMyMajorId()` 收窄。
 *      **只在服务端没做收窄时才用。**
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
  if (isCollegeAdmin.value) {
    if (!scopeCollege.value) return []
    return majorOptions.value.filter((m) => m.collegeId === scopeCollege.value.collegeId)
  }
  if (isMajorLeader.value) {
    if (myMajorId.value == null) return []
    return majorOptions.value.filter((m) => m.majorId === myMajorId.value)
  }
  return majorOptions.value
})

/** 搜索栏「发起专业」下拉的占位文案 */
const majorPlaceholder = computed(() => {
  if (isCollegeAdmin.value) return '本院专业'
  if (isMajorLeader.value) return '本专业'
  return '全部专业'
})

/**
 * 表格数据 —— 受限角色的第二道收窄。
 *
 * 【为什么后端收了还要再收一道】
 *   后端 `DimChainApplyServiceImpl#applyScope` 按 `sys_user_ext` 的
 *   `college_id` / `major_id` 收窄，**两项均为空时按「不受限」放行全校**
 *   （与教务处同一分支）—— 2026-10-10 实测：只绑了部门、没绑学院的学院管理员账号，
 *   本接口返回的是全校申请单。本页学院管理员按 `sys_dept.dept_id → org_college.dept_id`
 *   （**另一来源**）反查本院，专业负责人按 `resolveMyMajorId()` 解析，
 *   两道合起来才能封住这个缺口。
 *
 * 【fail-closed】受限但归属解析不出 ⇒ 返回空数组，不展示全校 ——
 *   受限角色的语义就是「只看自己范围内」，静默放宽成全校属于越权展示。
 * 【applyMajorId 为 null 的行】归不到任何归属，对受限角色一律不展示
 *   （与后端 `in(majorId, 本院专业)` 同一效果）。
 */
const visibleList = computed(() => {
  if (!isCollegeAdmin.value && !isMajorLeader.value) return applyList.value
  if (!scopeMajorIds.value) return []
  return applyList.value.filter((r) => r.applyMajorId != null && scopeMajorIds.value.has(r.applyMajorId))
})

/** 页头范围说明（空字符串 = 不渲染该行） */
const scopeHintText = computed(() => {
  if (isCollegeAdmin.value) {
    return scopeCollege.value
      ? `学院管理员 · 仅显示本院专业（${scopeCollege.value.collegeName}）发起的申请单`
      : '学院管理员 · 仅显示本院专业发起的申请单'
  }
  if (isMajorLeader.value) {
    const hit = majorOptions.value.find((m) => m.majorId === myMajorId.value)
    return myMajorId.value != null
      ? `专业负责人 · 仅显示本专业（${hit ? hit.majorName : '#' + myMajorId.value}）发起的申请单`
      : '专业负责人 · 仅显示本专业发起的申请单'
  }
  return ''
})

/** 表格空态文案：区分「范围没裁定出来」与「确实没有数据」 */
const emptyText = computed(() => {
  if (isCollegeAdmin.value && scopeFailed.value) return '未能确定当前账号所属学院，暂不展示数据'
  if (isMajorLeader.value && majorFailed.value) return '未能确定当前账号所属专业，暂不展示数据'
  if (isCollegeAdmin.value) return '本院暂无申请单'
  if (isMajorLeader.value) return '本专业暂无申请单'
  return '暂无申请单'
})

/**
 * 归属裁定（必须在学院档案与专业档案都加载后调用）。
 *
 * · 学院管理员：`getInfo` 下发的 `user.deptId`（sys_dept）→ 在 org_college 里按 `deptId`
 *   反查 → 得 `collegeId` → 收窄列表与专业下拉。
 * · 专业负责人：`resolveMyMajorId()`（优先走后端已按 `sys_user_ext.major_id` 收窄的
 *   `listSubmission`，回落角色绑定表）→ 得 `majorId` → 收窄列表与专业下拉。
 * ★ 解析不到时**不回落成全校**，而是置 `scopeFailed` / `majorFailed`，
 *   由 `getList()` 短路不取数。口径与 `views/major/index.vue#applyCollegeScope` 一致。
 * ★ 同一个 `dept_id` 可能挂多条学院档案（测试库里 college 1 / 5 都是 dept 200，
 *   2 / 17 都是 dept 201），取 `collegeId` 最小的一条 —— 生产库一 dept 一学院，不受影响。
 *
 * @returns {Promise<boolean>} 是否可以按当前范围取数
 */
async function applyScope() {
  scopeCollege.value = null
  scopeFailed.value = false
  myMajorId.value = null
  majorFailed.value = false

  if (isCollegeAdmin.value) {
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

  if (isMajorLeader.value) {
    const mid = await resolveMyMajorId()
    myMajorId.value = mid
    majorFailed.value = mid == null
    return mid != null
  }

  // 教务处 / 校领导 / 超管等：口径为全校，不做任何锁定
  return true
}

/** 采样判断后端是否真的按归属收窄（出现范围外专业 ⇒ 没收到），命中一次即置位 */
function markScopeBackendOpen() {
  if (scopeBackendOpen.value || !scopeMajorIds.value) return
  const open = applyList.value.some((r) => r.applyMajorId == null || !scopeMajorIds.value.has(r.applyMajorId))
  if (open) scopeBackendOpen.value = true
}

/** 是否因范围未裁定而不能取数 */
const scopeBlocked = computed(
  () => (isCollegeAdmin.value && scopeFailed.value) || (isMajorLeader.value && majorFailed.value)
)

/** 是否修改态（有 applyId 即为修改） */
const isEdit = computed(() => form.value.applyId != null)

/** 详情弹窗里的环节序列（安全解析） */
const detailLinks = computed(() => parseLinks(detail.value.linksJson))

/** 审批弹窗：驳回时理由必填 */
watch(auditMode, (m) => {
  auditRules.value.reason = m === 'reject'
    ? [{ required: true, message: '驳回理由必填（提报方可见）', trigger: 'blur' }]
    : []
})

/** linksJson 是 JSON 字符串，解析失败/为空都回落空数组（不臆造） */
function parseLinks(json) {
  if (!json) return []
  if (Array.isArray(json)) return json
  try {
    const arr = JSON.parse(json)
    return Array.isArray(arr) ? arr : []
  } catch (e) {
    return []
  }
}

function linkCount(row) {
  const n = parseLinks(row.linksJson).length
  return n > 0 ? n : '—'
}

function gbLabel(item) {
  return item.gbCode ? `${item.gbCode} ${item.gbName || ''}`.trim() : (item.gbName || String(item.gbId))
}

/** 列表/详情里的「拟挂行业」：优先命中下拉缓存的名称，否则回落代码 / ID */
function gbText(row) {
  if (!row) return '—'
  const hit = gbOptions.value.find((g) => g.gbId === row.gbId)
  if (hit) return gbLabel(hit)
  if (row.gbCode) return row.gbCode
  return row.gbId != null ? String(row.gbId) : '—'
}

function majorName(majorId) {
  const hit = majorOptions.value.find((m) => m.majorId === majorId)
  return hit ? hit.majorName : majorId != null ? `#${majorId}` : '—'
}

/** 选行业 → 回填 gbCode（后端审批要按 gbId+gbCode 落地，两者都要给） */
function onGbChange(gbId) {
  const hit = gbOptions.value.find((g) => g.gbId === gbId)
  form.value.gbCode = hit ? hit.gbCode : undefined
}

function addLinkRow() {
  linkRows.value.push({ link_code: '', link_name: '', link_order: linkRows.value.length + 1 })
}

function removeLinkRow(index) {
  linkRows.value.splice(index, 1)
}

/** 查询列表（A 线平铺信封：res.rows / res.total） */
function getList() {
  // 受限角色但没能裁定出归属 ⇒ 不取数：后端此时按「不受限」放行全校，取了就是越权展示
  if (scopeBlocked.value) {
    applyList.value = []
    total.value = 0
    loading.value = false
    return
  }
  loading.value = true
  listChainApply(queryParams.value).then((res) => {
    applyList.value = res.rows || []
    total.value = res.total || 0
    loading.value = false
    markScopeBackendOpen()
  }).catch(() => {
    // 不静默降级：失败就清空并保留空态，别把「接口挂了」渲染成「没有数据」
    applyList.value = []
    total.value = 0
    loading.value = false
  })
}

function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

function resetQuery() {
  queryParams.value.chainName = undefined
  queryParams.value.applyStatus = undefined
  queryParams.value.applyMajorId = undefined
  handleQuery()
}

/** 新增：专业负责人预填并锁定本专业，其余角色自选 */
async function handleAdd() {
  title.value = '新增产业链申请'
  form.value = { chainName: undefined, gbId: undefined, gbCode: undefined, applyMajorId: undefined, remark: undefined }
  linkRows.value = [{ link_code: '', link_name: '', link_order: 1 }]
  majorLocked.value = false
  // 复用 applyScope() 已解析出的本人专业（专业负责人专属；教务处 / 学院管理员恒为 null）
  if (myMajorId.value != null) {
    form.value.applyMajorId = myMajorId.value
    majorLocked.value = true
  }
  open.value = true
  nextTick(() => proxy.$refs['applyRef']?.clearValidate())
}

async function handleUpdate(row) {
  title.value = '修改产业链申请'
  // 详情接口拿不到就退回列表行（列表字段已够表单用），别把「查不到」当成「不能改」
  let d = row
  try {
    const res = await getChainApply(row.applyId)
    d = res.data || row
  } catch (e) {
    /* 沿用列表行 */
  }
  form.value = {
    applyId: d.applyId,
    chainName: d.chainName,
    gbId: d.gbId,
    gbCode: d.gbCode,
    applyMajorId: d.applyMajorId,
    remark: d.remark
  }
  linkRows.value = parseLinks(d.linksJson)
  if (!linkRows.value.length) addLinkRow()
  majorLocked.value = false
  // 改的如果是本人专业的单 → 继续锁定（同上，复用已解析结果）
  if (myMajorId.value != null && myMajorId.value === d.applyMajorId) majorLocked.value = true
  open.value = true
  nextTick(() => proxy.$refs['applyRef']?.clearValidate())
}

function cancel() {
  open.value = false
}

function submitForm() {
  proxy.$refs['applyRef'].validate(async (valid) => {
    if (!valid) return
    // 环节行：**编码与名称须成对** —— 后端 parseLinksJson 对每条硬校验，
    // 只填其一会整单被拒（且这一轮什么都没落库），所以脏行必须是「两个都空」才算空行
    const dirtyRows = linkRows.value.filter(
      (r) => String(r.link_name || '').trim() || String(r.link_code || '').trim()
    )
    if (dirtyRows.some((r) => !String(r.link_name || '').trim())) {
      return proxy.$modal.msgWarning('拟建环节填了编码就必须填名称，请补齐「环节名称」后再提交')
    }
    const links = dirtyRows.map((r, i) => ({
      // 编码留空时按 L-01 / L-02… 自动编号（格式取自 DimChainApplyCreate 的示例）
      link_code: String(r.link_code || '').trim() || 'L-' + String(i + 1).padStart(2, '0'),
      link_name: String(r.link_name || '').trim(),
      link_order: Number(r.link_order) || i + 1
    }))
    const payload = {
      ...form.value,
      linksJson: JSON.stringify(links)
    }
    submitLoading.value = true
    try {
      if (isEdit.value) {
        await updateChainApply(payload)
        proxy.$modal.msgSuccess('修改成功')
      } else {
        // applyUserId 必填：取当前登录用户（后端只校验非空，不复核与专业的关系）
        await addChainApply({ ...payload, applyUserId: userStore.id })
        proxy.$modal.msgSuccess('提报成功，已置为待审')
      }
      open.value = false
      getList()
    } finally {
      submitLoading.value = false
    }
  })
}

function handleDelete(row) {
  proxy.$modal.confirm(`确认删除申请单「${row.chainName}」（#${row.applyId}）？删除后不可恢复`).then(() => {
    return delChainApply(row.applyId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

async function handleDetail(row) {
  const res = await getChainApply(row.applyId)
  detail.value = res.data || row
  detailOpen.value = true
}

function openAudit(row, mode) {
  auditMode.value = mode
  auditForm.value = { applyId: row.applyId, chainName: row.chainName, reason: '' }
  auditOpen.value = true
  nextTick(() => proxy.$refs['auditRef']?.clearValidate())
}

function submitAudit() {
  proxy.$refs['auditRef'].validate((valid) => {
    if (!valid) return
    const reason = String(auditForm.value.reason || '').trim()
    const id = auditForm.value.applyId
    const isApprove = auditMode.value === 'approve'
    if (isApprove) {
      proxy.$modal.confirm(`通过后会自动落地产业链与环节序列（不可逆），确认通过「${auditForm.value.chainName}」？`).then(() => {
        submitLoading.value = true
        return approveChainApply(id, reason || undefined)
      }).then(() => {
        proxy.$modal.msgSuccess('已通过，产业链已落地')
        auditOpen.value = false
        getList()
      }).finally(() => {
        submitLoading.value = false
      })
      return
    }
    submitLoading.value = true
    rejectChainApply(id, reason).then(() => {
      proxy.$modal.msgSuccess('已驳回')
      auditOpen.value = false
      getList()
    }).finally(() => {
      submitLoading.value = false
    })
  })
}

/** 下拉：行业 + 专业。两个都失败也要分别说清楚，别合并成一句「加载失败」 */
async function loadOptions() {
  const tasks = [
    listGbIndustry({ pageNum: 1, pageSize: 500 }).then((res) => { gbOptions.value = res.rows || [] }),
    listMajor({ pageNum: 1, pageSize: 500 }).then((res) => { majorOptions.value = res.rows || [] })
  ]
  const settled = await Promise.allSettled(tasks)
  const names = ['拟挂行业', '发起专业']
  const failed = settled.map((s, i) => (s.status === 'rejected' ? names[i] : null)).filter(Boolean)
  if (failed.length) {
    proxy.$modal.msgWarning(`以下下拉加载失败，列表里的名称会回落成 ID：${failed.join('、')}`)
  }
}

/**
 * 启动编排 —— 顺序有硬依赖，别改成各自并行发起：
 *   ① 学院档案先就位：学院管理员的「本院」靠 `deptId` 反查它算出；
 *   ② 专业档案（每行带 `collegeId`）就位后才能算出「本院专业集合」；
 *   ③ `applyScope()` 据此裁定范围，并决定「列表取不取数」「专业下拉列哪些」；
 *   ④ 最后才是列表取数。
 * （学院档案走 `utils/optionSources` 的全局单例缓存，多页并发时不会重复请求；
 *   专业候选范围 `loadMajorScopeOptions()` 只喂下拉、不参与范围裁定，可与①并行。）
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
  await loadOptions()
  await applyScope()
  getList()
}

boot()
</script>

<style scoped>
.links-editor {
  width: 100%;
}
.links-add {
  margin-top: 8px;
}
.form-tip {
  display: block;
  font-size: 12px;
  color: var(--mju-text-secondary, #6b7280);
  line-height: 1.6;
}
.detail-links-title {
  margin: 16px 0 8px;
  font-size: 14px;
  font-weight: 600;
}
/* 表格空态文案：与其余页面的 #empty 槽保持同一视觉（表头留白、居中的灰字） */
.empty-text {
  display: block;
  padding: 16px 0;
  color: var(--mju-text-secondary, #6b7280);
  font-size: 13px;
}
</style>
