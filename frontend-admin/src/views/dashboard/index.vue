<template>
  <div class="app-container">
    <!-- 页头：标题 + 学年 / 角色 / 清单锁定版本 -->
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">决策驾驶舱</h2>
        <div>
          <span class="mju-head-sub">
            <el-icon>
              <Calendar />
            </el-icon>
            <span class="mju-head-info">
              学年 {{ yearStore.yearLabel }}
            </span>
            <el-icon>
              <User />
            </el-icon>
            <template v-if="roleLabel">
              <span class="mju-head-info">
                {{ roleLabel }}
              </span>
            </template>
            <el-icon>
              <Files />
            </el-icon>
            <span class="mju-head-info">
              清单版本：{{ formatOrDash(listVersion) }}
            </span>
          </span>
        </div>
      </div>
    </div>
    <DataFallbackAlert :show="degraded" title="驾驶舱接口未返回数据"
      description="请确认当前账号具备权限。" />
    <div class="cockpit-body">
      <!-- 左列 -->
      <div class="cockpit-col cockpit-col-main">
        <!-- 一、KPI 六宫格
             ★ 2026-10-26：支持点击下钻（甲方反馈「点了没反应」）。
               可点与否由 `card.link` 决定 —— 只有当前账号对该目标页有权限时才会赋值，
               没权限的卡保持静态，避免点进去 403 反而更像坏了。 -->
        <div class="kpi-grid">
          <kpi-card v-for="card in kpiCards" :key="card.key" :label="card.label" :value="card.value"
            :suffix="card.suffix" :decimals="card.decimals" :icon="card.icon" :color="card.color" :meta="card.meta"
            :muted="card.muted" :illustration="kpiArt(card.key)"
            :clickable="!!card.link"
            :title="card.link ? `查看${card.linkTitle}` : ''"
            @click="goDrill(card)" />
        </div>

        <!-- 二、当前批次状态 -->
        <section class="page-card cockpit-card batch-card">
          <div class="card-header">
            <span class="card-title">当前批次状态</span>
          </div>
          <!-- 批次主体内容
               数据源：GET /sztb/dashboard/current-batch → CurrentBatchVo（后端 2026-09-21 新增）。
               stage 只下发字典值，中文名在前端查 eval_batch_stage；
               无候选批次时后端返回 batchId 为 null 的空对象，故整块需判空。 -->
          <div class="batch-content">
            <div class="batch-name">{{ batchName }}</div>
            <div style="padding-bottom: 50px;">
              <div class="batch-meta">
                <span class="stage-tag" :class="{ 'is-empty': !hasBatch }">
                  阶段: {{ stageLabel }}
                </span>
                <span class="time-tip">
                  <el-icon>
                    <Clock />
                  </el-icon>
                  {{ remainText }}
                </span>
              </div>
              <div class="progress-wrap">
                <!-- 无数据时不出进度条，避免 0 被画成"已统计但为 0" -->
                <el-progress v-if="stagePercent !== null" :percentage="stagePercent" :show-text="false"
                  :stroke-width="10" />
                <div v-else class="progress-empty"></div>
                <span class="percent-text">
                  {{ stagePercent === null ? '—' : `${Math.round(stagePercent)}%` }}
                </span>
              </div>
            </div>

            <div class="stage-desc">
              <template v-if="hasBatch">
                阶段序位 {{ batchInfo.stageIndex }} / {{ batchInfo.stageTotal || BATCH_STAGE_COUNT }} ·
                <template v-if="batchInfo.stageEnteredAt">进入本阶段 {{ batchInfo.stageEnteredAt }}</template>
                <template v-else>进入本阶段时间未记录</template>
              </template>
              <template v-else>
                学年主时钟共 {{ BATCH_STAGE_COUNT }} 阶段：准备 → 任务发布 → 填报 → 初审 → 评审 → 审定 → 公示归档
              </template>
            </div>
          </div>
          <div class="card-foot">
            <!-- 批次管理入口只给「有批次写权限」的角色（教务处）。
                 ★ 2026-10-08：校领导是**只读监督**角色 —— 后端 sys_menu 虽然给他下发了
                   评审批次菜单，但只授了 `sztb:batch:list/query`（无 add/edit/stage）。
                   入口留着，等于把人送进一个他不能操作的页面（报障原图就是点这里进去的）。
                 判据 = 任一写权限 + 非只读角色（双保险，详见 roleMenu.js#isReadOnlyRole）。 -->
            <el-button v-if="canManageBatch" type="primary" link @click="handleGoBatch">查看批次管理 ></el-button>
          </div>
        </section>
        <!-- 三、L1 红线命中专业清单 —— 已隐藏（2026-09-30）
             该卡在 1.0 里本来就是**空占位**：L1 红线判定已收口，
             接口以 notInScope 显式标注 redLineWarnCount 无数据源，本卡不出表格。
             既然永远只有一块「无数据源」空态，占着版面没有信息量，故整块撤掉。
             恢复方式：把下方 section 还原即可（数据源要等后端补 L1 红线判定）。
        -->
      </div>
      <!-- 右列 -->
      <div class="cockpit-col cockpit-col-side">
        <!-- 四、评审任务进度分布 -->
        <section class="page-card cockpit-card">
          <div class="card-header">
            <span class="card-title">评审任务进度分布</span>
          </div>
          <div class="donut-row" :class="{ 'is-drill': !!drill.review }" @click="handleGoReview">
            <div class="donut">
              <svg class="donut-svg" viewBox="0 0 120 120">
                <circle class="donut-track" cx="60" cy="60" :r="DONUT_RADIUS" />
                <circle v-for="segment in donutSegments" :key="segment.key" class="donut-arc" cx="60" cy="60"
                  :r="DONUT_RADIUS" :stroke="segment.color" :stroke-dasharray="segment.dasharray"
                  :stroke-dashoffset="segment.dashoffset" />

              </svg>
              <div class="donut-center">
                <div class="donut-center-label">评审完成度</div>
                <div class="donut-center-value">{{ progressRateText }}</div>
              </div>
            </div>

            <!-- 图例：四段互斥（和 = total），数字与环内弧长一一对应 -->
            <ul class="donut-legend">
              <li v-for="item in progressSummaryRows" :key="item.key" class="legend-item">
                <span class="legend-dot" :style="{ background: item.color }"></span>
                <span class="legend-label">{{ item.label }}</span>
                <span class="legend-value">{{ formatOrDash(item.count) }}</span>
              </li>
            </ul>
          </div>
          <div v-if="drill.review" class="card-foot">
            <el-button type="primary" link @click="handleGoReview">
              查看评审任务明细 >
            </el-button>
          </div>
        </section>
        <!-- 五、三张清单摘要 -->
        <section class="page-card cockpit-card">
          <div class="card-header">
            <span class="card-title">三张清单摘要</span>
          </div>
          <div v-for="item in listCards" :key="item.type" class="list-row"
            :class="[item.cls, { 'is-drill': !!drill.lists }]" @click="handleGoLists">
            <div class="list-icon">
              <el-icon :size="22">
                <component :is="item.icon" />
              </el-icon>
            </div>
            <div class="list-text">
              <div class="list-num">{{ formatOrDash(item.itemCount) }}</div>
              <div class="list-label">
                {{ item.label }}
                <el-tag v-if="item.statusLabel" size="small" :type="item.statusTag">{{ item.statusLabel }}</el-tag>
              </div>
              <div class="list-hint">{{ item.hint }}</div>
            </div>
            <el-icon v-if="drill.lists" class="list-arrow">
              <ArrowRight />
            </el-icon>
          </div>
          <div v-if="drill.lists" class="card-foot">
            <span class="list-foot-link" @click="handleGoLists">
              查看完整三张清单（{{ formatOrDash(listVersion) }}）
              <el-icon>
                <ArrowRight />
              </el-icon>
            </span>
          </div>
        </section>
        <!-- 六、行动任务概览 -->
        <section class="page-card cockpit-card">
          <div class="card-header">
            <span class="card-title">行动任务概览</span>
          </div>
          <ul class="task-list">
            <li v-for="item in taskRows" :key="item.key" class="task-row"
              :class="{ 'is-drill': !!drill.task }" @click="handleGoTask">
              <span class="task-label">{{ item.label }}</span>
              <span class="task-value" :class="{ 'is-danger': item.danger }">{{ item.value }}</span>
            </li>
          </ul>
          <p class="card-note">
            按期完成率分母为「已到期」任务，无已到期任务时接口返回 null，此处显示 —，不臆造 0% 或 100%。
          </p>
          <div v-if="drill.task" class="card-foot">
            <el-button type="primary" link @click="handleGoTask">
              查看行动任务台账 >
            </el-button>
          </div>
        </section>
      </div>
    </div>
  </div>
