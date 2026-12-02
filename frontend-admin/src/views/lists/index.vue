<!-- 三张清单
     本页为只读总览（校领导 / 教务处看板）。

     ★ 2026-11-01 口径修正：改为「按批次」查看，批次是本页唯一导航维度。
       旧实现按「listType 各取最新一张」拼成一套，三张卡片的版本号与锁定时间各不相同——
       因为它们来自三个不同批次，页面却当成一套展示；更糟的是会把同一专业在不同年份的
       相反结论并排摆出（软件工程同时出现在「重点强化 v20261010」与「限制撤销 v20261013」）。

     正确口径（对齐设计稿 open-questions-v1 Q-22「以 batch_id 为准」）：
       · 一次审定产出一个批次的一套清单，同批次三张共用同一个 listVersion
         （generate 里 `now` 只取一次，版本号 = v + 生成日）
       · 学年只作范围过滤（listOutThreeList 标了 yearScope，拦截器注入 yearId）
       · 缺哪张就显示「本批次未生成」，绝不跨批次借一张来凑

     生成 / 锁定 / 报送登记属于写操作，请在「清单管理」页完成。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">三张清单</h2>
      </div>
      <p class="mju-head-sub">
        学年 {{ yearStore.yearLabel }} · 按批次查看：一个批次产出一套清单，同批次三张版本号应当一致
      </p>
    </div>

    <!-- 批次选择：本页导航维度。选项取自「当前学年已有清单的批次」，最新生成的排最前 -->
    <el-form inline class="page-card filter-card">
      <el-form-item label="批次">
        <el-select
          v-model="selectedBatchId"
          placeholder="选择批次"
          filterable
          style="width: 340px"
          :loading="loading"
          @change="handleBatchChange"
        >
          <el-option v-for="opt in batchChoices" :key="opt.batchId" :label="opt.label" :value="opt.batchId" />
        </el-select>
      </el-form-item>
      <el-form-item label="清单版本">
        <el-tag v-if="!versionMismatch" size="small" type="primary">{{ formatOrDash(listVersion) }}</el-tag>
        <el-tooltip
          v-else
          content="同一批次的三张清单版本号本应完全一致（generate 只取一次生成日）。出现多个版本说明数据异常，请联系管理员核对。"
          placement="top"
        >
          <el-tag size="small" type="warning">版本不一致：{{ versionSet.join(' / ') }}</el-tag>
        </el-tooltip>
      </el-form-item>
      <el-form-item label="条目合计">
        <span class="filter-strong">{{ totalItems }} 个</span>
      </el-form-item>
      <el-form-item v-if="truncated">
        <el-tag size="small" type="warning">清单超过 {{ PAGE_SIZE }} 张，仅展示最近部分</el-tag>
      </el-form-item>
    </el-form>

    <!-- 降级提示：按真实原因分流（超时 / 无权限 / 未生成 / 其它失败），不再一律甩「请检查权限」 -->
    <DataFallbackAlert
      v-if="fallbackAlert"
      :show="true"
      :type="fallbackAlert.type"
      :title="fallbackAlert.title"
      :description="fallbackAlert.description"
    >
      <el-button
        v-if="fallbackAlert.retryable"
        type="primary"
        plain
        size="small"
        :loading="loading"
        @click="load"
      >
        重新加载
      </el-button>
    </DataFallbackAlert>

    <!-- 清单状态总览 -->
    <div v-if="hasList" class="page-card status-bar">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><DataLine /></el-icon></span>
        <span class="card-title">清单状态</span>
        <div class="card-head-extra"></div>
      </div>
      <div v-for="card in cards" :key="card.type" class="status-item">
        <span class="si-name">{{ card.label }}</span>
        <el-tag size="small" :type="card.statusTag">{{ card.statusLabel || '—' }}</el-tag>
        <span class="si-meta">
          版本 {{ formatOrDash(card.version) }} · 条目 {{ card.itemCount }}
          <template v-if="card.lockedAt"> · 锁定于 {{ card.lockedAt }}</template>
          <template v-if="card.reported"> · <span class="reported">已报送</span></template>
        </span>
      </div>
      <p v-if="watermarkText" class="watermark">报送水印：{{ watermarkText }}</p>
    </div>

    <!-- 三张清单正文：每类型一张，条目来自 {listId} 详情接口 -->
    <el-row :gutter="16" v-loading="loading">
      <el-col v-for="card in cards" :key="card.type" :span="8">
        <div class="page-card list-card">
          <div class="card-accent" :style="{ background: card.color }"></div>
          <h3 class="card-title">
            {{ card.label }}
            <el-tag v-if="card.statusLabel" size="small" :type="card.statusTag">{{ card.statusLabel }}</el-tag>
          </h3>
          <p class="card-sub">
            条目 {{ card.itemCount }} 个 · 版本 {{ formatOrDash(card.version) }}
            <template v-if="card.generatedAt">· 生成于 {{ card.generatedAt }}</template>
          </p>

          <el-table
            v-if="card.items.length"
            :data="card.items"
            size="small"
            border
            class="mju-table"
            @row-click="handleOpenItem"
          >
            <el-table-column label="排名" prop="rankNo" width="56" align="center" />
            <el-table-column label="专业" :show-overflow-tooltip="true">
              <template #default="scope">
                <span>{{ scope.row.majorName || scope.row.majorId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="加权分" width="76" align="center">
              <template #default="scope">{{ formatScore(scope.row.score) }}</template>
            </el-table-column>
            <el-table-column label="审定类别" width="100" align="center">
              <template #default="scope">
                <el-tag size="small" :type="dictTag('eval_verdict_category', scope.row.category)">
                  {{ dictLabel('eval_verdict_category', scope.row.category) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="62" align="center">
              <template #default="scope">
                <el-button link type="primary" @click.stop="handleOpenItem(scope.row)">详情</el-button>
              </template>
            </el-table-column>
          </el-table>

          <!-- 空态分两种：本批次压根没生成这张清单 vs 生成了但条目为空 -->
          <EmptyState v-else :text="card.emptyText" :sub="card.emptySub" />

          <div class="card-foot">
            <el-button type="primary" plain size="small" :disabled="!card.items.length" @click="exportCard(card)">
              导出 CSV（本地）
            </el-button>
            <span class="foot-hint">正式报送需在「清单管理」登记导出附件</span>
          </div>
        </div>
      </el-col>
    </el-row>

    <el-button type="primary" link style="margin-top: 12px" @click="handleGoManage">
      前往清单管理（生成 / 锁定 / 报送登记）→
    </el-button>

    <!-- 条目详情：字段取自 OutThreeListItemVo -->
    <el-dialog v-model="itemOpen" :title="`清单条目详情 · ${dictLabel('eval_verdict_category', currentItem.category)}`" width="720px" append-to-body>
      <el-descriptions :column="2" border size="small">
        <el-descriptions-item label="排名">{{ formatOrDash(currentItem.rankNo) }}</el-descriptions-item>
        <el-descriptions-item label="专业">{{ formatOrDash(currentItem.majorName || currentItem.majorId) }}</el-descriptions-item>
        <el-descriptions-item label="学院">{{ formatOrDash(currentItem.collegeName || currentItem.collegeId) }}</el-descriptions-item>
        <el-descriptions-item label="加权分">{{ formatScore(currentItem.score) }}</el-descriptions-item>
        <el-descriptions-item label="审定类别">
          <el-tag size="small" :type="dictTag('eval_verdict_category', currentItem.category)">
            {{ dictLabel('eval_verdict_category', currentItem.category) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="关联决策单">{{ formatOrDash(currentItem.decisionOrderId) }}</el-descriptions-item>
        <el-descriptions-item label="建设/升级方向" :span="2">
          {{ formatOrDash(currentItem.direction) }}
        </el-descriptions-item>
        <el-descriptions-item label="拟支持措施" :span="2">
          {{ formatOrDash(currentItem.supportMeasure) }}
        </el-descriptions-item>
        <el-descriptions-item label="处置方式与依据" :span="2">
          {{ formatOrDash(currentItem.disposalType) }}
        </el-descriptions-item>
        <el-descriptions-item label="暂停招生年份" :span="2">
          {{ formatOrDash(currentItem.pauseEnrollYear) }}
        </el-descriptions-item>
        <el-descriptions-item label="入清单理由" :span="2">
          {{ formatOrDash(currentItem.reason) }}
        </el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <el-button @click="itemOpen = false">关 闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ThreeLists">
import { computed, onMounted, ref } from 'vue'
import { DataLine } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import EmptyState from '@/components/Mju/EmptyState.vue'
import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { listOutThreeList, getOutThreeList } from '@/api/sztb/output/outThreeList'
import { useSztbDict } from '@/utils/sztbDict'
import useYearStore from '@/store/modules/year'

const router = useRouter()
const yearStore = useYearStore()
const dicts = useSztbDict('eval_list_type', 'eval_list_status', 'eval_verdict_category')

/**
 * 三张清单类型：值域与 dict eval_list_type 一致（key_build / upgrade / restrict）
 * 颜色与条目数来源无关，仅用于卡片左侧色条
 */
const LIST_TYPES = [
  { type: 'key_build', color: '#2B5BFF', emptyText: '本批次未生成重点强化清单' },
  { type: 'upgrade', color: '#16A34A', emptyText: '本批次未生成升级培育清单' },
  { type: 'restrict', color: '#DC2626', emptyText: '本批次未生成限制撤销清单' }
]

/** 单次拉取的清单头上限：够覆盖一学年的批次数；超出时页面会提示被截断 */
const PAGE_SIZE = 200

const loading = ref(false)

/**
 * 降级原因（null = 正常）。
 *
 * ★ 2026-10-05 重构：原先是一个布尔 `degraded`，把「请求超时」和「成功但 0 条」并成同一个
 *   开关，配一句写死的「请确认当前账号具备 sztb:list:list 与 sztb:list:query 权限」——
 *   于是跨网库一超时就告诉用户「你没权限」，属误报。
 *   现在按真实原因分流：timeout / forbidden / empty / error，各自给不同文案与操作。
 *   `kind` 取值见 classifyError()。
 */
const fallback = ref(null)
const itemOpen = ref(false)
const currentItem = ref({})

/** 原始数据：每类型一条 { meta, list, items }，标签类展示交给 computed，字典晚到时也能刷新 */
const rawCards = ref(LIST_TYPES.map((meta) => ({ meta, list: null, items: [] })))

/* ==================== 批次维度（2026-11-01 新增） ==================== */

/** 当前学年全部清单头（一次拉取，切批次不再请求列表接口） */
const allRows = ref([])
/** 清单头是否被 PAGE_SIZE 截断 */
const truncated = ref(false)
/** 批次下拉选项：[{ batchId, label, listCount }]，按最新生成排序 */
const batchChoices = ref([])
/** 当前选中批次 */
const selectedBatchId = ref(null)

/** 当前批次下的清单头 */
const rowsOfBatch = computed(() =>
  allRows.value.filter((row) => String(row.batchId) === String(selectedBatchId.value))
)

/**
 * 从清单头里归纳出「有清单的批次」。
 *
 * 排序键取批次下最大的 listId（= 最近一次生成顺序），不用版本号：
 * 版本号是业务字符串，seed 演示数据里出现过编造的未来日期，按它排序会被永久压住。
 *
 * @param {Array} rows 清单头集合
 * @returns {Array<{batchId:number,label:string,listCount:number}>}
 */
function buildBatchChoices(rows) {
  const map = new Map()
  rows.forEach((row) => {
    if (row?.batchId == null) return
    const key = String(row.batchId)
    const listId = Number(row.listId || 0)
    const prev = map.get(key)
    if (!prev) {
      map.set(key, { batchId: row.batchId, batchName: row.batchName, maxListId: listId, listCount: 1 })
    } else {
      prev.listCount += 1
      prev.maxListId = Math.max(prev.maxListId, listId)
      // 同一批次下各清单的 batchName 相同，取第一个非空值即可
      if (!prev.batchName && row.batchName) prev.batchName = row.batchName
    }
  })
  return Array.from(map.values())
    .sort((a, b) => b.maxListId - a.maxListId)
    .map((item) => ({
      batchId: item.batchId,
      listCount: item.listCount,
      label: `${item.batchName || '批次 #' + item.batchId}（${item.listCount} 张）`
    }))
}

/** 按值取字典标签；字典未命中时原样返回值 */
function dictLabel(type, value) {
  if (!value) return ''
  const items = dicts[type]?.value || []
  const hit = items.find((item) => String(item.value) === String(value))
  return hit ? hit.label : String(value)
}

/** 按值取字典标签样式 */
function dictTag(type, value) {
  const items = dicts[type]?.value || []
  const hit = items.find((item) => String(item.value) === String(value))
  return hit ? hit.elTagType : 'info'
}

/** 空值统一显示为破折号 */
function formatOrDash(value) {
  return value === null || value === undefined || value === '' ? '—' : value
}

/** 加权分保留两位小数 */
function formatScore(value) {
  if (value === null || value === undefined || value === '') return '—'
  const num = Number(value)
  return Number.isNaN(num) ? String(value) : num.toFixed(2)
}

/**
 * 同类型多条时取「最新生成」的一条。
 *
 * ★★ 决胜键是 listId（自增主键 = 真实生成顺序），**不是版本号** —— 版本号只做展示。
 * 踩过一次：seed 演示数据把 list_version 硬编成未来日期 `v20261220`（连 locked_at 都是编的
 * 2026-12-20 15:00），而真实清单是当天生成的 `v20260930` ⇒ 按版本号比大小时演示数据
 * **永久压住**真实清单，页面看着就是「数据不刷新 / 拿到旧的」。
 * 版本号是业务给的字符串、来源不可信；listId 由库自增，才反映真实生成先后。
 *
 * @param {Array} rows 同类型的清单头集合
 * @returns {Object|null} 命中的清单头
 */
function pickLatest(rows) {
  if (!rows.length) return null
  return rows.reduce((prev, cur) => (Number(cur.listId || 0) > Number(prev.listId || 0) ? cur : prev))
}

/** 卡片展示模型：标签走字典，条目按 rankNo 升序 */
const cards = computed(() =>
  rawCards.value.map((raw) => {
    const meta = raw.meta
    const list = raw.list
    const items = raw.items
      .slice()
      .sort((a, b) => Number(a.rankNo ?? 0) - Number(b.rankNo ?? 0))
    const typeLabel = dictLabel('eval_list_type', meta.type) || meta.type
    return {
      type: meta.type,
      color: meta.color,
      label: typeLabel,
      // exists=false：本批次没有这张清单（区别于「有清单但条目为空」）
      exists: !!list,
      listId: list?.listId ?? null,
      items,
      itemCount: items.length || list?.itemCount || 0,
      version: list?.listVersion ?? null,
      statusLabel: list ? dictLabel('eval_list_status', list.listStatus) : '',
      statusTag: list ? dictTag('eval_list_status', list.listStatus) : 'info',
      generatedAt: list?.generatedAt || '',
      lockedAt: list?.lockedAt || '',
      reported: list?.exportFileId !== null && list?.exportFileId !== undefined,
      emptyText: list ? `「${typeLabel}」内暂无条目` : meta.emptyText,
      emptySub: list
        ? '清单已生成但条目为空，请到「清单管理」核对生成结果'
        : '本页只展示选中批次自身的清单，不会从其他批次借用'
    }
  })
)

/** 是否已生成过清单 */
const hasList = computed(() => rawCards.value.some((raw) => raw.list))

/**
 * 本批次三张清单的版本集合。
 *
 * 同批次三张由一次 generate 产出，版本号（v + 生成日）必然相同；
 * 若出现多个值，说明这批数据被跨批次污染过 —— 页面显式标黄提示，
 * 而不是像旧实现那样悄悄取其中一个当作「整套版本」。
 */
const versionSet = computed(() =>
  Array.from(new Set(cards.value.map((card) => card.version).filter(Boolean)))
)

/** 汇总行「清单版本」：同批次应当只有一个值 */
const listVersion = computed(() => versionSet.value[0] || null)

/** 版本号不一致告警：正常情况下恒为 false */
const versionMismatch = computed(() => versionSet.value.length > 1)

/** 三张清单条目合计 */
const totalItems = computed(() => cards.value.reduce((sum, card) => sum + (card.itemCount || 0), 0))

/**
 * 把一次取数异常归类成降级原因。
 *
 * 判据来源：
 *   · 后端业务码 —— `utils/request.js` 拦截器已把响应体 code 挂到 `error.code`
 *     （若依把 403 AccessDenied 也放在 HTTP 200 的 body 里，拿不到 HTTP 状态，只能靠这个）
 *   · axios 传输层 —— 超时是 `code='ECONNABORTED'|'ETIMEDOUT'` + message 含 "timeout"；
 *     连不上是 `code='ERR_NETWORK'` + message "Network Error"
 *   · HTTP 非 2xx（网关/Nginx 直拒，没走到若依）—— `error.response.status`
 *
 * @param {Error|string} e 抛出的异常
 * @returns {'forbidden'|'timeout'|'error'} 降级原因
 */
function classifyError(e) {
  if (!e) return 'error'
  const raw = typeof e === 'object' ? (e.code ?? e.response?.status) : undefined
  const code = Number(raw)
  // 无权限：后端业务码 403，或网关直接回 HTTP 403
  if (code === 403) return 'forbidden'
  // 会话过期由拦截器统一弹「重新登录」框，这里不重复提示，归到无权限类不再误导
  if (code === 401) return 'forbidden'
  // axios 传输层超时 / 断网：都不是权限问题，且重试有意义
  if (raw === 'ECONNABORTED' || raw === 'ETIMEDOUT' || raw === 'ERR_NETWORK') return 'timeout'
  const msg = String((typeof e === 'object' ? e.message : e) || '')
  if (/timeout|超时|Network Error|后端接口连接异常/i.test(msg)) return 'timeout'
  return 'error'
}

/**
 * 降级提示的展示模型（null = 不显示提示）。
 *
 * 四态文案互斥，避免「超时却说没权限」这类误导：
 *   empty     请求成功但一条都没有 → 提示去「清单管理」生成（不是故障，可用 info 色）
 *   forbidden 403 → 明确说要补哪个权限
 *   timeout   超时/断网 → 明确说与权限无关，并给「重新加载」
 *   error     其它失败 → 回显后端原始 message，并给「重新加载」
 */
const fallbackAlert = computed(() => {
  const kind = fallback.value?.kind
  if (!kind) return null
  if (kind === 'empty') {
    return {
      type: 'info',
      retryable: false,
      title: '当前学年还没有任何清单',
      description:
        '接口已正常返回，但本学年下没有任何清单记录。请先到「清单管理」按批次生成三张清单，再回本页选择该批次查看。'
    }
  }
  if (kind === 'forbidden') {
    return {
      type: 'error',
      retryable: false,
      title: '无权限查看三张清单',
      description:
        '当前账号缺少 sztb:list:list / sztb:list:query 权限。请联系管理员在「角色管理 → 菜单权限」中授权后重新登录。'
    }
  }
  if (kind === 'timeout') {
    return {
      type: 'error',
      retryable: true,
      title: '加载超时，请重试',
      description:
        '三张清单是跨网聚合查询（清单头 + 每种类型明细），本次请求超时或网络异常，与账号权限无关。可点下方按钮重试。'
    }
  }
  return {
    type: 'error',
    retryable: true,
    title: '三张清单接口调用失败',
    description: `后端返回：${fallback.value?.message || '未知错误'}。若重试仍失败，请联系管理员排查。`
  }
})

/** 水印文本：三张清单共用，取任一非空值 */
const watermarkText = computed(() => rawCards.value.map((raw) => raw.list?.watermarkText).find(Boolean) || '')

/**
 * 取当前选中批次的三张清单 + 明细。
 *
 * 只在 batch 内选，绝不跨批次：某类型本批次没有就返回 null，由空态显示「本批次未生成」。
 * 明细只对命中的清单发请求，不对全部清单做 N+1。
 */
async function fetchBatch() {
  if (selectedBatchId.value == null) {
    rawCards.value = LIST_TYPES.map((meta) => ({ meta, list: null, items: [] }))
    return
  }
  const rowset = rowsOfBatch.value
  const picked = LIST_TYPES.map((meta) => pickLatest(rowset.filter((row) => row.listType === meta.type)))
  const details = await Promise.all(
    picked.map((list) =>
      list
        ? getOutThreeList(list.listId)
            .then((detail) => detail?.data || {})
            .catch(() => ({}))
        : Promise.resolve({})
    )
  )
  rawCards.value = LIST_TYPES.map((meta, index) => ({
    meta,
    list: picked[index],
    items: details[index]?.items || []
  }))
}

/**
 * 加载本学年清单头 → 归纳批次下拉 → 渲染默认批次。
 *
 * 两段式：一次列表接口拿全部清单头（listOutThreeList 标了 yearScope，拦截器注入 yearId）
 * → 提取「有清单的批次」→ 仅对当前批次的三张取明细。
 * 切换批次时只重跑 fetchBatch，不再请求列表接口。
 */
async function load() {
  loading.value = true
  fallback.value = null
  try {
    const res = await listOutThreeList({ pageNum: 1, pageSize: PAGE_SIZE })
    const rows = res?.data?.rows || []
    const total = Number(res?.data?.total ?? rows.length) || 0
    truncated.value = total > rows.length
    allRows.value = rows
    batchChoices.value = buildBatchChoices(rows)

    // ★ 请求成功但 0 条 ≠ 故障：归到「尚未生成」提示，而不是「请检查权限」
    if (!rows.length) {
      selectedBatchId.value = null
      rawCards.value = LIST_TYPES.map((meta) => ({ meta, list: null, items: [] }))
      fallback.value = { kind: 'empty' }
      return
    }
    // 刷新时保留用户已选批次；该批次消失（如数据被清）则回落到最新一个
    const stillExists = batchChoices.value.some(
      (item) => String(item.batchId) === String(selectedBatchId.value)
    )
    if (!stillExists) selectedBatchId.value = batchChoices.value[0].batchId
    await fetchBatch()
  } catch (e) {
    allRows.value = []
    batchChoices.value = []
    selectedBatchId.value = null
    rawCards.value = LIST_TYPES.map((meta) => ({ meta, list: null, items: [] }))
    fallback.value = {
      kind: classifyError(e),
      message: typeof e === 'object' ? e?.message : String(e || '')
    }
  } finally {
    loading.value = false
  }
}

/** 切换批次：清单头已缓存，只重取该批次的三张明细 */
async function loadBatchLists() {
  if (!allRows.value.length) return
  loading.value = true
  fallback.value = null
  try {
    await fetchBatch()
  } catch (e) {
    rawCards.value = LIST_TYPES.map((meta) => ({ meta, list: null, items: [] }))
    fallback.value = {
      kind: classifyError(e),
      message: typeof e === 'object' ? e?.message : String(e || '')
    }
  } finally {
    loading.value = false
  }
}

/** 批次下拉变更 */
function handleBatchChange() {
  loadBatchLists()
}

/** 打开条目详情 */
function handleOpenItem(row) {
  currentItem.value = row || {}
  itemOpen.value = true
}

/**
 * 导出为 CSV
 *
 * 本页导出仅在本地产出文件，不等同于契约里的「报送登记」；
 * 正式报送（登记导出件）需在清单管理页上传附件后调 PUT /{listId}/export。
 * @param {Object} card 卡片展示模型
 */
function exportCard(card) {
  const rows = card.items || []
  if (!rows.length) {
    return
  }
  const header = ['排名', '专业ID', '学院ID', '加权分', '审定类别', '建设/升级方向', '拟支持措施', '处置方式与依据', '暂停招生年份', '入清单理由']
  const body = rows.map((row) => [
    formatOrDash(row.rankNo),
    formatOrDash(row.majorId),
    formatOrDash(row.collegeId),
    formatScore(row.score),
    dictLabel('eval_verdict_category', row.category),
    formatOrDash(row.direction),
    formatOrDash(row.supportMeasure),
    formatOrDash(row.disposalType),
    formatOrDash(row.pauseEnrollYear),
    formatOrDash(row.reason)
  ])
  const csv = [header, ...body]
    .map((line) => line.map((cell) => `"${String(cell).replace(/"/g, '""')}"`).join(','))
    .join('\r\n')

  const blob = new Blob([`\ufeff${csv}`], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `${card.type}-${card.version || 'list'}.csv`
  link.click()
  URL.revokeObjectURL(url)
}

function handleGoManage() {
  router.push('/output/lists/manage')
}

// 学年列表先就位再取数：本页清单范围按「顶部切换器选中的学年」过滤，
// 学年内再按批次定位（listOutThreeList 标了 yearScope，拦截器自动注入 yearId）。
// 切学年后切换器会 /redirect 重挂路由，本页会重新 onMounted，无需额外 watch。
onMounted(() => {
  yearStore.ensureLoaded().then(load)
})
</script>

<style lang="scss" scoped>
// 间距用全局 .filter-card 的（14px），这里只补一个强调数值的样式
.filter-card {
  .filter-strong {
    font-weight: 600;
    color: var(--mju-text-primary, #1f2937);
  }
}

.status-bar {
  margin-bottom: 16px;
}

.status-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 0;
  font-size: 13px;

  .si-name {
    font-weight: 600;
    color: var(--mju-text-primary, #1f2937);
    min-width: 96px;
  }

  .si-meta {
    color: var(--mju-text-secondary, #6b7280);
  }

  .reported {
    color: #16a34a;
    font-weight: 600;
  }
}

.watermark {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--mju-text-secondary, #6b7280);
}

.list-card {
  min-height: 400px;
  display: flex;
  flex-direction: column;
  position: relative;
  overflow: hidden;

  .card-accent {
    position: absolute;
    top: 0;
    left: 0;
    width: 100%;
    height: 3px;
  }

  .card-title {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .card-sub {
    font-size: 12px;
    color: var(--mju-text-secondary, #6b7280);
    margin: 0 0 12px;
  }

  .card-foot {
    margin-top: auto;
    padding-top: 12px;
    display: flex;
    flex-direction: column;
    gap: 6px;
    align-items: flex-start;
  }

  .foot-hint {
    font-size: 11px;
    color: var(--mju-text-muted, #9ca3af);
  }
}
</style>
