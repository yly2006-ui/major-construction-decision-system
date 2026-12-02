<!--
  专业台账（对应 v2 MVP P01 `Ledger.vue`）

  数据源（接口优先，无接口的地方走空态，不臆造）：
    · 专业列表   GET /sztb/org/major/list          A 线平铺信封 → res.rows
    · 学院下拉   GET /sztb/org/college/list
    · 当前结论   GET /sztb/verdict/list            B 线嵌套信封 → res.data.rows（按 majorId 建索引）
    · 评审进度   GET /sztb/review/progress/{batchId}  perTask 里带 majorId/submitted，按专业聚合
    · 招生计划 / 完成率：**随专业列表一起下发**，不需要额外请求 ——
      `enrollPlanCount` / `enrollCompleteRate` / `enrollDataYear` 三字段由后端
      OrgMajorServiceImpl#fillEnrollSummary 填充（数据源是模块 03 导入的 imp_row_data 长表，
      取 P07 招生图的 enroll.planCount / enroll.completeRate 的最新年份数据点）。
      教务处**尚未导入**该专业招生指标时后端下发 null → 前端回落「—」。
      ★ 注意：这不是「模块 04 未实现」，别再把 null 当成前端缺字段（2026-10-11 实测：
        14 个专业里只有软件工程(1)、数字媒体艺术(16) 有计划数与完成率）。

  ★ 数据范围（学院管理员）：
    后端 `/sztb/org/major/list` **不做行级过滤**（实测 college_admin 调它返回全校专业），
    故本页在前端收敛：`getInfo` 的 `user.deptId`（sys_dept）→ 在 org_college 按 `deptId`
    反查出 `collegeId` → 锁定查询条件与学院下拉。反查不到时**不回落全校**，
    改为空态 + 提示（避免越权展示）。教务处 / 校领导不受此限，口径为全校。

  跳转：查看画像 → /profile/:majorId
        审定 → 学院管理员落 /approve/college/audit（**册子初审**：册子 college_audit → 通过/驳回）；
               教务处 / 校级落 /division/index（划分结果审定，审的是 B 线 eval_verdict）。

  ★ 2026-10-09：`/college/audit` → **`/approve/college/audit`**。
    后端把 menu 2342「册子初审」挂到了新的顶层目录 **2349「审定」(`path='approve'`)** 下，
    完整路径变成 `/approve/college/audit`（`component` 仍是 `college/audit/index`，页面本体没动）。
    写死旧路径会直接落 404 —— 路径以后端 `sys_menu` 为准，别再照着组件目录名猜。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">专业台账</h2>
      </div>
      <p class="mju-head-sub">
        {{ roleText }} · 共 {{ majors.length }} 个专业
        <template v-if="currentBatchName"> · 当前批次 {{ currentBatchName }}</template>
      </p>
    </div>

    <data-fallback-alert
      :show="degraded"
      title="专业台账接口未返回数据"
    />

    <!-- 学院范围未裁定：学院管理员但反查不到本院 → 不展示全校，明确告知原因 -->
    <data-fallback-alert
      :show="scopeFailed"
      title="未能确定当前账号所属学院"
    />

    <!-- 筛选条 -->
    <div class="page-card filter-card">
      <!--
        学院口径：学院管理员锁定本院 —— 下拉禁用且只渲染本院一项，避免误清空后看到全校；
        其余角色（教务处 / 校领导）保持可自由筛选。
      -->
      <el-select
        v-model="query.collegeId"
        :placeholder="isCollegeAdmin ? '本院' : '全部学院'"
        :disabled="isCollegeAdmin"
        :clearable="!isCollegeAdmin"
        class="college-select"
        @change="onCollegeChange"
      >
        <el-option
          v-for="c in selectableColleges"
          :key="c.collegeId"
          :label="c.collegeName"
          :value="c.collegeId"
        />
      </el-select>
      <el-radio-group v-model="query.majorStatus" @change="loadMajors">
        <el-radio-button value="">全部</el-radio-button>
        <el-radio-button value="active">在招</el-radio-button>
        <el-radio-button value="paused">暂停招</el-radio-button>
      </el-radio-group>
      <span class="count-text">共 {{ majors.length }} 个专业</span>
    </div>

    <!-- 专业卡片网格 -->
    <el-row v-loading="loading" :gutter="16">
      <el-col v-for="m in majors" :key="m.majorId" :xs="24" :sm="12" :lg="8">
        <div class="major-card" :class="{ 'is-paused': m.majorStatus !== 'active' }">
          <div class="mc-head">
            <span class="mc-code">{{ m.majorCode || '—' }}</span>
            <span class="mc-name">{{ m.majorName }}</span>
            <el-tag v-if="m.majorStatus !== 'active'" type="info" size="small">
              {{ majorStatusLabel(m.majorStatus) }}
            </el-tag>
            <el-tag
              v-else-if="categoryOf(m.majorId)"
              :type="categoryTag(categoryOf(m.majorId))"
              size="small"
            >
              {{ categoryLabel(categoryOf(m.majorId)) }}
            </el-tag>
            <el-tag v-else type="info" size="small" effect="plain">未审定</el-tag>
          </div>

          <div class="mc-meta">
            <span>{{ collegeName(m.collegeId) || '—' }}</span>
            <span class="sep">·</span>
            <span>{{ m.schoolingYear ? m.schoolingYear + ' 年制' : '—' }}</span>
          </div>

          <div class="mc-metrics">
            <div class="metric">
              <span class="m-label">招生计划</span>
              <span
                class="m-value"
                :class="{ 'is-muted': !hasNum(m.enrollPlanCount) }"
                :title="enrollTip(m)"
              >{{ planText(m) }}</span>
            </div>
            <div class="metric">
              <span class="m-label">完成率</span>
              <span
                class="m-value"
                :class="{ 'is-muted': !hasNum(m.enrollCompleteRate) }"
                :title="enrollTip(m)"
              >{{ rateText(m) }}</span>
            </div>
          </div>

          <div class="mc-progress">
            <el-progress
              :percentage="reviewPercent(m.majorId)"
              :show-text="false"
              :stroke-width="6"
            />
            <span class="p-text">
              评审 {{ reviewOf(m.majorId)?.done ?? '—' }} / {{ reviewOf(m.majorId)?.total ?? '—' }}
            </span>
          </div>

          <div class="mc-actions">
            <el-button size="small" type="primary" link @click="goPortrait(m)">查看画像 →</el-button>
            <el-button size="small" type="primary" link @click="goAudit">审核 →</el-button>
          </div>
        </div>
      </el-col>
    </el-row>

    <empty-state
      v-if="!loading && !majors.length"
      :text="scopeFailed ? '未匹配到所属学院' : '暂无专业'"
      :sub="
        scopeFailed
          ? '为避免越权展示全校专业，本页暂不列出数据；请补齐学院档案的 dept_id'
          : '换一个学院或状态试试'
      "
    />
  </div>