</template>

<script setup name="Dashboard">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
// Element Plus 图标引入
import { Calendar, User, Files, ArrowRight, InfoFilled, Clock, CircleCheck, TrendCharts, Warning, DArrowRight } from '@element-plus/icons-vue'

import KpiCard from '@/components/Mju/KpiCard.vue'
import { kpiArt } from '@/components/Mju/dashboardArt'
// EmptyState 已随「L1 红线命中专业清单」卡一起撤除（本页不再有空态占位卡）
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useBusinessBundle } from '@/composables/useBusinessData'
import { getDashboardKpis, listDashboardSummaries, getDashboardReviewProgress, getDashboardCurrentBatch } from '@/api/sztb/output/dashboard'
import { useSztbDict } from '@/utils/sztbDict'
import { BATCH_STAGE_COUNT } from '@/utils/mju'
import { displayRoleLabel, isReadOnlyRole, resolveMenuRole } from '@/utils/roleMenu'
import auth from '@/plugins/auth'
import useYearStore from '@/store/modules/year'
import useUserStore from '@/store/modules/user'
const router = useRouter()
const yearStore = useYearStore()
const userStore = useUserStore()

/** 进度环半径（viewBox 120×120，描边 16 后正好贴边留白） */
const DONUT_RADIUS = 50
const DONUT_CIRCUMFERENCE = 2 * Math.PI * DONUT_RADIUS

/** 数据源：驾驶舱四个只读聚合接口（模块 07 · T07-10），并行加载、单个失败不影响其它
 *
 * 学年过滤**不用手写**：这四个接口都标了 `yearScope: true`，
 * 请求拦截器会自动带上顶部学年切换器选中的 yearId；
 * 未限定学年时（切换器显示「当前学年」）不传，后端按 is_current 统计。
 */
const biz = useBusinessBundle({
  kpis: { fetcher: () => getDashboardKpis() },
  progress: { fetcher: () => getDashboardReviewProgress() },
  summaries: { fetcher: () => listDashboardSummaries() },
  currentBatch: { fetcher: () => getDashboardCurrentBatch() }
})
const degraded = biz.degraded

/** 先确保学年已加载（拿到 yearId 后拦截器才能注入），再加载四个聚合接口 */
async function reload() {
  await yearStore.ensureLoaded()
  await biz.load()
}

/** request 拦截器返回的是 R 包装体，业务数据在 data 字段 */
const kpi = computed(() => biz.kpis.value?.data || null)
const progress = computed(() => biz.progress.value?.data || null)
const summaryRows = computed(() => biz.summaries.value?.data || [])
const dicts = useSztbDict('eval_list_type', 'eval_list_status', 'eval_batch_stage')

