
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">学院初审</h2>
      </div>
      <!-- 数据范围说明：学院管理员只看本院、专业负责人只看本专业。范围由脚本 applyScope 裁定，
           此处只负责把「你现在看的是哪一片数据」说清楚，避免误以为能看到全校。 -->
      <p v-if="scopeHintText" class="mju-head-sub">{{ scopeHintText }}</p>
    </div>

    <!-- 范围未裁定：受限角色但反查 / 解析不出归属 → 不展示全校，明确告知原因并短路取数 -->
    <data-fallback-alert
      :show="scopeFailed"
      title="未能确定当前账号所属学院"
    />
    <data-fallback-alert
      :show="majorFailed"
      title="未能确定当前账号所属专业"
    />

    <data-fallback-alert
      :show="degraded"
      title="册子台账接口未返回数据"
      description="请确认本院已有专业提交册子。"
    />

    <div class="page-card filter-card">
      <el-select v-model="filterBatch" placeholder="全部批次" clearable class="f-batch">
        <el-option
          v-for="b in batchOptions"
          :key="b.batchId"
          :label="b.batchName"
          :value="b.batchId"
        />
      </el-select>
      <el-select v-model="filterMajor" placeholder="全部专业" clearable class="f-major">
        <el-option
          v-for="m in majorOptions"
          :key="m.majorId"
          :label="m.majorName"
          :value="m.majorId"
        />
      </el-select>
      <el-input
        v-model="keyword"
        placeholder="搜索册子编码 / 专业 / 负责人"
        clearable
        class="f-kw"
      />
      <span class="count-text">共 {{ filtered.length }} / {{ visibleList.length }} 份</span>
    </div>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Checked /></el-icon></span>
        <span class="card-title">册子台账与初审处置</span>
      </div>

      <el-tabs v-model="tab">
        <el-tab-pane :label="`待初审 (${counts.pending})`" name="pending" />
        <el-tab-pane :label="`已通过 (${counts.passed})`" name="passed" />
        <el-tab-pane :label="`已驳回 (${counts.rejected})`" name="rejected" />
        <el-tab-pane :label="`全部 (${submissions.length})`" name="all" />
      </el-tabs>

      <el-table
        v-loading="loading"
        :data="filtered"
        stripe
        size="small"
        highlight-current-row
        :empty-text="emptyText"
      >
        <el-table-column label="序号" type="index" align="center" width="70" />
        <el-table-column label="册子编码" width="152" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.submissionCode || row.submissionId || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="专业" min-width="170" show-overflow-tooltip>
          <template #default="{ row }">
            <strong>{{ row.majorName || row.majorId || '—' }}</strong>
            <div class="cell-sub">{{ row.collegeName || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="批次" width="196" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.batchName || row.batchId || '—' }}
            <div class="cell-sub">{{ row.yearName || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="专业负责人" width="104">
          <template #default="{ row }">
            {{ row.ownerName || row.ownerUserId || '—' }}
          </template>
        </el-table-column>
        <el-table-column label="版本" width="68" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">v{{ row.contentVersion ?? 1 }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="提交时间" width="138">
          <template #default="{ row }">{{ formatDateTime(row.submitTime) }}</template>
        </el-table-column>
        <el-table-column label="驳回次数" width="82" align="center">
          <template #default="{ row }">
            <span :class="{ 'is-warn': Number(row.rejectCount) > 0 }">
              {{ row.rejectCount ?? 0 }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="106">
          <template #default="{ row }">
            <el-tag :type="dictTagType(row.status)" size="small">
              {{ row.statusLabel || dictLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="176" fixed="right">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="goPortrait(row)">
              查看画像
            </el-button>
            <template v-if="canAudit(row)">
              <el-button
                v-hasPermi="['sztb:submission:audit']"
                size="small"
                type="success"
                link
                @click="doPass(row)"
              >
                通过
              </el-button>
              <el-button
                v-hasPermi="['sztb:submission:audit']"
                size="small"
                type="danger"
                link
                @click="openReject(row)"
              >
                驳回
              </el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>

    </div>

    <!-- 学院初审驳回 -->
    <el-dialog v-model="rejectVisible" title="学院初审驳回" width="560px" append-to-body>
      <el-descriptions :column="1" border size="small" class="reject-target">
        <el-descriptions-item label="册子">
          {{ rejectForm.submissionCode || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="专业">
          {{ rejectForm.majorName || '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="批次">
          {{ rejectForm.batchName || '—' }}
        </el-descriptions-item>
      </el-descriptions>

      <el-form :model="rejectForm" label-width="86px" class="reject-form">
        <el-form-item label="驳回理由" required>
          <el-input
            v-model="rejectForm.reason"
            type="textarea"
            :rows="4"
            maxlength="1000"
            show-word-limit
            placeholder="必填：写清要补什么，专业负责人按此修改后重新提交"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="rejectVisible = false">取 消</el-button>
        <el-button type="danger" :loading="submitting" @click="submitReject">确认驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="CollegeInitialAudit">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Checked } from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import { resolveMenuRole } from '@/utils/roleMenu'
import { resolveMyMajorId } from '@/utils/myMajor'
import { useSztbDict } from '@/utils/sztbDict'
import { loadCollegeOptions } from '@/utils/optionSources'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import {
  listSubmission,
  collegePassSubmission,
  collegeRejectSubmission
} from '@/api/sztb/fill/submission'

const { proxy } = getCurrentInstance()
const router = useRouter()
const userStore = useUserStore()

const statusDict = useSztbDict('eval_submission_status').eval_submission_status

/** 可处置的唯一状态（后端只接受 college_audit，其余状态通过/驳回必被拒） */
const STATUS_AUDITABLE = 'college_audit'
/** 「已通过」口径：locked 是本院初审刚通过；snapshot 是 B 线已冻结（同一份册子的后续形态） */
const STATUS_PASSED = ['locked', 'snapshot']

const loading = ref(false)
const degraded = ref(false)
const submitting = ref(false)
const submissions = ref([])

const tab = ref('pending')
const filterBatch = ref(null)
const filterMajor = ref(null)
const keyword = ref('')

/* ==================== 数据范围（学院 / 专业两级隔离） ==================== */

/**
 * 本页的业务角色 —— 决定数据范围收窄到哪一级。
 *
 * 与 `views/major/index.vue` / `views/snapshot/gate/index.vue` / `views/imp/*` /
 * `views/org/chainApply/index.vue` 同源（都走 `resolveMenuRole`，与顶部菜单 / 落地页一致）。
 * ★ 不能只看「有没有 deptId」：教务处 / 校领导账号同样挂在某个部门下，
 *   但他们的口径是全校，只看 deptId 会把教务处也误锁成某个学院。
 */
const menuRole = computed(() => resolveMenuRole(userStore.roles))
/** 学院管理员：按「本院」收窄 */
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

/** 是否因范围未裁定而不能取数 */
const scopeBlocked = computed(
  () => (isCollegeAdmin.value && scopeFailed.value) || (isMajorLeader.value && majorFailed.value)
)

/**
 * 表格数据 —— 受限角色的第二道收窄。
 *
 * 【为什么后端收了还要再收一道】
 *   后端 `SubmissionServiceImpl#pageQuery` 经 `FillPermissionSupport#applyScope` 按
 *   `sys_user_ext` 的 `college_id` / `major_id` 收窄，**两项均为空时按「不受限」放行全校**
 *   （与教务处同一分支）—— 2026-10-11 实测：`college05`（只绑 dept、没绑 college_id）
 *   本接口返回全校 27 份册子（含 5 个学院）。本页学院管理员按
 *   `sys_dept.dept_id → org_college.dept_id`（**另一来源**）反查本院、
 *   专业负责人按 `resolveMyMajorId()` 解析，两道合起来才能封住这个缺口。
 *
 * 【与后端同一效果】后端学院分支是 `eq(collegeId, X)`、专业分支是 `eq(majorId, Y)`，
 *   本页行数据自带 `collegeId` / `majorId`，故直接按同名字段过滤 —— 比按「本院专业集合」
 *   再折一道更直接（`SubmissionVo` 带这两个字段，不需要借专业档案换算）。
 *
 * 【fail-closed】受限但归属解析不出 ⇒ 返回空数组，不展示全校 ——
 *   受限角色的语义就是「只看自己范围内」，静默放宽成全校属于越权展示。
 * 【字段为 null 的行】归不到任何归属，对受限角色一律不展示（与后端 eq 同一效果）。
 */
const visibleList = computed(() => {
  if (!isCollegeAdmin.value && !isMajorLeader.value) return submissions.value
  if (isCollegeAdmin.value) {
    if (!scopeCollege.value) return []
    return submissions.value.filter(
      (s) => s.collegeId != null && String(s.collegeId) === String(scopeCollege.value.collegeId)
    )
  }
  if (myMajorId.value == null) return []
  return submissions.value.filter(
    (s) => s.majorId != null && String(s.majorId) === String(myMajorId.value)
  )
})

/** 页头范围说明（空字符串 = 不渲染该行） */
const scopeHintText = computed(() => {
  if (isCollegeAdmin.value) {
    return scopeCollege.value
      ? `学院管理员 · 仅显示本院册子的学院初审（${scopeCollege.value.collegeName}）`
      : '学院管理员 · 仅显示本院册子的学院初审'
  }
  if (isMajorLeader.value) {
    const hit = majorOptions.value.find((m) => String(m.majorId) === String(myMajorId.value))
    return myMajorId.value != null
      ? `专业负责人 · 仅显示本专业册子的学院初审（${hit ? hit.majorName : '#' + myMajorId.value}）`
      : '专业负责人 · 仅显示本专业册子的学院初审'
  }
  return '教务处 / 校级视角 · 全校册子的学院初审'
})

/** 分组计数（口径取自 eval_submission_status 值域，不额外发明状态；只统计可见范围） */
const counts = computed(() => {
  let pending = 0
  let passed = 0
  let rejected = 0
  visibleList.value.forEach((s) => {
    if (s.status === STATUS_AUDITABLE) pending += 1
    else if (STATUS_PASSED.includes(s.status)) passed += 1
    else if (s.status === 'rejected') rejected += 1
  })
  return { pending, passed, rejected }
})

/**
 * 筛选项来自「可见数据」本身：不额外发请求，也不会引入拿不到的批次列表权限。
 * 取可见集合（而非全量）是为了别把院外的批次 / 专业列进下拉 —— 那种选项选了必然查空。
 */
const batchOptions = computed(() => {
  const map = new Map()
  visibleList.value.forEach((s) => {
    if (s.batchId == null || map.has(s.batchId)) return
    map.set(s.batchId, { batchId: s.batchId, batchName: s.batchName || `批次 ${s.batchId}` })
  })
  return [...map.values()]
})

const majorOptions = computed(() => {
  const map = new Map()
  visibleList.value.forEach((s) => {
    if (s.majorId == null || map.has(s.majorId)) return
    map.set(s.majorId, { majorId: s.majorId, majorName: s.majorName || `专业 ${s.majorId}` })
  })
  return [...map.values()]
})

const filtered = computed(() => {
  let rows = visibleList.value
  if (tab.value === 'pending') rows = rows.filter((s) => s.status === STATUS_AUDITABLE)
  else if (tab.value === 'passed') rows = rows.filter((s) => STATUS_PASSED.includes(s.status))
  else if (tab.value === 'rejected') rows = rows.filter((s) => s.status === 'rejected')

  if (filterBatch.value != null) rows = rows.filter((s) => s.batchId === filterBatch.value)
  if (filterMajor.value != null) rows = rows.filter((s) => s.majorId === filterMajor.value)

  const q = keyword.value.trim().toLowerCase()
  if (q) {
    rows = rows.filter((s) =>
      [s.submissionCode, s.majorName, s.collegeName, s.ownerName, s.batchName].some((v) =>
        String(v ?? '').toLowerCase().includes(q)
      )
    )
  }
  return rows
})

/**
 * 表格空态文案：区分「范围没裁定出来」与「确实没有数据」。
 * ★ 口径是「可见集合为空」而不是「全量为空」—— 受限角色看不到数据时，
 *   说「本院暂无册子」比说「暂无册子」更准（后者会被理解成全校都没有）。
 */
const emptyText = computed(() => {
  if (loading.value) return '加载中…'
  if (scopeFailed.value) return '未能确定当前账号所属学院，暂不展示数据'
  if (majorFailed.value) return '未能确定当前账号所属专业，暂不展示数据'
  if (!visibleList.value.length) {
    if (isCollegeAdmin.value) return '本院暂无册子'
    if (isMajorLeader.value) return '本专业暂无册子'
    return '暂无册子'
  }
  if (tab.value === 'pending') return '当前没有待初审的册子'
  if (tab.value === 'passed') return '当前没有已通过的册子'
  if (tab.value === 'rejected') return '当前没有已驳回的册子'
  return '没有匹配的册子'
})

function pick(value) {
  return (statusDict.value || []).find((d) => String(d.value) === String(value))
}
function dictLabel(value) {
  if (value === null || value === undefined || value === '') return '—'
  return pick(value)?.label || String(value)
}
function dictTagType(value) {
  if (value === null || value === undefined || value === '') return 'info'
  return pick(value)?.elTagType || 'info'
}
function formatDateTime(v) {
  if (!v) return '—'
  return String(v).replace('T', ' ').slice(0, 16)
}

/** 只有学院审核中的册子可处置 */
function canAudit(row) {
  return row?.status === STATUS_AUDITABLE
}

/**
 * 查看画像（进专业画像 → 再进四图子页）
 *
 * ★ 2026-10-09：带上本行的册子ID（`query.submissionId`）—— 学院初审看的就是这一份，
 *   不带上下文时画像/子页只能按 majorId 自己猜，可能落到别批次（实测会出现驳回批次）。
 */
function goPortrait(row) {
  if (row?.majorId == null) return
  const query = row.submissionId != null ? { submissionId: row.submissionId } : {}
  router.push({ path: `/profile/${row.majorId}`, query })
}

/** 学院初审通过：college_audit → locked（通过即锁定，内容随即只读） */
async function doPass(row) {
  if (!canAudit(row)) return
  try {
    await proxy.$modal.confirm(
      `通过后册子「${row.submissionCode || row.submissionId}」将锁定，` +
        '内容随即只读，确定通过？'
    )
  } catch (e) {
    return
  }
  submitting.value = true
  try {
    await collegePassSubmission(row.submissionId)
    proxy.$modal.msgSuccess('已通过学院初审，册子已锁定')
    await load()
  } catch (e) {
    // 失败原因由全局拦截器弹出（后端 msg 为中文，如「初审失败，…」），此处只需保持列表不变
  } finally {
    submitting.value = false
  }
}

const rejectVisible = ref(false)
const rejectForm = ref({
  submissionId: undefined,
  submissionCode: '',
  majorName: '',
  batchName: '',
  reason: ''
})

/** 学院初审驳回：college_audit → rejected（理由必填，BR-FILL-05） */
function openReject(row) {
  if (!canAudit(row)) return
  rejectForm.value = {
    submissionId: row.submissionId,
    submissionCode: row.submissionCode || '',
    majorName: row.majorName || '',
    batchName: row.batchName || '',
    reason: ''
  }
  rejectVisible.value = true
}

/**
 * 学院初审驳回：college_audit → rejected（理由必填，BR-FILL-05）
 *
 * ★ 不再提交 fieldPath（2026-10-29 起前端去掉该入口）：后端入参本就可选，
 *   且该字段全程只做文字展示、没有真正的跳转能力，留着只会让人误以为能定位。
 *   存量的 eval_submission_log.field_path 仍照常解析展示，不回改历史数据。
 */
async function submitReject() {
  const f = rejectForm.value
  if (!String(f.reason || '').trim()) {
    proxy.$modal.msgWarning('驳回理由必填')
    return
  }
  submitting.value = true
  try {
    await collegeRejectSubmission({
      submissionId: f.submissionId,
      reason: String(f.reason).trim()
    })
    proxy.$modal.msgSuccess('已驳回，册子退回填报方修改后可重新提交')
    rejectVisible.value = false
    await load()
  } catch (e) {
    // 同上：失败提示由全局拦截器负责
  } finally {
    submitting.value = false
  }
}

/**
 * 册子台账（A 线平铺信封：取 res.rows / res.total）。
 * ★ pageNum 与 pageSize 都是必填 —— 漏 pageNum 会直接 500「页码不能为空」。
 * ★ 受限角色但范围没裁定出来 ⇒ 不取数：后端此时按「不受限」放行全校，取了就是越权展示。
 */
async function load() {
  if (scopeBlocked.value) {
    submissions.value = []
    loading.value = false
    return
  }
  loading.value = true
  try {
    const res = await listSubmission({ pageNum: 1, pageSize: 200 })
    submissions.value = res.rows || []
    degraded.value = false
  } catch (e) {
    // 不静默降级：失败就清空并保留空态，别把「接口挂了」渲染成「没有数据」
    submissions.value = []
    degraded.value = true
  } finally {
    loading.value = false
  }
}

/**
 * 归属裁定（必须在学院档案加载后调用）。
 *
 * · 学院管理员：`getInfo` 下发的 `user.deptId`（sys_dept）→ 在 org_college 里按 `deptId`
 *   反查 → 得 `collegeId` → 收窄列表。
 * · 专业负责人：`resolveMyMajorId()`（优先走后端已按 `sys_user_ext.major_id` 收窄过的
 *   路径，回落角色绑定表）→ 得 `majorId` → 收窄列表。
 * ★ 解析不到时**不回落成全校**，而是置 `scopeFailed` / `majorFailed`，
 *   由 `load()` 短路不取数。口径与 `views/major/index.vue#applyCollegeScope`、
 *   `views/org/chainApply/index.vue#applyScope` 一致。
 * ★ 同一个 `dept_id` 可能挂多条学院档案（测试库里 college 1 / 5 都是 dept 200、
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

/**
 * 启动编排 —— 顺序有硬依赖，别改成各自并行发起：
 *   ① 学院档案先就位：学院管理员的「本院」靠 `deptId` 反查它算出；
 *   ② `applyScope()` 据此裁定范围，并决定「列表取不取数」；
 *   ③ 最后才是列表取数。
 * （学院档案走 `utils/optionSources` 的全局单例缓存，多页并发时不会重复请求。）
 */
async function boot() {
  const loadedColleges = await loadCollegeOptions()
  colleges.value = loadedColleges.map((c) => ({
    collegeId: c.value,
    collegeName: c.label,
    deptId: c.raw?.deptId ?? null
  }))
  await applyScope()
  load()
}

boot()
</script>

<style lang="scss" scoped>
.filter-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 18px;
}

.f-batch {
  width: 200px;
}

.f-major {
  width: 180px;
}

.f-kw {
  width: 220px;
}

.count-text {
  margin-left: auto;
  font-size: 13px;
  color: var(--mju-text-muted);
}

.page-card {
  :deep(.el-tabs) {
    margin: 0 0 8px;
  }

  :deep(.el-tabs__header) {
    margin-bottom: 6px;
  }
}

.cell-sub {
  font-size: 11px;
  color: var(--mju-text-muted);
  margin-top: 2px;
}

.is-warn {
  color: #f53f3f;
  font-weight: 600;
}

.foot-note {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.7;
}

.reject-target {
  margin-bottom: 16px;
}

.reject-form {
  margin-top: 4px;
}
</style>