</template>

<script setup name="MajorLedger">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import useUserStore from '@/store/modules/user'
import { resolveMenuRole } from '@/utils/roleMenu'
import { useSztbDict } from '@/utils/sztbDict'
import EmptyState from '@/components/Mju/EmptyState.vue'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { listMajor } from '@/api/sztb/org/major'
import { listCollege } from '@/api/sztb/org/college'
import { listVerdict } from '@/api/sztb/snapshot/verdict'
import { getDashboardCurrentBatch } from '@/api/sztb/output/dashboard'
// ★ 2026-10-07：当前批次的**降级数据源**。`/sztb/dashboard/current-batch` 需要
//   `sztb:dashboard:query`（只授 school_leader / academic），学院管理员调必 403，
//   导致页头批次名与「评审进度」列静默为空。`sztb:batch:list` 学院管理员持有，用它兜底。
//   详见下方 resolveCurrentBatch() 的注释。
import { listBatch } from '@/api/sztb/batch/batch'
import { getBatchReviewProgress } from '@/api/sztb/expert/reviewProgress'

const router = useRouter()
const userStore = useUserStore()

/** 无招生数据时的悬停说明（该专业在 imp_row_data 里没有 enroll.* 指标行） */
const NO_SOURCE_TIP = '教务处尚未导入该专业的招生指标（模块 03 招生图），暂无数据'

const dicts = useSztbDict('eval_verdict_category', 'eval_major_status')
const verdictCategoryDict = dicts.eval_verdict_category
const majorStatusDict = dicts.eval_major_status

const loading = ref(false)
const degraded = ref(false)
const majors = ref([])
const colleges = ref([])
/** majorId → 最新审定记录（EvalVerdictVo） */
const verdictMap = ref({})
/** majorId → { total, done } 评审任务聚合 */
const reviewMap = ref({})
const currentBatchName = ref('')