/** 三清单类型与顺序：dict eval_list_type（重点强化 / 升级培育 / 限制撤销）
 *  `icon` 用于摘要卡的左侧图标块（设计稿：圆形对勾 / 上升趋势 / 警告三角），
 *  配色不在此写死——由 `.list-row.cat-bg-*` 派生的 `--row-color` 统一给（底色与数字同源）。 */
const LIST_TYPES = [
  { type: 'key_build', cls: 'cat-bg-focus', icon: CircleCheck, hint: '加权分 ≥ 3.75 滞回上沿' },
  { type: 'upgrade', cls: 'cat-bg-upgrade', icon: TrendCharts, hint: '加权分 [3.0, 3.75)' },
  { type: 'restrict', cls: 'cat-bg-adjust', icon: Warning, hint: '加权分 < 2.25 / L1 红线' }
]

/* ⛔ 「红线预警」「SLA 达成率」两张 KPI 卡已隐藏（2026-09-30）
 *   它们由接口返回体 notInScope 驱动，恒显示 `—` + 「1.0 不纳入范围」，
 *   占一个卡位却不携带任何指标值，故连同 NOT_IN_SCOPE_META / notInScopeKeys 一起撤掉。
 *   恢复方式：还原常量 + kpiCards 里那两项（key 仍为 redLine / slaRate，
 *   插画映射在 components/Mju/dashboardArt.js 里保留着，回来即可用）。 */

/**
 * 当前登录角色名，用于页头展示。
 * 若依下发的 roles 是 roleKey 数组（如 ["school_leader"]），
 * 直接 join 会显示成 `school_leader` 原始串，故统一走 roleMenu 的映射表翻成中文
 * （school_leader → 校领导）；未登记的角色回落原样。识别不出角色时返回 ''，页头会隐藏该片段。
 */
const roleLabel = computed(() => displayRoleLabel(userStore.roles))

/**
 * 是否只读（监督）角色 —— 目前只有校领导。
 * ★ 2026-10-08：校领导只「看驾驶舱 / 三张清单 / 审定结果、监督 SLA」，
 *   不参与批次维护。口径与实现见 `utils/roleMenu.js#isReadOnlyRole`。
 */
const isReadOnly = computed(() => isReadOnlyRole(userStore.roles))

/**
 * 是否评审专家（roleKey 命中 `ROLE_ALIASES.expert`：review_expert / sztb_expert / expert …）。
 * 下钻落点按它分先后，见下方 `assignCandidates`。
 */
const isExpert = computed(() => resolveMenuRole(userStore.roles) === 'expert')

/**
 * 是否具备「批次管理」写权限（新增 / 修改 / 阶段迁移，任一即可）。
 * 决定「当前批次状态」卡底部要不要给「查看批次管理 >」入口：
 *   · 教务处（有写权限）→ 保留入口；
 *   · 校领导（只有 list/query）→ 不给入口，避免送进一个点不动的管理页。
 */
const canManageBatch = computed(
  () => !isReadOnly.value && auth.hasPermiOr(['sztb:batch:add', 'sztb:batch:edit', 'sztb:batch:stage'])
)

/**
 * 驾驶舱下钻目标（2026-10-26 · 甲方反馈「各模块点击后无反应」）
 *
 * 逐块给下钻，但**必须先判权限**：各角色权限差异极大 —— 实测校领导只有
 * `sztb:list:list` + `sztb:batch:list`，教务处几乎全有。给出无权限的入口，
 * 点下去就是 403「无操作权限」，比不响应更像故障。
 * 故统一口径：**有权限、且该路由确实已下发**才给路径，模板按 `drill.xxx`
 * 有没有值决定是否可点 / 显示箭头 / 底部入口（判定在 `firstAllowed`）。
 *
 * 路径来源：后端 sys_menu（父目录 path + 子 path 拼接），非前端臆造：
 *   · `/org/major`        ← org/major            专业档案（sztb:major:list）
 *   · `/expertList/score` ← expertList/score     专家评分（sztb:score:list）
 *   · `/review/tasks`     ← review/tasks         我的评审任务（sztb:assign:query）
 *   · `/assign`           ← assign               任务分配（sztb:assign:list）
 *   · `/task`             ← task                 行动任务台账（sztb:task:list）
 *   · `/output/lists`     ← output/lists         三张清单（sztb:list:list）
 *   ✗ 填报率**无落点**：`fill/submission` 无对应页面（见下方注释），故不列。
 * ⚠ 别改成 `/lists/index`、`/batch`、`/batch/index` 这类静态旧路径 —— 静态块已删，只会 404。
 */
function drillTargets() {
  return {
    major: { path: '/org/major', perm: 'sztb:major:list', label: '专业档案' },
    // ⛔ 填报率**不接下钻**（2026-10-26）：`/fill/submission`（册子台账）在仓库里没有对应页面，
    //   被 COMPONENT_ALIAS 映射到 `prof/my-major`（「我的专业填报」，按当前登录人的 major_id 取数）。
    //   校领导 / 教务处都没有 major_id ⇒ 点进去是空页，且该页要 sztb:submission:query 等权限，
    //   会连环 403 —— 属于「假入口」，比不可点更糟。
    //   真要接下钻，前提是先新做一个「全校册子台账」页（后端 listSubmission 已具备），
    //   或后端补一个按批次聚合的填报进度接口。见 2026-10-26 工作日志。
    score: { path: '/expertList/score', perm: 'sztb:score:list', label: '专家评分' },
    // COI 锁定 / 评审进度明细：落点顺序按角色定，见 `assignCandidates`
    coi: assignCandidates(),
    review: assignCandidates(),
    task: { path: '/task', perm: 'sztb:task:list', label: '行动任务台账' },
    lists: { path: '/output/lists', perm: 'sztb:list:list', label: '三张清单' }
  }
}

