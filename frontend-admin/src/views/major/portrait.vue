<!--
  专业画像总览（对应 v2 MVP P04 `ProfileOverview.vue`）

  数据源（接口优先）：
    · 专业档案   GET /sztb/org/major/{majorId}          → res.data
    · 快照（最新）GET /sztb/snapshot/list?majorId=xxx    → res.data.rows[0]（最新在前）
    · 决策单任务 GET /sztb/output/task/list?majorId=xxx  → res.data.rows
    · 审定结论   GET /sztb/verdict/list?majorId=xxx      → res.data.rows[0]

  五张子页（产业图/岗位图/招生图/就业图/能力表）现状：
    · 产业图 / 岗位图 —— ★ 2026-11-01 起卡片改跳**独立的图谱填报页**
      `/atlas/industry`（views/major/atlasIndustry.vue）与 `/atlas/post`（views/major/atlasPost.vue）。
      这两页是纯手动录入草稿（后端保存接口未出，写本机 localStorage），
      旧的填报子页 views/major/industry.vue / post.vue 仍在路由上，只是不再从这里进入。
    · 能力表 —— 后端模块 04（fill 包）接口已落地，页面已对接真实接口；
    · 招生图 / 就业图 —— 后端 fill 包**没有**对应 Controller，页面仍是空态骨架。
  卡片插画素材放在 `src/assets/profile-btn/`，由 `components/Mju/profileArt.js` 按 tab 映射；
  缺素材时自动回落到「圆形图标底」，不会出现裂图。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">{{ headTitle }}</h2>
      </div>
      <p class="mju-head-sub">
        <template v-if="snapshot">  快照版本 {{ snapshot.snapshotVersion || '—' }} · 定格时间 {{ formatDate(snapshot.frozenAt)
          }}</template>
        <template v-else-if="majorId"> · 暂无快照</template>
      </p>
    </div>

    <data-fallback-alert :show="degraded" title="专业画像接口未返回数据" />

    <!-- 五张子页入口（等宽一行） -->
    <div class="component-row">
      <div v-for="card in componentCards" :key="card.tab" class="component-card" @click="goTab(card.tab)">
        <div class="cc-art">
          <img v-if="card.art" :src="card.art" :alt="card.title" />
          <div v-else class="cc-icon">
            <el-icon :size="26">
              <component :is="card.icon" />
            </el-icon>
          </div>
        </div>
        <div class="cc-title">{{ card.title }}</div>
        <div class="cc-meta">{{ card.meta }}</div>
      </div>
    </div>

    <!-- 决策单任务 -->
    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon">
          <el-icon>
            <Tickets />
          </el-icon>
        </span>
        <h3 class="card-title">决策单任务</h3>
        <div class="card-head-extra">
          <el-button link type="primary" @click="goDecision">查看完整决策单 →</el-button>
        </div>
      </div>
      <el-table v-loading="loading" :data="tasks" stripe size="small" max-height="240"
        :empty-text="majorId ? '该专业暂无行动任务' : '未指定专业'">
        <el-table-column prop="taskTitle" label="任务" min-width="220" show-overflow-tooltip>
          <template #default="{ row }">{{ row.taskTitle || row.title || '—' }}</template>
        </el-table-column>
        <el-table-column label="类别" width="110">
          <template #default="{ row }">
            <el-tag :type="dictTagType('eval_task_category', row.taskCategory)" size="small">
              {{ dictLabel('eval_task_category', row.taskCategory) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <el-tag :type="dictTagType('eval_task_status', row.taskStatus)" size="small">
              {{ dictLabel('eval_task_status', row.taskStatus) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="进度" min-width="160">
          <template #default="{ row }">
            <el-progress :percentage="Number(row.progress || 0)" :stroke-width="6" />
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- 审定结论 -->
    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon">
          <el-icon>
            <Stamp />
          </el-icon>
        </span>
        <h3 class="card-title">审定结论</h3>
        <div class="card-head-extra">
          <el-tag v-if="verdict?.yearName" size="small" type="info" effect="plain">{{ verdict.yearName }}</el-tag>
        </div>
      </div>
      <div v-if="verdict" class="verdict-body">
        <div class="verdict-main">
          <el-tag :type="dictTagType('eval_verdict_category', verdict.finalCategory)" size="large">
            {{ dictLabel('eval_verdict_category', verdict.finalCategory) }}
          </el-tag>
          <span class="score">
            加权分：<strong>{{ formatNumber(verdict.weightedScore, 2) }}</strong>
          </span>
          <span class="score is-sub">
            规则分：{{ formatNumber(verdict.ruleLevel, 2) }} · 专家均分：{{ formatNumber(verdict.expertAvgLevel, 2) }}
          </span>
        </div>
        <div class="verdict-note">
          <template v-if="verdict.prevCategory">
            上学年类别：{{ dictLabel('eval_verdict_category', verdict.prevCategory) }} →
            本学年：{{ dictLabel('eval_verdict_category', verdict.finalCategory) }}
          </template>
          <template v-else>无上学年类别记录（首次参评）。</template>
        </div>
      </div>
      <empty-state v-else text="尚无审定结论" sub="该专业在当前批次还没有审定记录" />
    </div>
  </div>
</template>

<script setup name="MajorPortrait">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  Tickets,
  Stamp,
  Share,
  User,
  TrendCharts,
  Briefcase,
  Aim,
  Printer
} from '@element-plus/icons-vue'
import { useSztbDict } from '@/utils/sztbDict'
import EmptyState from '@/components/Mju/EmptyState.vue'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { profileArt } from '@/components/Mju/profileArt'
import { getMajor } from '@/api/sztb/org/major'
import { listSnapshot } from '@/api/sztb/snapshot/snapshot'
import { listVerdict } from '@/api/sztb/snapshot/verdict'
import { listDecisionTask } from '@/api/sztb/output/decisionTask'
import { resolveMyMajorId } from '@/utils/myMajor'
import { atlasLocation, isAtlasTab } from '@/views/major/atlas/atlasRoute'

const route = useRoute()
const router = useRouter()

const dicts = useSztbDict('eval_task_category', 'eval_task_status', 'eval_verdict_category')

const loading = ref(false)
/** 无参进入时正在解析「我的专业」——页头据此显示「加载中…」，而不是先闪一下「未指定」 */
const resolving = ref(false)
const degraded = ref(false)
const major = ref(null)
const snapshot = ref(null)
const tasks = ref([])
const verdict = ref(null)

/** 无参进入后解析出的本专业ID（`utils/myMajor.js`）；地址 replace 后仍保留，抵掉 watch 的时序问题 */
const myMajorId = ref('')

/**
 * 路由里带的专业ID：有参路径 `/profile/:majorId`，也认 `?majorId=`
 *
 * ⚠ 只认 params 会让「无参从菜单进来」永远空 —— 见下方 `ensureMajorId()`。
 */
const routeMajorId = computed(() => {
  const p = route.params.majorId
  const q = route.query.majorId
  return p ? String(p) : q ? String(q) : ''
})
/** 本页实际使用的专业ID：地址带的优先，其次是无参进入后认领的「本专业」 */
const majorId = computed(() => routeMajorId.value || myMajorId.value)
const majorName = computed(() => major.value?.majorName || '')

/**
 * 页头标题
 *
 * ★ 不写成 `majorName || '加载中…'`：专业名只来自 `getMajor`，取数失败（如角色缺
 *   `sztb:major:query`）时会**永远**停在「加载中…」，看起来像卡死。
 *   只有「确实在加载」时才写加载中，否则老老实实不给名字。
 */
const headTitle = computed(() => {
  if (majorName.value) return `专业画像总览 · ${majorName.value}`
  if (resolving.value || loading.value) return '专业画像总览 · 加载中…'
  return '专业画像总览'
})
const headSub = computed(() => (majorId.value ? `专业 #${majorId.value}` : '未指定专业'))

/**
 * 子页入口。
 * `art` = 卡片插画地址（`src/assets/profile-btn/`，按 tab 映射；缺素材时为空串 → 模板回落图标位）。
 * `meta` 一律留空：产业图 / 岗位图 跳独立录入页（`/atlas/*`），能力表已对接模块 04（fill）真实接口，
 * 招生图 / 就业图后端暂无接口（页面走空态）—— 不写「待接入」之类的文案承诺。
 * 「四图一表」= 填报完成后的只读映射图版式（GET /sztb/fill/submission/chart/{id}），
 * 与左边五张**填报/编辑**子页不是一回事 —— 它是给汇报/打印用的输出视图。
 */
const componentCards = computed(() => [
  { tab: 'industry', title: '产业图', icon: Share, art: profileArt('industry'), meta: '' },
  { tab: 'post', title: '岗位图', icon: User, art: profileArt('post'), meta: '' },
  { tab: 'enrollment', title: '招生图', icon: TrendCharts, art: profileArt('enrollment'), meta: '' },
  { tab: 'employment', title: '就业图', icon: Briefcase, art: profileArt('employment'), meta: '' },
  { tab: 'capability', title: '能力表', icon: Aim, art: profileArt('capability'), meta: '' },
  { tab: 'charts', title: '四图一表', icon: Printer, art: profileArt('charts'), meta: '' }
])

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

/**
 * 打开四图子页。
 *
 * ⚠ 不能无脑拼 `${majorId.value}`：菜单直接进 `/profile` 时 majorId 为空，
 * 会拼出 `/profile//industry` —— 路径中间的空段匹配不上 `:majorId`（`[^/]+?` 吃不下空串），
 * 整条路径落进 catch-all `/:pathMatch(.*)*`，**五张子页卡片全部变 404**。
 *
 * 无参时改走 router 里已经备好的无参路由（`/profile/industry` 等，name 后缀 Legacy，
 * 注释写着「兼容 v2 MVP 的无参路径」）：子页拿到空 majorId 时会**按本专业取数**
 * （专业负责人即默认本专业），不会再 404。有参时行为完全不变。
 *
 * ★ 2026-09-30 起，无参进入本页会先由 `ensureMajorId()` 认领本专业并把地址改写成带参形式，
 *   所以正常路径下走到这里 `majorId` 必非空；下面的判空保留为兜底（解析不出专业的角色）。
 *
 * ★ 2026-10-09：把进来的**批次上下文**（`query.submissionId`）原样透传给子页。
 *   本页自己不持有册子（只有 majorId），所以只做「接力」——从工作台 / 学院初审带进来的
 *   submissionId 不能在画像这一跳丢掉，否则子页又会退回「自己猜一份」。
 */
function goTab(tab) {
  const id = majorId.value
  const sid = route.query.submissionId

  // ★ 2026-11-01：产业图 / 岗位图 改跳**独立的图谱填报页**（/atlas/industry、/atlas/post），
  //   不再走 /profile/:majorId/{industry|post}（那是旧的填报子页 views/major/industry.vue / post.vue）。
  //   这两个页面按「册子 × 图」存后端 `fill_chart_sheet`（JSON 整表 + 乐观锁），
  //   **必须把册子上下文一起带过去**：只给 majorId 时目标页会自己按「该专业最近一份」重挑，
  //   多批次时经常挑错那一份 —— 所以这里照旧把 query.submissionId 接力下去。
  if (isAtlasTab(tab)) {
    router.push(atlasLocation(tab, { majorId: id, submissionId: sid }))
    return
  }

  const query = sid != null && sid !== '' ? { submissionId: sid } : {}
  router.push(id ? { path: `/profile/${id}/${tab}`, query } : { path: `/profile/${tab}`, query })
}
function goDecision() {
  router.push({ path: '/decision', query: { majorId: majorId.value } })
}

/** 正在取数的专业ID —— 地址被改写成带参形式后 watch 会再触发一次，用它挡掉重复请求 */
let inflightId = ''

/**
 * 无参进入时「认领本专业」
 *
 * `/profile` 是菜单里的无参路由（专业负责人点顶栏「专业画像」就是它），页面本身拿不到
 * majorId；而系统是知道他的专业的（绑定关系在 `sys_user_ext.major_id`，见 `utils/myMajor.js`）。
 * 解析到就把地址换成带参形式 `/profile/1` —— 刷新、复制链接、以及五张子页的跳转都不再丢参数。
 *
 * 解析不出（校领导 / 学院管理员等未绑定专业的角色）返回空串，页面走「未指定专业」空态，
 * 不臆造一个专业出来。
 *
 * @returns {Promise<string>} 可用的专业ID；无则空串
 */
async function ensureMajorId() {
  if (routeMajorId.value) return routeMajorId.value
  resolving.value = true
  try {
    const mine = await resolveMyMajorId()
    if (mine == null) return ''
    myMajorId.value = String(mine)
    // ★ 2026-10-09：改写地址时必须保留 query —— 用字符串形式 `router.replace('/profile/1')`
    //   会把 `?submissionId=` 整条丢掉，子页随即失去「哪一份册子」的上下文。
    router.replace({ path: `/profile/${mine}`, query: route.query })
    return myMajorId.value
  } finally {
    resolving.value = false
  }
}

async function loadAll() {
  const id = await ensureMajorId()

  // 没有专业可展示：清空既有数据，由模板上的空态提示解释怎么进
  if (!id) {
    major.value = null
    snapshot.value = null
    tasks.value = []
    verdict.value = null
    degraded.value = false
    inflightId = ''
    return
  }

  // 同一专业已经取过 / 正在取 → 不重复打接口
  if (inflightId === id) return
  inflightId = id

  loading.value = true
  let anyFailed = false
  try {
    try {
      const res = await getMajor(id)
      major.value = res.data || null
    } catch (e) {
      major.value = null
      anyFailed = true
    }

    try {
      const res = await listSnapshot({ majorId: id, pageNum: 1, pageSize: 1 })
      snapshot.value = res.data?.rows?.[0] || null
    } catch (e) {
      snapshot.value = null
      anyFailed = true
    }

    try {
      const res = await listDecisionTask({ majorId: id, pageNum: 1, pageSize: 100 })
      tasks.value = res.data?.rows || []
    } catch (e) {
      tasks.value = []
      anyFailed = true
    }

    try {
      const res = await listVerdict({ majorId: id, pageNum: 1, pageSize: 1 })
      verdict.value = res.data?.rows?.[0] || null
    } catch (e) {
      verdict.value = null
      anyFailed = true
    }

    degraded.value = anyFailed
  } finally {
    loading.value = false
  }
}

// ★ 监听的是「地址里的专业」而不是合并后的 majorId：无参 → 带参的替换由 watch 再触发一次
//   loadAll 完成取数（此时 myMajorId 已就位，即使组件因路由记录切换被重建也不会空）。
watch(routeMajorId, loadAll, { immediate: true })
</script>

<style lang="scss" scoped>
.head-crumb {
  margin-bottom: 12px;
}

.tip {
  margin-bottom: 14px;
}

.component-row {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.component-card {
  flex: 1 1 0;
  min-width: 150px;
  background: linear-gradient(180deg, var(--mju-card-bg-start), var(--mju-card-bg-end));
  border: 1px solid var(--mju-card-edge);
  border-radius: var(--mju-radius-card);
  box-shadow: var(--mju-card-shadow);
  padding: 16px 12px;
  text-align: center;
  cursor: pointer;
  transition: box-shadow 0.2s, transform 0.2s;

  &:hover {
    transform: translateY(-2px);
    box-shadow: var(--mju-card-shadow-hover);
  }
}

/* 插画位：固定高度，保证「有插画 / 无插画（回落圆形图标）」两种情况下正文起始线一致 */
.cc-art {
  height: var(--profile-art-size, 76px);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 8px;

  /* 素材是 250×250 正方形、带透明通道（等距插画）；
     用 object-fit: contain 保证以后换成非正方形素材也不变形。
     ★ 要整体调大小只改 --profile-art-size 一个值即可（CSS 变量可继承，
       父级或断点里覆写都能生效，不会被 scoped 挡住）。 */
  img {
    display: block;
    width: var(--profile-art-size, 76px);
    height: var(--profile-art-size, 76px);
    object-fit: contain;
    transition: transform 0.2s;
  }
}

/* 卡片悬停时让插画轻微放大，与卡片上浮动效呼应 */
.component-card:hover .cc-art img {
  transform: scale(1.06);
}

.cc-icon {
  width: 52px;
  height: 52px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--mju-primary);
  background: linear-gradient(135deg, rgba(10, 87, 240, 0.1), rgba(10, 87, 240, 0.03));
}

.cc-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--mju-text-primary);
  margin-bottom: 4px;
}

.cc-meta {
  font-size: 12px;
  color: var(--mju-text-muted);
  line-height: 1.5;
}

.verdict-body {
  padding-top: 2px;
}

.verdict-main {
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

.verdict-note {
  margin-top: 10px;
  font-size: 13px;
  color: var(--mju-text-muted);
}
</style>
