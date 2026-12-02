<!--
  任务甘特（BR-TASK-03）

  【数据源】GET /sztb/output/task/gantt?orderId= → R<List<DecisionTaskVo>>（不分页）
    · 条起点 = 任务创建时间（createTime）、条终点 = **截止时间**（dueAt）、填充比例 = 进度（progress）
    · 已定截止日的排前、**未定截止日的沉底**：后者画不出时间条，本组件单独列出而不是静默丢弃
    · 后端只做展示层数据，不做依赖编排 / 关键路径 / 资源平衡 —— 本组件也不做

  【为什么抽成组件】
    `views/output/task/index.vue`（管理端任务页）与 `views/major/decision.vue`（P10 专业视角）
    都要这块展示，几何计算与样式只写一份，免得两处各算一套、边界值各偏一点。

  ⚠ 画不出条的历史数据：`dueAt` 在建任务时才被后端定为必填，老数据可能为空；
    `createTime` 缺失时用 dueAt 兜底当起点（条宽落到最小值），不臆造开始时间。

  【轴跨度】⛔ 别再用「跨度不足 1 天就补成 1 天」这类固定下限（2026-10-13 已改）：
    它会把分钟级的任务压成 1.8% 的一条缝。现在按 AXIS_UNITS 档位取「够用的最小时长」，
    窗口以数据中点为心、两端各留 4%；跨度 < 2 天时轴首尾标到分钟。
-->
<template>
  <div v-loading="loading" class="task-gantt">
    <el-alert
      v-if="!loading && !rows.length"
      type="info"
      show-icon
      :closable="false"
      title="暂无行动任务"
      description="该决策单下还没有任务。甘特按决策单聚合，请先在「行动任务」里新增并填好截止时间。"
    />
    <template v-else-if="!loading">
      <!-- 时间轴刻度：只标首尾，避免刻度过密看不清；
           ★ 跨度不足 2 天时标到分钟（见 formatAxis）—— 28 分钟的条配「只标到日」的轴，
             会被读成「跨了两天」（2026-10-13 用户反馈就是这个观感） -->
      <div class="gantt-scale">
        <span>{{ formatAxis(geom.from, geom.span) }}</span>
        <!-- 「今天」线只在今天落进轴窗口时才画（轴现在贴着任务，窗口可能早就翻篇）⇒ 图例跟着一起隐藏 -->
        <!-- <span class="gantt-axis-mid">
          {{ geom.todayLeft !== null ? '今天标红线 · ' : '' }}条长 = 创建日 → 截止日 · 深色填充 = 进度
        </span> -->
        <span>{{ formatAxis(geom.to, geom.span) }}</span>
      </div>

      <div v-for="row in geom.rows" :key="row.taskId" class="gantt-row">
        <div class="gantt-label" :title="row.title">
          <span class="gantt-title">{{ row.title || row.taskCode || `任务 #${row.taskId}` }}</span>
          <span class="gantt-owner">{{ ownerLabel(row.ownerType) }}</span>
        </div>
        <div class="gantt-track">
          <div
            class="gantt-bar"
            :style="{ left: row._left + '%', width: row._width + '%' }"
            :title="`${row.createTime || '未记录创建时间'} → ${row.dueAt}（进度 ${progressOf(row)}%）`"
          >
            <div class="gantt-bar-fill" :style="{ width: progressOf(row) + '%' }"></div>
            <!-- 条够宽：百分比写在条内右端 -->
            <span v-if="row._width >= NARROW_BAR" class="gantt-bar-text">{{ progressOf(row) }}%</span>
          </div>
          <!-- 条太窄（条内放不下，会被 overflow 裁掉）：百分比挪到条外，别让进度凭空消失 -->
          <span
            v-if="row._width < NARROW_BAR"
            class="gantt-bar-out"
            :style="outLabelStyle(row)"
          >{{ progressOf(row) }}%</span>
          <div v-if="geom.todayLeft !== null" class="gantt-today" :style="{ left: geom.todayLeft + '%' }" title="今天"></div>
        </div>
        <div class="gantt-due">{{ shortDate(row.dueAt) }}</div>
      </div>

      <!-- 未定截止日：画不出时间条，单独列出（沉底），不静默丢弃 -->
      <template v-if="geom.undated.length">
        <el-divider content-position="left">未定截止日（{{ geom.undated.length }}）</el-divider>
        <el-table :data="geom.undated" size="small" border>
          <el-table-column label="任务标题" prop="title" show-overflow-tooltip />
          <el-table-column label="责任主体" width="100" align="center">
            <template #default="{ row }">{{ ownerLabel(row.ownerType) }}</template>
          </el-table-column>
          <el-table-column label="进度" width="90" align="center">
            <template #default="{ row }">{{ Number(row.progress) || 0 }}%</template>
          </el-table-column>
          <el-table-column label="状态" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row.taskStatus)" size="small">
                {{ statusLabel(row.taskStatus) }}
              </el-tag>
            </template>
          </el-table-column>
        </el-table>
      </template>
    </template>
  </div>