const query = reactive({ collegeId: null, majorStatus: '' })

/**
 * 是否为学院管理员 —— 决定本页数据范围是否收敛到「本院」。
 *
 * 判定走 `resolveMenuRole`（与顶部菜单/落地页同源）：college01 这类
 * `college_admin + dean` 双角色账号也会稳定解析为 `college`。
 * ★ 不能只看「有没有 deptId」：教务处/校领导账号同样挂在某个部门下，
 *   但他们的口径是全校，只看 deptId 会把教务处也误锁成某个学院。
 */
const isCollegeAdmin = computed(() => resolveMenuRole(userStore.roles) === 'college')

/** 反查出的本院档案（OrgCollegeVo）；未识别到为 null */
const scopeCollege = ref(null)
/** 学院管理员但未能反查出本院 → 不展示全校，改为空态 + 提示 */
const scopeFailed = ref(false)

/** 学院下拉的可选项：学院管理员只有本院一条，其余角色为全部学院 */
const selectableColleges = computed(() =>
  isCollegeAdmin.value ? (scopeCollege.value ? [scopeCollege.value] : []) : colleges.value
)


const roleText = computed(() => {
  const role = resolveMenuRole(userStore.roles)
  if (role === 'college') {
    return scopeCollege.value
      ? ` 仅显示本院专业（${scopeCollege.value.collegeName}）`
      : ' 仅显示本院专业'
  }
  if (role === 'academic') return '教务处角色 · 全校专业'
  return '按学院筛选'
})

function pick(list, value) {
  return (list.value || []).find((d) => String(d.value) === String(value))
}
function categoryLabel(v) {
  return pick(verdictCategoryDict, v)?.label || v || ''
}
function categoryTag(v) {
  return pick(verdictCategoryDict, v)?.elTagType || 'info'
}
function majorStatusLabel(v) {
  return pick(majorStatusDict, v)?.label || v || ''
}

function categoryOf(majorId) {
  return verdictMap.value[majorId]?.finalCategory || ''
}
function reviewOf(majorId) {
  return reviewMap.value[majorId] || null
}
function reviewPercent(majorId) {
  const r = reviewOf(majorId)
  if (!r || !r.total) return 0
  return Math.round((r.done / r.total) * 100)
}
function collegeName(collegeId) {
  return colleges.value.find((c) => c.collegeId === collegeId)?.collegeName || ''
}

/**
 * 数值型指标是否有值。
 * ★ 后端「无数据」下发的是 null（不是 0，也不是空串），必须与真实的 0 区分开 ——
 *   直接写 `!v` 会把完成率 0% 也判成无数据。
 */
function hasNum(v) {
  return v !== null && v !== undefined && v !== ''
}

/** 数字展示：保留最多 2 位小数并去掉尾随 0（98.5714 → 98.57，100.0 → 100） */
function fmtNum(v) {
  const n = Number(v)
  if (!Number.isFinite(n)) return String(v)
  return String(Math.round(n * 100) / 100)
}

/** 招生计划数（人）；后端未导入该专业招生指标时回落「—」 */
function planText(m) {
  return hasNum(m.enrollPlanCount) ? `${fmtNum(m.enrollPlanCount)} 人` : '—'
}

/** 招生计划完成率（%）；后端未导入时回落「—」 */
function rateText(m) {
  return hasNum(m.enrollCompleteRate) ? `${fmtNum(m.enrollCompleteRate)}%` : '—'
}

/** 悬停说明：有数据时给出取数年份，无数据时说明原因 */
function enrollTip(m) {
  return m.enrollDataYear ? `${m.enrollDataYear} 年招生数据（模块 03 导入）` : NO_SOURCE_TIP
}

async function loadColleges() {
  try {
    const res = await listCollege({ pageNum: 1, pageSize: 200 })
    colleges.value = res.rows || []
  } catch (e) {
    colleges.value = []
  }
}

/**
 * 学院范围裁定（必须在学院档案加载后调用）。
 *
 * 链路：`getInfo` 下发的 `user.deptId`（sys_dept） → 在 org_college 里按 `deptId` 反查
 * → 得 `collegeId` → 锁定 `query.collegeId` 与学院下拉。
 * ★ 反查不到时**不回落成全校**，而是置 `scopeFailed` 并由调用方跳过取数 ——
 *   学院管理员的语义就是「只看本院」，静默放宽成全校属于越权展示。
 *
 * @returns {boolean} 是否可以按当前范围取数（false = 学院管理员但未裁定出本院）
 */