/**
 * ★ 2026-10-29 甲方要求：**专家点进去是「我的评审任务」，其他人点进去是「任务分配」**。
 *
 * 为什么不能只靠权限串判断先后：两个落点的权限在专家身上并不互斥 ——
 *   专家只持有 `sztb:assign:query`（2346 我的评审任务），教务处同时持有
 *   `query` + `list`（2014 任务分配 已补授权）。单看 `hasPermi` 谁排前面都会
 *   让某一类角色走到别人的页面上去，所以这里用**角色**定顺序，权限只作二次校验。
 *
 * ⚠ 两个 path 都来自后端 sys_menu（`assign` / `review/tasks`）：
 *   未授权给该角色时 `getRouters` **不会注入该路由** —— 会出现「有权限串、没路由 ⇒ 白屏」。
 *   故 `firstAllowed` 除了判权限，还要过一道 `routeExists()`（2026-10-29 教务处白屏事故）。
 */
function assignCandidates() {
  // 2026-11-01：任务分配菜单从顶级（parent_id=0）挂到「专家与评审」(2010) 下，
  // 路由随之由 /assign 变为 /expertList/assign —— 这里必须同步，否则 routeExists 判假，下钻入口消失。
  const toAssign = { path: '/expertList/assign', perm: 'sztb:assign:list', label: '任务分配' }
  const toTasks = { path: '/review/tasks', perm: 'sztb:assign:query', label: '评审任务' }
  return isExpert.value ? [toTasks, toAssign] : [toAssign, toTasks]
}

/**
 * 该路径在当前路由表里是否真的可达。
 *
 * 动态路由由后端菜单注入（见 `store/modules/permission.js`），未授权就没有这条路由；
 * 而 constantRoutes 里挂了兜底 `/:pathMatch(.*)*`，所以**不能用 `matched.length` 判**，
 * 要专门认这个兜底记录（与 `router/index.js` 的自检同口径）。
 *
 * 意义：宁可不出箭头，也不要给一个点下去 404/白屏的假入口。
 */
function routeExists(path) {
  try {
    const resolved = router.resolve(path)
    return !(resolved.matched || []).some((m) => m.path === '/:pathMatch(.*)*')
  } catch (e) {
    return false
  }
}

/** 候选里取第一个「有权限且路由可达」的；一个都不命中则 null（= 该块不给下钻入口） */
function firstAllowed(candidate) {
  const list = Array.isArray(candidate) ? candidate : [candidate]
  return list.find((item) => (!item.perm || auth.hasPermi(item.perm)) && routeExists(item.path)) || null
}

/** 各下钻目标的实际可用落点（对象或 null），模板与跳转函数共用同一份判定 */
const drill = computed(() => {
  const out = {}
  Object.entries(drillTargets()).forEach(([key, candidate]) => {
    out[key] = firstAllowed(candidate)
  })
  return out
})

const kpiCards = computed(() => {
  const k = kpi.value
  const p = progress.value
  const fillTotal = Number(k?.fillTotal)
  const fillSubmitted = Number(k?.fillSubmitted)
  const fillMissing = Number.isFinite(fillTotal) && Number.isFinite(fillSubmitted) ? fillTotal - fillSubmitted : null
  return [
    {
      key: 'activeMajor',
      label: '在招专业',
      value: formatOrDash(k?.activeMajorCount),
      icon: 'School',
      color: '#2B5BFF',
      meta: { dir: 'flat', text: `提交 ${formatOrDash(k?.fillSubmitted)} / ${formatOrDash(k?.fillTotal)}` },
      link: drill.value.major,
      linkTitle: drill.value.major?.label
    },
    {
      key: 'fillRate',
      label: '填报率',
      value: rateValue(k?.fillRate),
      suffix: rateSuffix(k?.fillRate),
      icon: 'Document',
      color: '#16A34A',
      meta: { dir: 'flat', text: fillMissing === null ? '填报进度接口无数据' : `未填报 ${fillMissing} 份提报册` }
    },
    // ⛔ key='redLine'（红线预警）/ key='slaRate'（SLA 达成率）两张卡已隐藏，见上方注释
    {
      key: 'expertAvg',
      label: '专家均分',
      value: formatOrDash(k?.expertAvg),
      decimals: 2,
      icon: 'Medal',
      color: '#F59E0B',
      // 无已评任务时后端返回 null（不臆造 0 分）
      muted: k?.expertAvg === null || k?.expertAvg === undefined,
      meta:
        k?.expertAvg === null || k?.expertAvg === undefined
          ? { dir: 'muted', text: '本批次暂无已提交评分' }
          : { dir: 'flat', text: '已提交评分的 1~5 档位算术平均' },
      link: drill.value.score,
      linkTitle: drill.value.score?.label
    },
    {
      key: 'coiLocked',
      label: 'COI 锁定任务',
      value: formatOrDash(k?.coiLocked ?? p?.coiHit),
      icon: 'Lock',
      color: '#DC2626',
      meta: { dir: 'flat', text: '命中回避，待教务处重新分配' },
      link: drill.value.coi,
      linkTitle: drill.value.coi?.label
    }
  ]
})

/** 评审完成度：已评 / 全部分段之和；分母为 0 时显示 — */
const progressRateText = computed(() => {
  const rows = progressSegments.value
  const total = rows.reduce((sum, row) => sum + row.count, 0)
  if (!total) return '—'
  const scored = rows.find((row) => row.key === 'scored')?.count || 0
  return `${Math.round((scored / total) * 100)}%`
})


/**
 * 「当前批次状态」卡 —— 数据来源
 *
 * GET /sztb/dashboard/current-batch → CurrentBatchVo（后端 2026-09-21 新增）。
 * 此前该卡无数据源、进度条曾借用 kpis.fillRate，现已改接真实字段。
 *
 * ⚠ 口径：进度用 `stageProgress`（= (stageIndex-1)/stageTotal，「流程走到第几步」），
 *   **不得**退回 fillRate（那是「册子交了几成」，语义无关，后端 VO 注释明确禁止）。
 * ⚠「当前」批次 = 非归档批次中优先 is_current 学年、再取最近创建的一个；
 *   **无候选批次时后端返回 batchId 为 null 的空对象**（不臆造），故需判空。
 */