</template>

<script setup name="TaskGantt">
import { computed } from 'vue'
import { useSztbDict } from '@/utils/sztbDict'
import { labelFromDict } from '@/utils/voDictLabel'

const props = defineProps({
  /** DecisionTaskVo[]（GET /sztb/output/task/gantt 的 data） */
  rows: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false }
})

const dicts = useSztbDict('eval_task_status', 'eval_decision_owner_type')

function dictLabel(type, value) {
  if (value === null || value === undefined || value === '') return ''
  return labelFromDict(dicts[type], value) || ''
}
function ownerLabel(value) {
  return dictLabel('eval_decision_owner_type', value) || value || '—'
}
function statusLabel(value) {
  return dictLabel('eval_task_status', value) || value || '—'
}
function statusTagType(value) {
  if (value === 'done') return 'success'
  if (value === 'cancelled') return 'info'
  if (value === 'in_progress') return 'primary'
  return 'warning'
}

/** 时间字符串 → 毫秒。后端给的是「yyyy-MM-dd HH:mm:ss」，Safari 不认空格分隔，先换成 / */
function parseTime(v) {
  if (!v) return null
  const t = new Date(String(v).replace('T', ' ').replace(/-/g, '/')).getTime()
  return Number.isFinite(t) ? t : null
}

/** 只显示到分：yyyy-MM-dd HH:mm */
function shortDate(v) {
  if (!v) return '—'
  return String(v).replace('T', ' ').slice(0, 16)
}

