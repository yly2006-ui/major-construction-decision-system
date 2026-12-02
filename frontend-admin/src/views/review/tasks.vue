<!--
  我的评审任务（对应 v2 MVP `ReviewTasks.vue`，评审专家视角）

  【专家端主线】我的评审任务 →「进入」→ COI 自报（C01）→「进入评分」→ 评分（S01）
    · 操作列的「进入」**一律先落 COI 自报页** `/review/tasks/{assignId}/coi`：
      这是后端强约束的顺序 —— `EvalScoreServiceImpl#checkCoiSubmitted` 规定
      「COI 问卷未提交，或任务处于冲突锁定态（coi_locked）」，一律不准评分。
      所以能不能进评分由 C01 页判断，本页不预先放行。
    · 主动申报回避（declare_avoid=1）时，`EvalCoiSurveyServiceImpl#submitSurvey`
      会把分配单状态一并置为 `coi_locked`（只改 COI 状态不锁任务是漏洞，后端已修），
      于是该任务再也进不了评分 —— C01 页据此禁用「进入评分」。

  【数据源】
    · 我的任务  GET /sztb/expert/assign/list   → **B 线信封**，取 res.data.rows / res.data.total
        ★ 服务端**已做专家端数据隔离**：`EvalReviewAssignServiceImpl#selectAssignList` 会
          用 `selectExpertIdByUserId(SecurityUtils.getUserId())` 收窄到本人名下的分配单
          （未绑定专家账号的管理端不受限）。故前端**不必**解析 expertId，
          更不要再调 `/sztb/expert/account/list` —— review_expert 角色没有
          `sztb:expertAccount:list`，在 dev（permission-enabled=false）下能过，上线必 403。
    · scoreOverall（1-5，未评为 null）与 conflictReason 由后端批量回填，前端不推算。

  ★ SLA(h) 后端无对应字段：按 deadlineAt 与当前时刻之差实时计算，只读展示。
  ★ 权限：sztb:assign:list（review_expert 已具备）。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">我的评审任务</h2>
        <!--
          批量申报入口：解决「一个专业填一次 COI」的重复劳动（2026-11 测试问题清单第 6 条）。
          单个任务的 COI 仍在 C01 页填，本按钮只汇总「还没交」的任务一屏提交。
        -->
        <el-button class="head-action" type="primary" plain size="small" @click="goBatchCoi">
          COI 批量申报
        </el-button>
      </div>
      <p class="mju-head-sub">
        专家视角 · 本人被指派的评审任务
        <template v-if="expertName"> · {{ expertName }}</template>
      </p>
    </div>

    <data-fallback-alert
      :show="degraded"
      title="评审任务接口未返回数据"
    />

    <div class="page-card">
      <el-tabs v-model="tab">
        <el-tab-pane :label="`全部 (${tasks.length})`" name="all" />
        <el-tab-pane :label="`待评 (${counts.pending})`" name="pending" />
        <el-tab-pane :label="`已评 (${counts.scored})`" name="scored" />
        <el-tab-pane :label="`已锁定 (${counts.blocked})`" name="blocked" />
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
        <el-table-column label="任务 ID" width="126" show-overflow-tooltip>
          <template #default="{ row }">{{ row.assignCode || row.assignId || '—' }}</template>
        </el-table-column>
        <el-table-column label="专业" min-width="186" show-overflow-tooltip>
          <template #default="{ row }">
            <strong>{{ row.majorName || row.majorId || '—' }}</strong>
            <div class="cell-sub">{{ row.collegeName || '—' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="批次" width="176" show-overflow-tooltip>
          <template #default="{ row }">{{ row.batchName || row.batchId || '—' }}</template>
        </el-table-column>
        <el-table-column label="任务状态" width="112">
          <template #default="{ row }">
            <el-tag :type="dictTagType('eval_assign_status', row.assignStatus)" size="small">
              {{ dictLabel('eval_assign_status', row.assignStatus) }}
            </el-tag>
            <div class="cell-sub">
              第 {{ row.roundNo ?? 1 }} 轮<template v-if="row.isFinalFlag === '1'"> · 终评</template>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="COI 状态" width="112">
          <template #default="{ row }">
            <el-tooltip v-if="row.conflictReason" :content="row.conflictReason" placement="top">
              <el-tag :type="dictTagType('eval_coi_status', row.coiStatus)" size="small">
                {{ dictLabel('eval_coi_status', row.coiStatus) }}
              </el-tag>
            </el-tooltip>
            <el-tag v-else :type="dictTagType('eval_coi_status', row.coiStatus)" size="small">
              {{ dictLabel('eval_coi_status', row.coiStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="评分" width="76" align="center">
          <template #default="{ row }">
            <span v-if="row.scoreOverall !== null && row.scoreOverall !== undefined" class="score-val">
              {{ row.scoreOverall }}
            </span>
            <span v-else class="muted">—</span>
          </template>
        </el-table-column>
        <el-table-column label="SLA(h)" width="94" align="center">
          <template #default="{ row }">
            <span :class="slaClass(row.deadlineAt)">{{ slaHours(row.deadlineAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="截止时间" width="152">
          <template #default="{ row }">
            <span :class="slaClass(row.deadlineAt)">{{ formatDateTime(row.deadlineAt) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="92" fixed="right" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" @click.stop="goEnter(row)">进入</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup name="MyReviewTasks">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useSztbDict } from '@/utils/sztbDict'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { listReviewAssign } from '@/api/sztb/expert/reviewAssign'

const router = useRouter()
const dicts = useSztbDict('eval_assign_status', 'eval_coi_status')

const loading = ref(false)
const degraded = ref(false)
const tasks = ref([])
const tab = ref('all')
const expertName = ref('')

/** 任务状态归类（口径取自 eval_assign_status 值域，不额外发明状态） */
const counts = computed(() => {
  let pending = 0
  let scored = 0
  let blocked = 0
  tasks.value.forEach((t) => {
    if (isScored(t)) scored += 1
    else if (isBlocked(t)) blocked += 1
    else pending += 1
  })
  return { pending, scored, blocked }
})

const filtered = computed(() => {
  if (tab.value === 'pending') return tasks.value.filter((t) => !isScored(t) && !isBlocked(t))
  if (tab.value === 'scored') return tasks.value.filter(isScored)
  if (tab.value === 'blocked') return tasks.value.filter(isBlocked)
  return tasks.value
})

const emptyText = computed(() => {
  if (loading.value) return '加载中…'
  if (tab.value === 'pending') return '当前没有待评任务'
  if (tab.value === 'scored') return '当前没有已评任务'
  if (tab.value === 'blocked') return '当前没有冲突锁定的任务'
  return '暂无评审任务'
})

function isScored(t) {
  return t.assignStatus === 'submitted'
}
function isBlocked(t) {
  return t.assignStatus === 'coi_locked' || t.coiStatus === 'hit'
}

function pick(list, value) {
  return (list.value || []).find((d) => String(d.value) === String(value))
}
function dictLabel(type, value) {
  if (value === null || value === undefined || value === '') return '—'
  return pick(dicts[type], value)?.label || String(value)
}
function dictTagType(type, value) {
  if (value === null || value === undefined || value === '') return 'info'
  return pick(dicts[type], value)?.elTagType || 'info'
}

function formatDateTime(v) {
  if (!v) return '—'
  return String(v).slice(0, 16)
}

/** 距离截止的小时数（负数 = 已逾期）；后端无 SLA 字段，按截止时间实时算 */
function hoursLeft(v) {
  if (!v) return null
  const t = new Date(String(v).replace(/-/g, '/')).getTime()
  if (Number.isNaN(t)) return null
  return (t - Date.now()) / 3600000
}
function slaHours(v) {
  const h = hoursLeft(v)
  if (h === null) return '—'
  return String(Math.round(h))
}
function slaClass(v) {
  const h = hoursLeft(v)
  if (h === null) return ''
  if (h < 0) return 'sla-over'
  if (h < 24) return 'sla-danger'
  if (h < 72) return 'sla-warn'
  return 'sla-ok'
}

/** 进入：一律先到 COI 自报页（能否进评分由 C01 页按 COI 状态判断） */
function goEnter(row) {
  const assignId = row?.assignId
  if (!assignId) return
  router.push(`/review/tasks/${assignId}/coi`)
}

/** 批量申报 COI：汇总本人名下未提交问卷的任务，一屏一次提交 */
function goBatchCoi() {
  router.push('/review/coi/batch')
}

async function loadTasks() {
  loading.value = true
  degraded.value = false
  try {
    // 服务端已按登录专家收窄，无需传 expertId
    const res = await listReviewAssign({ pageNum: 1, pageSize: 200 })
    tasks.value = res.data?.rows || []
    expertName.value = tasks.value[0]?.expertName || ''
  } catch (e) {
    tasks.value = []
    degraded.value = true
  } finally {
    loading.value = false
  }
}

loadTasks()
</script>

<style lang="scss" scoped>
.page-card {
  :deep(.el-tabs) {
    margin: 0 0 8px;
  }

  :deep(.el-tabs__header) {
    margin-bottom: 6px;
  }
}

/* 页头右侧动作按钮：把批量入口推到标题行最右，避免挤在标题后面 */
.head-action {
  margin-left: auto;
}

.cell-sub {
  font-size: 11px;
  color: var(--mju-text-muted);
  margin-top: 2px;
}

.muted {
  color: var(--mju-text-muted);
}

.score-val {
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.sla-ok {
  color: var(--mju-text-secondary);
}

.sla-warn {
  color: #ff7d00;
  font-weight: 600;
}

.sla-danger {
  color: #f53f3f;
  font-weight: 600;
}

.sla-over {
  color: #f53f3f;
  font-weight: 700;
}

.foot-note {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.6;
}
</style>