function applyCollegeScope() {
  if (!isCollegeAdmin.value) {
    // 教务处 / 校领导等：口径为全校，不做任何锁定
    scopeCollege.value = null
    scopeFailed.value = false
    return true
  }
  const deptId = userStore.deptId
  const hit =
    deptId == null ? null : colleges.value.find((c) => String(c.deptId) === String(deptId)) || null
  scopeCollege.value = hit
  scopeFailed.value = !hit
  query.collegeId = hit ? hit.collegeId : null
  return !!hit
}

/** 学院下拉变更（学院管理员下拉为禁用态，不会触发；非学院管理员照常重取） */
function onCollegeChange() {
  if (isCollegeAdmin.value) return
  loadMajors()
}

/** 专业列表（A 线平铺信封） */
async function loadMajors() {
  loading.value = true
  try {
    const res = await listMajor({
      collegeId: query.collegeId || undefined,
      majorStatus: query.majorStatus || undefined,
      pageNum: 1,
      pageSize: 200
    })
    majors.value = res.rows || []
    degraded.value = false
  } catch (e) {
    majors.value = []
    degraded.value = true
  } finally {
    loading.value = false
  }
}

/** 审定结论（B 线嵌套信封）→ 按 majorId 建索引 */
async function loadVerdicts() {
  try {
    const res = await listVerdict({ pageNum: 1, pageSize: 500 })
    const map = {}
    ;(res.data?.rows || []).forEach((v) => {
      if (v.majorId != null) map[v.majorId] = v
    })
    verdictMap.value = map
  } catch (e) {
    verdictMap.value = {}
  }
}

/**
 * 取「当前批次」—— 两条数据源，按可用性降级。
 *
 * ① 首选 `GET /sztb/dashboard/current-batch`（api/sztb/output/dashboard.js）：
 *    官方口径，直接给「当前批次」。**若后端给学院管理员开了权限，这里就是唯一来源**。
 *    ⚠ 但它需要 `sztb:dashboard:query`，实测**只授 school_leader / academic**；
 *      学院管理员（college_admin, 102）调它必 403 —— 而且是 **HTTP 200 + body
 *      `{code:403}` 的隐性失败**，会被 catch 静默吞掉 ⇒ 本页页头的批次名、
 *      以及列表里的「评审进度」列会一直空着（团队反馈的就是这个现象）。
 *
 * ② 降级 `GET /sztb/batch/batch/list`（api/sztb/batch/batch.js#listBatch）：
 *    `sztb:batch:list`（sys_menu 2265）实测授给 school_leader / **college_admin** / academic，
 *    这条对学院管理员一定通得过。后端按「学年 + 批次」倒序返回，
 *    取**第一个未归档的批次**当「当前批次」（归档批次的评审进度已定格，做参考没意义）。
 *
 * ★ 顺序很重要：先试 ①，后端按计划开了权限后自动回到官方口径，前端不需要再改。
 * ★ 任一环节失败都**不抛错**，最差只是页头少一行批次名，本页其余数据不受影响。
 * @returns {Promise<{batchId:number, batchName:string}|null>}
 */
async function resolveCurrentBatch() {
  try {
    const cur = await getDashboardCurrentBatch()
    const data = cur?.data
    if (data?.batchId) return { batchId: data.batchId, batchName: data.batchName || '' }
  } catch (e) {
    /* 无权限 / 服务不可用 → 落到下面的批次列表兜底 */
  }
  try {
    const res = await listBatch({ pageNum: 1, pageSize: 20 })
    const rows = res?.rows || []
    const hit = rows.find((b) => b.stage !== 'archived') || rows[0]
    if (hit) return { batchId: hit.batchId, batchName: hit.batchName || '' }
  } catch (e) {
    /* 兜底也失败 → 返回 null，调用方直接跳过本段 */
  }
  return null
}

/** 评审进度：当前批次的 perTask 按 majorId 聚合（perTask 上限 500） */
async function loadReviewProgress() {
  try {
    const batch = await resolveCurrentBatch()
    if (!batch?.batchId) return
    currentBatchName.value = batch.batchName || ''
    const res = await getBatchReviewProgress(batch.batchId)
    const tasks = res.data?.perTask || []
    const map = {}
    tasks.forEach((t) => {
      if (t.majorId == null) return
      const item = map[t.majorId] || (map[t.majorId] = { total: 0, done: 0 })
      item.total += 1
      if (t.submitted) item.done += 1
    })
    reviewMap.value = map
  } catch (e) {
    reviewMap.value = {}
  }
}

