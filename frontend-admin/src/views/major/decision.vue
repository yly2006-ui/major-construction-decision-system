<template>
  <div class="app-container">
    <div class="mju-page-head">
      <el-breadcrumb separator="/" class="head-crumb">
        <el-breadcrumb-item :to="{ path: '/ledger' }">专业台账</el-breadcrumb-item>
        <el-breadcrumb-item :to="{ path: `/profile/${majorId}` }">专业画像</el-breadcrumb-item>
        <el-breadcrumb-item>决策单</el-breadcrumb-item>
      </el-breadcrumb>
      <div class="mju-head-row">
        <h2 class="mju-head-title">决策单</h2>
      </div>
      <p class="mju-head-sub">
        <template v-if="majorName">{{ majorName }}</template>
        <template v-else>{{ majorId || '未指定专业' }}</template>
        <template v-if="order"> · 决策单编号 {{ order.orderCode || '—' }}</template>
        <template v-if="order"> · 学年 {{ order.yearName || '—' }}</template>
        <template v-if="order"> · 批次 {{ order.batchName || '—' }}</template>
      </p>
    </div>

    <el-alert v-if="resolving" type="info" :closable="false" show-icon class="tip">
      <template #title>正在识别您绑定的专业…</template>
    </el-alert>
    <el-alert v-else-if="!majorId" type="info" :closable="false" show-icon class="tip">
      <template #title>未指定专业。</template>
    </el-alert>

    <el-alert v-if="yearMissHint" type="info" :closable="false" show-icon class="tip">
      <template #title>{{ yearMissHint }}</template>
    </el-alert>

    <data-fallback-alert
      :show="degraded"
      title="决策单接口未返回数据"
    />

    <!-- 跨学年链路：多个决策单时用学年切换 -->
    <div v-if="orders.length > 1" class="page-card order-switch">
      <span class="os-label">学年链路</span>
      <el-radio-group v-model="activeOrderId" size="small" @change="onOrderChange">
        <el-radio-button v-for="o in orders" :key="o.orderId" :value="o.orderId">
          {{ o.yearName || o.orderCode || ('#' + o.orderId) }}
        </el-radio-button>
      </el-radio-group>
    </div>

    <!-- 决策结论（自动写入） -->
    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon">
          <el-icon><Stamp /></el-icon>
        </span>
        <h3 class="card-title">决策结论</h3>
        <div class="card-head-extra">
          <el-tag v-if="order" :type="dictTagType('eval_order_status', order.orderStatus)" size="small">
            {{ dictLabel('eval_order_status', order.orderStatus) }}
          </el-tag>
          <el-button
            v-if="!order && verdict"
            type="primary"
            size="small"
            :loading="generating"
            @click="doGenerate"
          >按审定记录生成</el-button>
          <el-button
            v-if="order && order.orderStatus !== 'closed'"
            type="danger"
            plain
            size="small"
            :loading="closing"
            @click="doClose"
          >决策单闭环</el-button>
        </div>
      </div>

      <template v-if="order">
        <div class="concl-main">
          <el-tag :type="dictTagType('eval_verdict_category', order.category)" size="large">
            {{ dictLabel('eval_verdict_category', order.category) }}
          </el-tag>
          <span class="score">
            加权分：<strong>{{ formatNumber(order.score, 2) }}</strong>
          </span>
          <span v-if="order.reviewFreq" class="score is-sub">
            复盘频率：{{ dictLabel('eval_review_freq', order.reviewFreq) }}
          </span>
        </div>
        <div class="concl-note">
          <span class="cn-label">依据：</span>{{ order.conclusion || '—' }}
        </div>
        <div v-if="order.resourcePolicy" class="concl-note">
          <span class="cn-label">资源政策：</span>{{ order.resourcePolicy }}
        </div>
        <div class="concl-note">
          <span class="cn-label">与上学年对比：</span>
          <template v-if="order.lastYearCategory">
            {{ dictLabel('eval_verdict_category', order.lastYearCategory) }} →
            {{ dictLabel('eval_verdict_category', order.category) }}
          </template>
          <template v-else>无上学年类别（首次参评）</template>
        </div>

        <el-alert
          v-if="order.adjustFlag === '1'"
          type="warning"
          :closable="false"
          show-icon
          class="adjust-alert"
        >
          <template #title>教务处已调整结论类别：{{ order.adjustReason || '（未填调整理由）' }}</template>
        </el-alert>
      </template>

      <empty-state
        v-else
        text="尚无决策单"
        :sub="verdict ? '该专业已有审定记录，可点右上角「按审定记录生成」' : '该专业在当前批次还没有审定记录（审定即生成决策单）'"
      />
    </div>

    <!-- 行动任务 -->
    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon">
          <el-icon><Tickets /></el-icon>
        </span>
        <h3 class="card-title">行动任务</h3>
        <div class="card-head-extra">
          <span class="task-count">共 {{ tasks.length }} 项</span>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="tasks"
        stripe
        size="small"
        :empty-text="taskEmptyText"
      >
        <el-table-column label="序号" type="index" align="center" width="62" />
        <el-table-column label="任务" min-width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.title || '—' }}</template>
        </el-table-column>
        <el-table-column label="类别" width="90">
          <template #default="{ row }">
            <el-tag :type="dictTagType('eval_task_category', row.taskCategory)" size="small" effect="plain">
              {{ dictLabel('eval_task_category', row.taskCategory) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="责任主体" width="96">
          <template #default="{ row }">
            {{ dictLabel('eval_decision_owner_type', row.ownerType) }}
          </template>
        </el-table-column>
        <el-table-column label="责任人" width="110">
          <template #default="{ row }">{{ row.ownerName || row.ownerUserId || '—' }}</template>
        </el-table-column>
        <el-table-column label="截止日" width="110">
          <template #default="{ row }">{{ formatDate(row.dueAt) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="96">
          <template #default="{ row }">
            <el-tag :type="dictTagType('eval_task_status', row.taskStatus)" size="small">
              {{ dictLabel('eval_task_status', row.taskStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="进度" min-width="150">
          <template #default="{ row }">
            <el-progress
              :percentage="Number(row.progress || 0)"
              :stroke-width="6"
              :status="row.taskStatus === 'done' ? 'success' : undefined"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="132" fixed="right">
          <template #default="{ row }">
            <el-button
              size="small"
              type="primary"
              link
              :disabled="!canWrite || row.taskStatus === 'done'"
              @click="bump(row)"
            >+10%</el-button>
            <el-button
              size="small"
              type="success"
              link
              :disabled="!canWrite || row.taskStatus === 'done'"
              @click="markDone(row)"
            >完成</el-button>
          </template>
        </el-table-column>
      </el-table>

    </div>

    <!-- 任务甘特（BR-TASK-03）：条起点=创建时间、终点=截止时间、填充=进度 -->
    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon">
          <el-icon><DataLine /></el-icon>
        </span>
        <h3 class="card-title">任务甘特</h3>
        <div class="card-head-extra">
          <el-button link type="primary" size="small" icon="Refresh" :loading="ganttLoading" @click="loadGantt">刷新</el-button>
        </div>
      </div>
      <!-- 时间条几何与样式在 components/Mju/TaskGantt.vue，与管理端任务页共用一份 -->
      <task-gantt :rows="ganttRows" :loading="ganttLoading" />
    </div>

    <!-- 复盘记录（BR-TASK-04）：按任务留痕在页内合并成一条时间线 -->
    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon">
          <el-icon><Clock /></el-icon>
        </span>
        <h3 class="card-title">复盘记录</h3>
        <div class="card-head-extra">
          <el-tag v-if="order?.reviewFreq" size="small" type="info" effect="plain">
            复盘频率：{{ dictLabel('eval_review_freq', order.reviewFreq) }}
          </el-tag>
        </div>
      </div>
      <div v-loading="reviewLogLoading" class="review-log-wrap">
        <p v-if="reviewLogHint" class="review-log-hint">{{ reviewLogHint }}</p>
        <el-timeline v-if="reviewLogs.length">
          <el-timeline-item
            v-for="item in reviewLogs"
            :key="item.id"
            :timestamp="formatDateTime(item.operateTime)"
            placement="top"
            :type="actionTagTypeOf(item.action)"
          >
            <div class="log-head">
              <el-tag size="small" :type="actionTagTypeOf(item.action)" effect="plain">
                {{ actionLabel(item.action) }}
              </el-tag>
              <span class="log-task">{{ item._taskTitle }}</span>
              <span v-if="item.progressTo != null" class="log-progress">
                进度 {{ item.progressFrom != null ? item.progressFrom : '—' }} → {{ item.progressTo }}
              </span>
              <!-- 后端未回填操作人姓名，只有用户ID；查不到就老实显示ID，不编名字 -->
              <span v-if="item.operatorUserId != null" class="log-user">用户 #{{ item.operatorUserId }}</span>
            </div>
            <p v-if="item.content" class="log-content">{{ item.content }}</p>
            <p v-if="item.evidenceFileId != null" class="log-evidence">佐证附件 #{{ item.evidenceFileId }}</p>
          </el-timeline-item>
        </el-timeline>
        <empty-state
          v-else
          text="暂无复盘记录"
          sub="新增任务、更新进度、上传佐证、写复盘都会各留一条痕迹（只追加、可追溯）；本决策单下还没有任何留痕。"
        />
      </div>
    </div>
  </div>
</template>

<script setup name="MajorDecision">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Stamp, Tickets, DataLine, Clock } from '@element-plus/icons-vue'
import useUserStore from '@/store/modules/user'
import useYearStore from '@/store/modules/year'
import { resolveMenuRole } from '@/utils/roleMenu'
import { resolveMyMajorId } from '@/utils/myMajor'
import { useSztbDict } from '@/utils/sztbDict'
import EmptyState from '@/components/Mju/EmptyState.vue'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { getMajor } from '@/api/sztb/org/major'
import { listVerdict } from '@/api/sztb/snapshot/verdict'
import {
  listDecisionOrderByMajor,
  generateDecisionOrder,
  closeDecisionOrder
} from '@/api/sztb/output/decisionOrder'
import {
  listDecisionTask,
  updateDecisionTaskProgress,
  getTaskGantt,
  listDecisionTaskLogs
} from '@/api/sztb/output/decisionTask'
import { actionLabelOf, actionTagTypeOf } from '@/utils/taskLog'
import TaskGantt from '@/components/Mju/TaskGantt.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const yearStore = useYearStore()

const dicts = useSztbDict(
  'eval_verdict_category',
  'eval_order_status',
  'eval_task_category',
  'eval_task_status',
  'eval_decision_owner_type',
  'eval_review_freq',
  'eval_task_action'
)

const loading = ref(false)
const generating = ref(false)
const closing = ref(false)
const degraded = ref(false)
const resolving = ref(false)
const major = ref(null)
const orders = ref([])
const activeOrderId = ref(null)
const tasks = ref([])
const verdict = ref(null)

/** 任务甘特（按当前决策单） */
const ganttRows = ref([])
const ganttLoading = ref(false)
/** 复盘留痕（本决策单下各任务的留痕，页内合并成一条时间线） */
const reviewLogs = ref([])
const reviewLogLoading = ref(false)
/** 任务数超出上限时的说明（留痕按任务逐个拉，见 loadReviewLogs） */
const reviewLogHint = ref('')
/** 复盘留痕一次最多合并多少个任务 */
const MAX_LOG_TASKS = 20

const majorId = computed(() => route.query.majorId || route.params.majorId || '')
const majorName = computed(() => major.value?.majorName || '')
const order = computed(() => orders.value.find((o) => o.orderId === activeOrderId.value) || null)

/** 顶部学年切换器选中的学年（null = 不限定学年） */
const currentYearId = computed(() => (yearStore.yearId == null ? null : yearStore.yearId))
/** 当前学年下的决策单；不限定学年时即全量（跨学年链路） */
const ordersOfYear = computed(() =>
  currentYearId.value == null
    ? orders.value
    : orders.value.filter((o) => String(o.yearId) === String(currentYearId.value))
)
/**
 * 任务空态文案
 * ★ 任务改按 orderId 查后，一份「刚生成、还没派任务」的决策单会显示 0 条 —— 这是**修正**了
 *   原来的张冠李戴（结论卡显示 A 单、任务表却是 B 单的），但要告诉用户去哪找任务。
 */
const taskEmptyText = computed(() => {
  if (!order.value) return '尚无决策单，无法列出行动任务'
  return orders.value.length > 1
    ? '该决策单暂无行动任务；可点上方「学年链路」切换到其它决策单查看其任务'
    : '该决策单暂无行动任务'
})
/** 当前学年没有决策单、但历史学年有时明确说明 —— 否则「切了学年页面没变」会被误判成 bug */
const yearMissHint = computed(() => {
  if (currentYearId.value == null || ordersOfYear.value.length) return ''
  if (!orders.value.length) return ''
  const y = yearStore.options.find((o) => o.yearId === currentYearId.value)
  const name = y ? y.label || y.yearCode || y.yearId : currentYearId.value
  return `当前学年（${name}）没有决策单，下面显示的是最近一份：${order.value?.yearName || order.value?.orderCode || '—'}`
})

/** 写操作（进度/勾完成/生成/闭环）按角色放开：专业负责人与教务处/超管 */
const canWrite = computed(() => {
  const role = resolveMenuRole(userStore.roles)
  return role === 'major' || role === 'academic' || role === 'sysadmin' || !role
})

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

function formatNumber(v, digits = 2) {
  const n = Number(v)
  if (v === null || v === undefined || Number.isNaN(n)) return '—'
  return n.toFixed(digits)
}
function formatDate(v) {
  if (!v) return '—'
  return String(v).slice(0, 10)
}

/** 留痕时间要显示到分（同一天内可能有多条），与任务表的格式保持一致 */
function formatDateTime(v) {
  if (!v) return '—'
  return String(v).replace('T', ' ').slice(0, 16)
}

/** 留痕动作文案与标签色：口径统一在 utils/taskLog.js，别在本页再抄一份 */
function actionLabel(v) {
  return actionLabelOf(v, dictLabel)
}

/**
 * 学年先就位（同 division#ensureYearReady）：
 * ★ `await yearStore.ensureLoaded()` **不保证**学年已就位 —— loading 期间被并发调用会立刻 return，
 *   此时 selectedYearId 仍是 null ⇒ 本页会按「不限定学年」取数，表现为「切换学年没效果」。
 */
async function ensureYearReady() {
  try {
    await yearStore.ensureLoaded()
    const t0 = Date.now()
    while (!yearStore.loaded && Date.now() - t0 < 4000) {
      await new Promise((r) => setTimeout(r, 100))
    }
  } catch (e) {
    /* 学年接口不可用（角色 403）→ 不限定学年，按跨学年全量展示 */
  }
}

/** 决策单跨学年链路：接口 data 直接是数组（无分页） */
async function loadOrders() {
  const id = majorId.value
  if (!id) {
    orders.value = []
    activeOrderId.value = null
    return
  }
  try {
    const res = await listDecisionOrderByMajor(id)
    orders.value = Array.isArray(res.data) ? res.data : []
    // ★ 默认落点跟随顶部学年切换器：优先选中「当前学年」那一份；
    //   该学年没有单时回落到最新一份（由 yearMissHint 在页面上说明，避免"切了学年没反应"）
    const inYear = ordersOfYear.value
    const pick = inYear.length ? inYear[0] : orders.value[0]
    activeOrderId.value = pick?.orderId ?? null
  } catch (e) {
    orders.value = []
    activeOrderId.value = null
    degraded.value = true
  }
}

/**
 * 行动任务：按**当前决策单**查询
 * ★ 原来是按 majorId 全量查（跨学年混在一起），切学年时任务区纹丝不动；
 *   任务本身挂在决策单下（task.orderId），DecisionTaskQueryDto 也没有 yearId 字段，
 *   所以「按 orderId 查」才是让学年/决策单切换真正联动的唯一口径。
 */
async function loadTasks() {
  const id = majorId.value
  const oid = activeOrderId.value
  if (!id || !oid) {
    tasks.value = []
    return
  }
  loading.value = true
  try {
    const res = await listDecisionTask({ orderId: oid, pageNum: 1, pageSize: 200 })
    tasks.value = res.data?.rows || []
  } catch (e) {
    tasks.value = []
    degraded.value = true
  } finally {
    loading.value = false
  }
}

/**
 * 任务甘特：按**当前决策单**取时间条数据。
 * ★ 与任务表同源（都挂在决策单下），但甘特端点会做「未定截止日沉底」的排序、
 *   不落分页信封、一次给该单下全部任务 —— 所以单独取一次，而不是复用 tasks。
 */
async function loadGantt() {
  const oid = activeOrderId.value
  if (!oid) {
    ganttRows.value = []
    return
  }
  ganttLoading.value = true
  try {
    const res = await getTaskGantt(oid)
    ganttRows.value = Array.isArray(res.data) ? res.data : []
  } catch (e) {
    ganttRows.value = []
  } finally {
    ganttLoading.value = false
  }
}

/**
 * 复盘记录：后端只有「按任务查留痕」，没有按决策单聚合的接口 →
 * 拿当前决策单下的任务并发拉取后合并、按操作时间倒序。
 * ★ 这是 N+1：一个决策单下通常只有个位数任务，可接受；但**必须留上限**，
 *   否则极端情况（某单下上百项任务）会把后端打爆、页面也白屏很久。
 *   单条失败只丢那一条（各自 catch 成 null），不拖垮整块。
 */
async function loadReviewLogs() {
  const all = tasks.value || []
  const list = all.slice(0, MAX_LOG_TASKS)
  reviewLogHint.value =
    all.length > MAX_LOG_TASKS
      ? `该决策单下共 ${all.length} 项任务，本时间线只汇总前 ${MAX_LOG_TASKS} 项的留痕`
      : ''
  if (!list.length) {
    reviewLogs.value = []
    return
  }
  reviewLogLoading.value = true
  try {
    const results = await Promise.all(
      list.map((t) => listDecisionTaskLogs(t.taskId).catch(() => null))
    )
    const merged = []
    results.forEach((res, i) => {
      const task = list[i]
      ;(res?.data || []).forEach((item) => {
        merged.push({ ...item, _taskTitle: task.title || task.taskCode || `任务 #${task.taskId}` })
      })
    })
    // 操作时间倒序（单任务内后端已排好，这里是跨任务合并后的重排）
    merged.sort((a, b) => String(b.operateTime || '').localeCompare(String(a.operateTime || '')))
    reviewLogs.value = merged
  } catch (e) {
    reviewLogs.value = []
  } finally {
    reviewLogLoading.value = false
  }
}

async function loadMajor() {
  const id = majorId.value
  if (!id) {
    major.value = null
    return
  }
  try {
    const res = await getMajor(id)
    major.value = res.data || null
  } catch (e) {
    major.value = null
  }
}

/** 审定记录：仅用于「按审定记录生成决策单」时取 verdictId */
async function loadVerdict() {
  const id = majorId.value
  if (!id) {
    verdict.value = null
    return
  }
  try {
    const res = await listVerdict({ majorId: id, pageNum: 1, pageSize: 1 })
    verdict.value = res.data?.rows?.[0] || null
  } catch (e) {
    verdict.value = null
  }
}

/** 切换决策单（学年链路）→ 任务、甘特、复盘一并换到新的 orderId */
function onOrderChange() {
  loadTasks().then(() => Promise.all([loadGantt(), loadReviewLogs()]))
}

/** 进度 +10%（封顶 100，到 100 自动置 done） */
async function bump(row) {
  const next = Math.min(100, Number(row.progress || 0) + 10)
  const params = { progress: next }
  if (next === 100) params.taskStatus = 'done'
  try {
    await updateDecisionTaskProgress(row.taskId, params)
    row.progress = next
    if (next === 100) row.taskStatus = 'done'
    else if (row.taskStatus === 'pending') row.taskStatus = 'in_progress'
    ElMessage.success(`已更新进度：${next}%`)
  } catch (e) {
    /* 拦截器已提示 */
  }
}

async function markDone(row) {
  try {
    await ElMessageBox.confirm('确认将该行动任务勾选为「已完成」？', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  try {
    await updateDecisionTaskProgress(row.taskId, { progress: 100, taskStatus: 'done' })
    row.progress = 100
    row.taskStatus = 'done'
    ElMessage.success('已标记完成')
  } catch (e) {
    /* 拦截器已提示 */
  }
}

async function doGenerate() {
  if (!verdict.value?.verdictId) return
  generating.value = true
  try {
    await generateDecisionOrder(verdict.value.verdictId)
    ElMessage.success('已按审定记录生成决策单')
    await loadOrders()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    generating.value = false
  }
}

async function doClose() {
  if (!order.value?.orderId) return
  try {
    await ElMessageBox.confirm('决策单闭环后不可再调整，确认闭环？', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  closing.value = true
  try {
    await closeDecisionOrder(order.value.orderId)
    ElMessage.success('决策单已闭环')
    await loadOrders()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    closing.value = false
  }
}

/**
 * 无参自愈（同 portrait.vue#ensureMajorId 范式）：
 * 顶栏「决策单」是无参路由 `/decision`，专业负责人点进来页面拿不到 majorId。
 * 用 utils/myMajor.js#resolveMyMajorId() 把系统已知的绑定专业（sys_user_ext.major_id）
 * 读回来并 router.replace 成带参形式 —— 刷新、复制链接都不再丢参数。
 * 解析不出（教务处 / 校领导 / 学院管理员等未绑定专业的角色）返回空串，
 * 页面走「未指定专业」空态，不臆造专业ID。resolveMyMajorId 内部有角色门禁
 * （只对专业负责人生效），其余角色照第一条认领会张冠李戴。
 */
async function ensureMajorId() {
  if (majorId.value) return majorId.value
  resolving.value = true
  try {
    const mine = await resolveMyMajorId()
    if (mine == null) return ''
    router.replace({ path: '/decision', query: { majorId: String(mine) } })
    return String(mine)
  } finally {
    resolving.value = false
  }
}

async function loadAll() {
  degraded.value = false
  const id = await ensureMajorId()

  // 没有专业可展示：清空既有数据，由模板上的空态提示解释怎么进
  if (!id) {
    major.value = null
    orders.value = []
    activeOrderId.value = null
    tasks.value = []
    verdict.value = null
    ganttRows.value = []
    reviewLogs.value = []
    return
  }
  // ★ 学年必须先就位，否则 ordersOfYear 会按「不限定学年」算，切换学年看不出变化
  await ensureYearReady()
  await Promise.all([loadMajor(), loadOrders(), loadVerdict()])
  // 任务按**当前决策单**查，必须排在 loadOrders 之后（依赖 activeOrderId）；
  // 甘特同样依赖它，复盘还要用 tasks 的 taskId 列表 → 三者串成一条链
  await loadTasks()
  await Promise.all([loadGantt(), loadReviewLogs()])
}

watch(majorId, loadAll, { immediate: true })

// 切换学年时框架会用 /redirect 重挂本页（YearSelect#handleCommand），重挂即重新取数；
// 这里额外 watch switchSeq 兜住「原地刷新」的场景（同 division/index.vue）
watch(
  () => yearStore.switchSeq,
  () => {
    loadAll()
  }
)
</script>

<style lang="scss" scoped>
.head-crumb {
  margin-bottom: 12px;
}

.tip {
  margin-bottom: 14px;
}

.order-switch {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 12px 18px;
}

.os-label {
  font-size: 13px;
  color: var(--mju-text-muted);
  flex-shrink: 0;
}

.concl-main {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}

.score {
  font-size: 13px;
  color: var(--mju-text-primary);

  strong {
    font-size: 16px;
  }

  &.is-sub {
    color: var(--mju-text-secondary);
  }
}

.concl-note {
  margin-top: 10px;
  font-size: 13px;
  color: var(--mju-text-secondary);
  line-height: 1.6;

  .cn-label {
    color: var(--mju-text-muted);
  }
}

.adjust-alert {
  margin-top: 12px;
}

.task-count {
  font-size: 12px;
  color: var(--mju-text-muted);
}

/* ---------- 复盘记录（留痕时间线） ---------- */
.review-log-wrap {
  min-height: 80px;
}

.review-log-hint {
  margin: 0 0 10px;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.log-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 12px;
  color: var(--mju-text-secondary);
}

.log-task {
  font-weight: 500;
  color: var(--mju-text-primary);
}

.log-progress {
  color: var(--el-color-primary);
}

.log-user {
  color: var(--mju-text-muted);
}

.log-content {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.log-evidence {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.foot-note {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.6;
}
</style>