const batchInfo = computed(() => biz.currentBatch.value?.data || {})

/** 是否拿到了真实批次（batchId 为空即无当前批次） */
const hasBatch = computed(() => batchInfo.value.batchId !== null && batchInfo.value.batchId !== undefined)

/** 批次规范名（BR-ACAD-02 口径，如「2026-2027 学年·年度评审批次」） */
const batchName = computed(() => batchInfo.value.batchName || '暂无进行中的批次')

/** 当前阶段中文名：后端只下发字典值，这里查 eval_batch_stage 字典 */
const stageLabel = computed(() => {
  if (!hasBatch.value) return '—'
  return dictLabel('eval_batch_stage', batchInfo.value.stage) || batchInfo.value.stage || '—'
})

/**
 * 阶段进度百分比（0~100）。
 * 后端给的是 0~1 且保留 2 位；无值返回 null（模板据此不出进度条、显示「—」）。
 */
const stagePercent = computed(() => {
  const raw = batchInfo.value.stageProgress
  if (raw === null || raw === undefined || raw === '') return null
  const num = Number(raw)
  return Number.isFinite(num) ? num * 100 : null
})

/**
 * 剩余天数文案。
 * 口径：距 **fillDeadline（计划填报截止）** 的自然日差 —— 2026-09-30 后端改的基准
 * （提交 e31d735），原基准 plannedLockAt 已降级为纯展示字段。
 * **未设填报截止时为 null**（不臆造 0）；已过期为**负数** → 展示为「已逾期 n 天」而不是「剩余 -3 天」。
 * ★ 这是「计划」截止日，真实闸门仍按 stage='filling' 判，手拨阶段时数字会短暂不一致（属预期）。
 */
const remainText = computed(() => {
  const days = batchInfo.value.remainDays
  if (days === null || days === undefined) return '剩余 — 天'
  return Number(days) < 0 ? `已逾期 ${Math.abs(Number(days))} 天` : `剩余 ${days} 天`
})


/**
 * 评审进度环 —— 互斥四段（★ 唯一数据源，图例与环共用，保证「图例数字 = 弧长」）
 *
 * ## 后端口径（2026-09-22 起 · dev @ 0e49041）
 * 后端已补下发 `blocked`，四个任务数**互斥且可加和**：
 *
 * | 字段 | SQL 口径（DashboardMapper） | 含义 |
 * |---|---|---|
 * | `total`    | `countAssigns`                        | 全部任务 |
 * | `scored`   | `assign_status='submitted'`           | 已评 |
 * | `pending`  | `total - scored - blocked`            | 待评（**后端已剔除锁定**） |
 * | `blocked`  | `assign_status='coi_locked'`          | 冲突锁定，不可评 |
 * | `coiAvoid` | `eval_coi_survey.declare_avoid='1'` 且已提交 | 专家主动申报回避 |
 *
 * VO 注释写明：问卷 `declare_avoid=1` 会把任务置为 `coi_locked`，
 * 因此 **`coiAvoid ⊆ blocked`**（VO 原文：「锁定一定 hit，hit 未必锁定」）。
 *
 * ## 环上的分段（本计算属性）
 * ```
 * 已评     = scored
 * 待评     = pending                 ← 后端已排除锁定，直接用
 * COI 锁定 = blocked - 主动回避       ← 扣掉主动回避那一部分，环上不重复计数
 * 主动回避 = min(coiAvoid, blocked)
 * ```
 * 四段相加恒等于 total（`blocked` 不足时以 0 兜底），中心「评审完成度」= 已评 / total。
 *
 * ## 与上一版的差别（重要）
 * 上一版后端还没下发 `blocked`，前端只能用 `min(coiAvoid, coiHit)` 近似、并从 `pending`
 * 里回扣锁定与回避 —— **那段近似已作废**。现在 `coiAvoid ⊆ blocked` 有后端代码事实
 * 背书，残余假设只剩这一条（不再是「猜交集大小」）。
 *
 * `coiHit / coiCleared / coiUnfilled` 仍是对同一批记录的独立分类（三者合计 = total），
 * **不进这个环**，另做一行 chip 展示。
 */
const progressSegments = computed(() => {
  const p = progress.value
  const total = Number(p?.total || 0)
  if (!total) return []

  const scored = Number(p?.scored || 0)
  const pending = Number(p?.pending || 0)
  const blockedRaw = Number(p?.blocked || 0)
  // 主动回避 ⊆ 锁定；夹取一次，保证四段和不超过 total
  const activeAvoid = Math.min(Number(p?.coiAvoid || 0), blockedRaw)
  const lockedOnly = Math.max(blockedRaw - activeAvoid, 0)

  return [
    { key: 'scored', label: '已评', color: '#00B42A', count: scored },
    { key: 'pending', label: '待评', color: '#155DFF', count: pending },
    { key: 'blocked', label: 'COI 锁定', color: '#F53F3E', count: lockedOnly },
    { key: 'avoid', label: '主动回避', color: '#FF7D01', count: activeAvoid }
  ]
})

/** 环内分段：由上面的互斥段换算成 SVG stroke-dasharray / dashoffset */
const donutSegments = computed(() => {
  const rows = progressSegments.value
  const total = rows.reduce((sum, row) => sum + row.count, 0)
  if (!total) return []

  let offset = 0
  return rows.map((row) => {
    const fraction = Math.min(row.count / total, 1)
    const segment = {
      key: row.key,
      color: row.color,
      dasharray: `${fraction * DONUT_CIRCUMFERENCE} ${DONUT_CIRCUMFERENCE}`,
      dashoffset: -offset * DONUT_CIRCUMFERENCE
    }
    offset += fraction
    return segment
  })
})