/** 毫秒 → yyyy-MM-dd HH:mm（用本地时区，别走 toISOString —— 那是 UTC，会差一天） */
function formatDayTime(ms) {
  const d = new Date(ms)
  const p = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`
}

/** 毫秒 → yyyy-MM-dd */
function formatDay(ms) {
  return formatDayTime(ms).slice(0, 10)
}

/**
 * 轴首尾标签：跨度 < 2 天时标到分钟，否则只标到日。
 * 短任务（分钟级）配「只标到日」的轴，首尾会显示成两个日期，读起来像跨了整整两天。
 */
function formatAxis(ms, span) {
  return span < 2 * DAY ? formatDayTime(ms) : formatDay(ms)
}

/** 进度百分比（兜底 0） */
function progressOf(row) {
  return Number(row.progress) || 0
}

/**
 * 窄条的百分比标签位置（条内放不下时用）：
 * 默认贴在条的右侧；右侧余量不足（条的右端超过 88%）就改贴条的左侧，避免撞到右边的截止日列。
 */
function outLabelStyle(row) {
  const right = (Number(row._left) || 0) + (Number(row._width) || 0)
  if (right > 88) {
    return { left: row._left + '%', transform: 'translateX(calc(-100% - 6px))' }
  }
  return { left: right + '%', transform: 'translateX(6px)' }
}

const DAY = 86400000

/**
 * 轴的最小时长档位（毫秒）：取「不比数据跨度小的最小档」。
 *
 * ★ 2026-10-13 修：原来是硬给 1 天（`max-min < 1天 ⇒ max = min + 1天`），
 *   于是一个「创建 23:31:44 → 截止 00:00:00」只活了 **28 分钟**的任务，
 *   条长只有 `28分 / 25.9小时 = 1.8%`，在页面上就是左端的一小条缝（用户反馈现场）。
 *   档位化的效果：单任务时条宽稳定落在 40%~80%，既不成一条缝，也不会铺满整行
 *   （铺满整行是原作者刻意避免的，见下）。
 */
const AXIS_UNITS = [
  3600000, // 1 小时
  6 * 3600000, // 6 小时
  12 * 3600000, // 12 小时
  DAY, // 1 天
  3 * DAY,
  7 * DAY,
  14 * DAY,
  30 * DAY,
  90 * DAY,
  180 * DAY,
  365 * DAY,
  1095 * DAY
]

/** 条窄于这个百分比时，百分比标签挪到条外（条内会被 overflow:hidden 裁掉） */
const NARROW_BAR = 8

/** 甘特几何：时间轴范围、每条的 left/width、今天的标线位置 */
const geom = computed(() => {
  const list = props.rows || []
  const dated = list.filter((r) => r.dueAt)
  const undated = list.filter((r) => !r.dueAt)

  const stamps = []
  dated.forEach((r) => {
    const s = parseTime(r.createTime)
    const e = parseTime(r.dueAt)
    if (s !== null) stamps.push(s)
    if (e !== null) stamps.push(e)
  })
  const min = stamps.length ? Math.min(...stamps) : Date.now()
  const max = stamps.length ? Math.max(...stamps) : min + DAY

  // 数据跨度先抬到「够用的最小时长档」，再以数据中点为心、两端各留 4% 边距
  const raw = max - min
  const span = Math.max(raw, AXIS_UNITS.find((u) => u >= raw) || raw)
  const mid = (min + max) / 2
  const pad = span * 0.04
  const from = mid - span / 2 - pad
  const to = mid + span / 2 + pad
  const full = to - from

  const rows = dated.map((r) => {
    const s = parseTime(r.createTime)
    const e = parseTime(r.dueAt)
    const start = s !== null ? s : e
    const end = e !== null ? Math.max(e, start) : start
    return {
      ...r,
      _left: ((start - from) / full) * 100,
      // 条太窄会看不见，给 2.5% 可视下限（只影响画法，不动位置；位置仍是真实时间比例）
      _width: Math.max(((end - start) / full) * 100, 2.5)
    }
  })

  const now = Date.now()
  const todayLeft = now >= from && now <= to ? ((now - from) / full) * 100 : null
  return { rows, undated, from, to, span: full, todayLeft }
})
</script>

<style lang="scss" scoped>
.gantt-scale {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--mju-text-muted);
  padding: 0 0 6px;
  border-bottom: 1px solid var(--el-border-color-lighter);
  margin-bottom: 10px;
}

.gantt-axis-mid {
  color: var(--el-text-color-placeholder);
}

.gantt-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 0;
}

.gantt-label {
  width: 200px;
  flex: none;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.gantt-title {
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.gantt-owner {
  font-size: 11px;
  color: var(--mju-text-muted);
}

.gantt-track {
  position: relative;
  flex: 1;
  height: 22px;
  background: var(--el-fill-color-light);
  border-radius: 3px;
}

.gantt-bar {
  position: absolute;
  top: 3px;
  height: 16px;
  background: #dbe7fb;
  border-radius: 3px;
  overflow: hidden;
  display: flex;
  align-items: center;
}

.gantt-bar-fill {
  height: 100%;
  background: #0a57f0;
  border-radius: 3px 0 0 3px;
}

.gantt-bar-text {
  position: absolute;
  right: 6px;
  font-size: 11px;
  color: #1d2129;
  font-variant-numeric: tabular-nums;
}

/* 窄条（< NARROW_BAR%）的百分比标签：挪到条外，否则会被 .gantt-bar 的 overflow:hidden 裁掉 */
.gantt-bar-out {
  position: absolute;
  top: 4px;
  font-size: 11px;
  color: var(--mju-text-muted);
  font-variant-numeric: tabular-nums;
  white-space: nowrap;
  pointer-events: none;
}

.gantt-today {
  position: absolute;
  top: 0;
  bottom: 0;
  width: 1px;
  background: #f53f3f;
}

.gantt-due {
  width: 110px;
  flex: none;
  text-align: right;
  font-size: 12px;
  color: var(--mju-text-muted);
}
</style>