function goPortrait(major) {
  router.push(`/profile/${major.majorId}`)
}

/**
 * 「审定 →」的目标按角色分流。
 *
 * ★ 学院管理员要办的是**册子的学院初审**：college_audit → locked（通过）/ rejected（驳回），
 *   动作走 /sztb/fill/submission/collegePass|collegeReject
 *   → 落到 `/approve/college/audit`（component 是 `college/audit/index`）。
 *   ⚠ 路径以前端 `sys_menu` 为准：2342「册子初审」挂在顶层目录 2349「审定」(`path='approve'`)
 *     之下 ⇒ 完整路径 `/approve/college/audit`。**别再写 `/college/audit`**（旧静态路径已删，
 *     拼错直接 404）。
 * ★ `/division/index`（划分结果审定）审的是 B 线 `eval_verdict` 的划分结果、走 verdict 双闸门
 *   （college / office 两层），属**教务处**页面，不应让学院管理员落进去。
 * ★ 判定与页内数据范围同源（都用 `resolveMenuRole`，见上面的 isCollegeAdmin）。
 */
function goAudit() {
  router.push(isCollegeAdmin.value ? '/approve/college/audit' : '/division/index')
}

/**
 * 初始化顺序有依赖：**先取学院档案**，才能把学院管理员的 deptId 反查成 collegeId，
 * 再据此取专业列表（专业列表的 collegeId 过滤条件由它决定）。
 * 结论/进度两组数据按 majorId 与专业卡片对上，可并行发起。
 */
async function init() {
  await loadColleges()
  const scoped = applyCollegeScope()
  loadVerdicts()
  loadReviewProgress()
  if (scoped) {
    loadMajors()
  } else {
    // 学院管理员但未能裁定本院：不请求全校专业，直接落空态
    majors.value = []
    loading.value = false
  }
}

init()
</script>

<style lang="scss" scoped>
.filter-card {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 14px 18px;
}

.college-select {
  width: 220px;
}

.count-text {
  margin-left: auto;
  font-size: 13px;
  color: var(--mju-text-muted);
}

.metric-note {
  margin-bottom: 14px;
}

.major-card {
  background: linear-gradient(180deg, var(--mju-card-bg-start), var(--mju-card-bg-end));
  border: 1px solid var(--mju-card-edge);
  border-radius: var(--mju-radius-card);
  box-shadow: var(--mju-card-shadow);
  padding: 16px;
  margin-bottom: 16px;
  transition: box-shadow 0.2s, transform 0.2s;

  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--mju-card-shadow-hover);
  }

  &.is-paused {
    opacity: 0.72;
  }
}

.mc-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.mc-code {
  font-size: 11px;
  color: var(--mju-text-muted);
  background: var(--mju-bg-soft);
  border: 1px solid var(--mju-card-border);
  padding: 1px 6px;
  border-radius: 3px;
  flex-shrink: 0;
}

.mc-name {
  font-size: 15px;
  font-weight: 600;
  color: var(--mju-text-primary);
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mc-meta {
  font-size: 12px;
  color: var(--mju-text-muted);
  margin-bottom: 10px;

  .sep {
    margin: 0 6px;
  }
}

.mc-metrics {
  display: flex;
  gap: 24px;
  margin-bottom: 10px;
}

.metric {
  display: flex;
  align-items: baseline;
  gap: 6px;
  font-size: 12px;
}

.m-label {
  color: var(--mju-text-muted);
}

.m-value {
  font-weight: 600;
  color: var(--mju-text-primary);
  font-variant-numeric: tabular-nums;

  &.is-muted {
    color: var(--mju-text-muted);
    cursor: help;
  }
}

.mc-progress {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;

  .el-progress {
    flex: 1;
  }
}

.p-text {
  font-size: 11px;
  color: var(--mju-text-muted);
  min-width: 86px;
  text-align: right;
  font-variant-numeric: tabular-nums;
}

.mc-actions {
  padding-top: 8px;
  border-top: 1px dashed var(--mju-card-border);
  text-align: right;
}
</style>