/** 环的图例：与 `progressSegments` 同源，故数字与弧长必然一致 */
const progressSummaryRows = computed(() => progressSegments.value)

/** 行动任务概览：全部取 kpis 字段，按期完成率走 null 口径 */
const taskRows = computed(() => {
  const k = kpi.value
  return [
    { key: 'total', label: '任务总数', value: formatOrDash(k?.taskTotal) },
    { key: 'inProgress', label: '进行中', value: formatOrDash(k?.taskInProgress) },
    { key: 'due', label: '已到期', value: formatOrDash(k?.taskDue) },
    { key: 'onTime', label: '按期完成', value: formatOrDash(k?.taskOnTime) },
    { key: 'overdue', label: '逾期未完成', value: formatOrDash(k?.taskOverdue), danger: Number(k?.taskOverdue) > 0 },
    { key: 'onTimeRate', label: '按期完成率', value: onTimeRateText() }
  ]
})

/** 三张清单摘要：同类型多条时取版本号最大的一条 */
const listCards = computed(() =>
  LIST_TYPES.map((item) => {
    const matched = summaryRows.value.filter((row) => row.listType === item.type)
    const latest = matched.length
      ? matched.reduce((prev, cur) => (String(cur.listVersion || '') > String(prev.listVersion || '') ? cur : prev))
      : null
    return {
      type: item.type,
      cls: item.cls,
      icon: item.icon,
      hint: item.hint,
      label: dictLabel('eval_list_type', item.type),
      itemCount: latest ? latest.itemCount : null,
      statusLabel: latest ? dictLabel('eval_list_status', latest.listStatus) : '',
      statusTag: latest ? dictTag('eval_list_status', latest.listStatus) : 'info'
    }
  })
)

/**
 * 清单版本：优先取 /kpis 契约下发的 listVersion（后端口径：最近锁定清单的版本），
 * 缺省时回落到三清单摘要里版本号最大的一条（无已锁定清单时两边都为 null）。
 */
const listVersion = computed(() => {
  if (kpi.value?.listVersion) return kpi.value.listVersion
  const versions = summaryRows.value.map((row) => row.listVersion).filter(Boolean)
  return versions.length ? versions.sort().pop() : null
})

/** 按值取字典标签；字典未命中时原样返回值 */
function dictLabel(type, value) {
  if (!value) return ''
  const items = dicts[type]?.value || []
  const hit = items.find((item) => String(item.value) === String(value))
  return hit ? hit.label : String(value)
}

/** 按值取字典标签样式（el-tag type） */
function dictTag(type, value) {
  const items = dicts[type]?.value || []
  const hit = items.find((item) => String(item.value) === String(value))
  return hit ? hit.elTagType : 'info'
}

/** 空值统一显示为破折号 */
function formatOrDash(value) {
  return value === null || value === undefined || value === '' ? '—' : value
}

/** 比率原值（0~1 的数字），空值给破折号；KpiCard 在 suffix 为 % 时会 ×100 */
function rateValue(rate) {
  return rate === null || rate === undefined ? '—' : Number(rate)
}

/** 比率无数据时不显示 % 后缀 */
function rateSuffix(rate) {
  return rate === null || rate === undefined ? '' : '%'
}

/** 按期完成率文案：无已到期任务时后端返回 null，此处给出明确说明而非 0% */
function onTimeRateText() {
  const rate = kpi.value?.taskOnTimeRate
  if (rate === null || rate === undefined) return '—（无已到期任务）'
  return `${(Number(rate) * 100).toFixed(0)}%`
}

/**
 * 跳转三张清单
 * ★ 2026-10-08：改走后端**动态路径** `/output/lists`（原静态 `/lists/index` 已删除）。
 *   后端 sys_menu 2338「三张清单」component=lists/index ⇒ 落点不变（views/lists/index.vue），
 *   仅路径变；该菜单只授权 100 校领导，恰好是驾驶舱的主要受众。
 *   ⚠ 别改回 `/lists/index`：静态块已删，只会命中 catch-all 404。
 *     （旧地址有 `/lists/:pathMatch(.*)*` 重定向桩兜底，但那是给外部旧书签用的，不是代码该走的路径。）
 */
function handleGoLists() {
  // 无三张清单查看权限时不给跳（模板已隐藏入口，这里再拦一道防代码直调）
  if (!drill.value.lists) return
  router.push('/output/lists')
}

/**
 * KPI 卡下钻
 *
 * `card.link` 为空 = 当前账号没有目标页权限，直接返回（卡片本身也不可点）。
 * 目标页落地后如何筛选由目标页自己决定 —— 本次不下发筛选参数，
 * 因为 `/review/tasks`、`/task`、`/output/lists` 目前都不读 `route.query`，
 * 塞参数只会变成 URL 上的死数据。
 */
function goDrill(card) {
  if (!card?.link?.path) return
  router.push(card.link.path)
}

/** 评审任务进度明细：专家去「我的评审任务」，其余角色去「任务分配」（顺序见 `assignCandidates`） */
function handleGoReview() {
  const target = drill.value.review
  if (!target) return
  router.push(target.path)
}

/** 行动任务概览 → 行动任务台账 */
function handleGoTask() {
  const target = drill.value.task
  if (!target) return
  router.push(target.path)
}

/**
 * 跳转批次管理
 * ★ 2026-10-08：批次管理已转后端动态路由（原静态 /batch、/batch/index 已删除）。
 *   真机 /getRouters 实测（office01）：评审批次菜单 path=batchMain/batch
 *   （父「学年与批次」batchMain → 子「评审批次管理」batch）⇒ 跳 /batchMain/batch。
 *   ⚠ 别写 /batch 或 /batch/index：静态块删除后裸 /batch 只会挂上空 Layout（dynamicRoutes
 *     里那条 /batch 父级只承载 review-progress/:id 下钻页，无默认子路由）。
 *
 * ★ 2026-10-08：加**角色 / 权限守卫**。按钮本身已用 `canManageBatch` 隐藏，
 *   这里再拦一道是防「代码路径直接调用」（如未来别处复用它）时把只读角色送进管理页。
 */
function handleGoBatch() {
  if (!canManageBatch.value) return
  router.push('/batchMain/batch')
}

// ★ 学年切换不在这里监听：顶栏切换器切换后会经 /redirect 重挂当前路由，
//   本组件会重新走一遍 reload()（store 里已换好 yearId，拦截器自动带上）。
reload()
</script>

<style lang="scss" scoped>
/* 两列骨架 */
.cockpit-body {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}

.cockpit-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0px;
}

.cockpit-col-main {
  flex: 1;
}

.cockpit-col-side {
  flex: 0 0 30%;
}

/* KPI 六宫格 */
.kpi-grid {
  display: grid;
  /* 隐藏「红线预警」「SLA 达成率」后由 6 张卡变 4 张：3 列会剩一格空洞，
     故改 2×2。行高 (320-14)/2 = 153px，与原先 3 列 2 行时一致，插画不受影响。 */
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
  /* 原 300px：行高 (300-14)/2=143px 容不下放大后的插画（100 + 上下内边距 40 = 140，几乎顶格）
     提到 320px → 行高 153px，插画四周留出呼吸位 */
  height: 320px;
  // 增加：KPI卡片垂直居中
  align-items: center;
}

.cockpit-card {
  // 卡片外壳（渐变底 / 描边 / 阴影 / 圆角 / 20px 内边距）由全局 .page-card 提供；
  // 原固定 height:300px 放宽为 min-height，以容纳 v2 卡头且避免内容被挤压
  min-height: 320px;
  // 卡片内部元素纵向排布
  display: flex;
  flex-direction: column;
  margin-bottom: 0px;
}


.kpi-note,
.card-note {
  margin: 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--mju-text-secondary, #6b7280);

  code {
    padding: 0 4px;
    border-radius: 3px;
    background: rgba(43, 91, 255, 0.08);
    color: var(--mju-primary, #2b5bff);
  }
}

.kpi-note {
  margin-top: -2px;
}

/* 卡片外壳 */
// .cockpit-card {
//   height: 300px;
//   padding: 16px 18px;
//   background: var(--mju-card-bg, #fff);
//   border: 1px solid var(--mju-card-border, #e8eef7);
//   border-radius: 10px;
// }

.card-foot {
  margin-top: 10px;
}

/* 评审进度环（对齐设计稿：环外径≈200px / 线宽≈18px / 图例在右） */
.donut-row {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 40px;
  padding: 8px 0 4px;

  /* 可下钻态（2026-10-26）：环 + 图例整块当热区。
     无 sztb:assign:query / sztb:assign:list 时不加该类，图例保持只读。 */
  &.is-drill {
    cursor: pointer;

    &:hover {
      .legend-label {
        color: var(--el-color-primary);
      }
    }
  }
}

.donut {
  position: relative;
  flex: none;
  width: 168px;
  height: 168px;
}

.donut-svg {
  width: 100%;
  height: 100%;
}

.donut-track,
.donut-arc {
  fill: none;
  stroke-width: 11;
  transform: rotate(-90deg);
  transform-origin: 60px 60px;
}

/* 弧端头做圆角，小分段不会被压成一个方块 */
.donut-arc {
  stroke-linecap: round;
}

.donut-track {
  stroke: var(--mju-border, #e5e7eb);
  opacity: 0.45;
}

.donut-center {
  position: absolute;
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
}

.donut-center-label {
  font-size: 12px;
  color: var(--mju-text-secondary, #6b7280);
}

.donut-center-value {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.15;
  color: var(--mju-text-primary, #1f2937);
}

/* 图例：固定宽度，让四个数字纵向对齐 */
.donut-legend {
  flex: none;
  width: 132px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 0;
  font-size: 13px;
}

.legend-dot {
  flex: none;
  width: 10px;
  height: 10px;
  border-radius: 50%;
}

.legend-label {
  flex: 1;
  white-space: nowrap;
  color: var(--mju-text-secondary, #6b7280);
}

.legend-value {
  font-variant-numeric: tabular-nums;
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
}

/* 三张清单摘要
   版式对齐设计稿：左侧圆角图标块 + 右侧「大数字 / 清单名 / 加权分口径」三行 + 行尾箭头。
   三类清单的底色 / 图标色 / 数字色同源，统一由 --row-color 派生，避免写三遍。 */
.list-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 11px 14px;
  margin-bottom: 10px;
  border: 1px solid;
  border-radius: 10px;
  transition: transform 0.2s, box-shadow 0.2s;

  /* 可下钻态（2026-10-26）：只有拥有 sztb:list:list 才加 .is-drill。
     没有权限就别给指针手型和上浮 —— 点了不动比不给入口更像坏掉。 */
  &.is-drill {
    cursor: pointer;
  }

  /* 覆盖全局 .cat-bg-* 的纯色底：设计稿是「左浓右淡」渐变（scoped 选择器多两个类，无需 !important） */
  &.cat-bg-focus {
    --row-color: var(--mju-cat-focus, #0a57f0);
    --row-icon-bg: rgba(10, 87, 240, 0.12);
    background: linear-gradient(90deg, rgba(10, 87, 240, 0.11), rgba(10, 87, 240, 0.03));
  }

  &.cat-bg-upgrade {
    --row-color: var(--mju-cat-upgrade, #00b42a);
    --row-icon-bg: rgba(0, 180, 42, 0.14);
    background: linear-gradient(90deg, rgba(0, 180, 42, 0.11), rgba(0, 180, 42, 0.03));
  }

  &.cat-bg-adjust {
    --row-color: var(--mju-cat-adjust, #f53f3f);
    --row-icon-bg: rgba(245, 63, 63, 0.12);
    background: linear-gradient(90deg, rgba(245, 63, 63, 0.11), rgba(245, 63, 63, 0.03));
  }

  &.is-drill:hover {
    transform: translateY(-2px);
    box-shadow: var(--mju-shadow-hover, 0 4px 12px rgba(0, 0, 0, 0.08));
  }

  &:last-of-type {
    margin-bottom: 0;
  }

  /* 行首图标块（设计稿：浅同色底 + 同色图标） */
  .list-icon {
    flex: none;
    display: grid;
    place-items: center;
    width: 44px;
    height: 40px;
    border-radius: 11px;
    color: var(--row-color, #2b5bff);
    background: var(--row-icon-bg, rgba(43, 91, 255, 0.12));
    transition: background 0.2s;
  }

  .list-text {
    flex: 1;
    min-width: 0;
  }

  /* 数字提到最上行、放大并与清单同色 */
  .list-num {
    font-size: 26px;
    font-weight: 700;
    line-height: 1.15;
    letter-spacing: -0.5px;
    font-variant-numeric: tabular-nums;
    color: var(--row-color, #1f2937);
  }

  .list-label {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 6px;
    margin-top: 1px;
    font-size: 14px;
    font-weight: 600;
    color: var(--mju-text-primary, #1f2937);
  }

  .list-hint {
    margin-top: 2px;
    font-size: 12px;
    color: var(--mju-text-secondary, #6b7280);
  }

  .list-arrow {
    flex: none;
    font-size: 16px;
    color: var(--mju-text-muted, #b9c2d0);
  }
}

/* 底部「查看完整三张清单」入口（设计稿是文字链接 + 箭头，不用按钮外壳） */
.list-foot-link {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  font-size: 14px;
  color: var(--mju-cat-focus, #0a57f0);
  cursor: pointer;

  &:hover {
    text-decoration: underline;
  }
}

/* 行动任务概览 */
.task-list {
  width: 60%;
  margin: 10px auto;
  padding: 0;
  list-style: none;
}

.task-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 0;
  font-size: 13px;
  border-bottom: 1px dashed var(--mju-card-border, #e8eef7);

  &:last-child {
    border-bottom: none;
  }

  /* 可下钻态（2026-10-26）：整行热区 + hover 变色。
     `drill.task` 为空（无 sztb:task:list）时不加该类，保持纯展示、不出指针手型。 */
  &.is-drill {
    cursor: pointer;
    border-radius: 4px;
    padding-left: 6px;
    padding-right: 6px;
    margin: 0 -6px;
    transition: background-color 0.15s ease, color 0.15s ease;

    &:hover {
      background-color: var(--el-color-primary-light-9);

      .task-label {
        color: var(--el-color-primary);
      }
    }
  }
}

.task-label {
  color: var(--mju-text-secondary, #6b7280);
}

.task-value {
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);

  &.is-danger {
    color: #dc2626;
  }
}

/* 数据来源说明条 */
.cockpit-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 16px;
  padding: 12px 16px;
  border-left: 4px solid #f59e0b;
  border-radius: 4px;
  background: #fffbeb;
  font-size: 12px;
  color: #92400e;
}

.banner-text {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  line-height: 1.6;
}

.banner-right {
  font-weight: 600;
}

/* 窄屏退化：右列落到下方，KPI 网格依次降为一列 */
@media (max-width: 1400px) {
  .kpi-grid {
    /* 基础样式已是两列（见上），此处不再重复列数，只放开固定高度：
       窄屏下卡片文字会折行，按 320px 锁死会把行高压到比内容还矮
       → 由内容撑开；插画同步收一档 */
    height: auto;
    --kpi-art-size: 84px;
  }
}

@media (max-width: 1200px) {
  .cockpit-body {
    flex-direction: column;
  }

  .cockpit-col-side {
    flex: 1 1 auto;
    width: 100%;
  }
}

@media (max-width: 768px) {
  .kpi-grid {
    grid-template-columns: minmax(0, 1fr);
    --kpi-art-size: 72px;
  }

  .donut-row {
    flex-direction: column;
  }

}

// 当前批次卡片样式
.batch-card {
  .batch-content {
    flex: 1;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
  }

  .batch-name {
    font-size: 22px;
    font-weight: 600;
    color: var(--mju-text-primary);
    margin-bottom: 12px;
  }

  .batch-meta {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 16px;
  }

  .stage-tag {
    background: #fff2e8;
    color: #ff7d37;
    padding: 4px 10px;
    border-radius: 8px;
    font-size: 14px;

    /* 无当前批次时的空态：去彩色，避免被误读成有效阶段 */
    &.is-empty {
      background: #f1f5f9;
      color: var(--mju-text-secondary, #6b7280);
    }
  }

  .time-tip {
    display: flex;
    align-items: center;
    gap: 4px;
    color: var(--mju-text-secondary);
    font-size: 14px;
  }

  .progress-wrap {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 12px;

    /* el-progress 默认不撑满，这里让它占满剩余宽度 */
    :deep(.el-progress) {
      flex: 1;
      min-width: 0;
    }
  }

  /* 进度无数据时的占位轨道：与 el-progress 的轨道视觉一致 */
  .progress-empty {
    flex: 1;
    min-width: 0;
    height: 10px;
    border-radius: 5px;
    background: var(--el-border-color-lighter, #ebeef5);
  }

  .percent-text {
    flex: none;
    font-size: 18px;
    color: var(--mju-text-primary);
  }

  .stage-desc {
    color: var(--mju-text-secondary);
    font-size: 13px;
  }
}
</style>
