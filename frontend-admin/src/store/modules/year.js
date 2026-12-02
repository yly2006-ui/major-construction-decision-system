import Cookies from 'js-cookie'
import { optionSchoolYear, listSchoolYear } from '@/api/sztb/batch/schoolYear'
import { registerYearIdResolver } from '@/utils/yearScope'

/**
 * 学年 store —— 全站学年的**唯一数据源**
 *
 * 顶部学年切换器、各数据页的学年筛选、请求层自动注入的 yearId，全部读这里，
 * 不再各处自己拉一份学年列表（改造前 batch / imp 两个页面各拉过一次）。
 *
 * ## 数据来源
 * - `GET /sztb/batch/schoolYear/option` —— 主力：不分页全量下发，只含 yearId + yearCode
 *   （后端为「切换器 / 筛选框」专门提供的接口，按学年号升序）。
 *   ★ 信封是 `R<List>`，数组在 **`res.data`**。
 * - `GET /sztb/batch/schoolYear/list` —— 辅助：并发拉一次，用 isCurrent / yearStatus /
 *   yearName **补全** option 里没有的展示信息（列表页仍可复用它做学年管理）。
 *   信封是若依平铺分页，行在 **`res.rows`**。
 * 两个接口权限串相同（`sztb:schoolYear:list`），任一个成功即可用；全失败则降级（见下）。
 *
 * ## 默认学年 = 服务端当前学年
 * `selectedYearId` 为 null 时表示「不限定学年」，请求层**不注入** yearId，
 * 由后端按 `eval_school_year.is_current` 决定 —— 与显式传入当前学年等价，绝不臆造年份。
 * 解析得到 isCurrent 时，会把它作为默认选中，让顶部栏显示具体年份（如 2026~2027）。
 *
 * ## 降级（重要）
 * `major_leader` / `review_expert` 这两个角色在生产库**没有** `sztb:schoolYear:list`，
 * 两个接口都会 403。此时 `unavailable` 置 true、`selectedYearId` 归 null：
 * 切换器显示「当前学年」且不可选，请求照常发出（后端按 is_current 统计），
 * **不影响任何页面的数据加载**。补权限 SQL 见 docs/前端接口对接说明.md。
 *
 * ## 怎么影响「所有数据页」
 * 1. 接口层声明 `yearScope: true`（见 api/sztb/**）→ 请求拦截器自动注入 yearId；
 * 2. 切换学年后由切换器触发 `/redirect` 重挂当前路由 → 页面重新取数。
 * 页面若想**原地**刷新而不重挂，可 `watch(() => yearStore.switchSeq, reload)`。
 */
const COOKIE_KEY = 'selectedYearId'
/** 旧版 cookie：存的是学年起始年（如 2026），仅用于一次性兼容迁移 */
const LEGACY_COOKIE_KEY = 'selectedYear'

/** 解析学年号 "2026-2027"；容忍 ~ 与前后空格 */
function parseYearCode(yearCode) {
  const m = /^(\d{4})\s*[-~]\s*(\d{4})$/.exec(String(yearCode == null ? '' : yearCode).trim())
  if (!m) return { startYear: null, endYear: null }
  return { startYear: Number(m[1]), endYear: Number(m[2]) }
}

function readCookieYearId() {
  const raw = Cookies.get(COOKIE_KEY)
  if (raw === undefined || raw === null || raw === '') return null
  const n = parseInt(raw, 10)
  return Number.isNaN(n) ? null : n
}

/**
 * 取当前选中的学年项（未选 / 不限定时为 null）
 *
 * ★ 为什么不写成 `xxx: (state, getters) => getters.selectedOption ...`：
 *   Pinia 的 **option store getter 只传一个参数** —— 源码 `pinia/dist/pinia.mjs`
 *   里是 `getters[name].call(store, store)`，第二个形参恒为 `undefined`
 *   （`(state, getters)` 是 Vuex 的签名，Pinia 不认）。
 *   写 `getters.xxx` 会直接抛 `Cannot read properties of undefined (reading 'xxx')`。
 *   跨 getter 组合要么用 `this.xxx`（得写普通函数而非箭头函数），要么像这里按 state 重算。
 */
function pickSelected(state) {
  return state.options.find((o) => o.yearId === state.selectedYearId) || null
}

const useYearStore = defineStore('year', {
  state: () => ({
    /** 学年下拉项：[{ yearId, yearCode, yearName, isCurrent, yearStatus, startYear, endYear, label }]，新学年排前 */
    options: [],
    /** 选中学年后端主键；null = 不限定（后端按 is_current） */
    selectedYearId: readCookieYearId(),
    /** 是否已成功加载过（含降级） */
    loaded: false,
    loading: false,
    /** 学年列表接口不可用（403 / 网络失败）→ 切换器只读降级 */
    unavailable: false,
    /** 每次成功切换自增；页面可 watch 它做原地刷新 */
    switchSeq: 0
  }),

  getters: {
    /** 选中项（未选或不限定时为 null） */
    selectedOption: (state) => pickSelected(state),

    hasOptions: (state) => state.options.length > 0,

    /** 传给后端的学年主键；null 表示不注入 */
    yearId: (state) => state.selectedYearId,

    /** 同上，undefined 便于直接塞进 params（undefined 不会被拼进 URL） */
    yearIdParam: (state) => (state.selectedYearId == null ? undefined : state.selectedYearId),

    /** 兼容旧字段：学年起始年（如 2026）；不限定学年时为 null */
    selectedYear: (state) => {
      const o = pickSelected(state)
      return o ? o.startYear : null
    },

    startYear: (state) => {
      const o = pickSelected(state)
      return o ? o.startYear : null
    },

    endYear: (state) => {
      const o = pickSelected(state)
      return o ? o.endYear : null
    },

    /** 学年号，如 2026-2027 */
    yearCode: (state) => {
      const o = pickSelected(state)
      return o ? o.yearCode : ''
    },

    /** 顶部栏展示文本，如 2026~2027；未限定时显示「当前学年」 */
    yearLabel: (state) => {
      const o = pickSelected(state)
      return o ? o.label || o.yearCode || String(o.yearId) : '当前学年'
    },

    /** 选中的是否就是后端主时钟学年 */
    isCurrentSelected: (state) => {
      const o = pickSelected(state)
      return !!(o && o.isCurrent)
    }
  },

  actions: {
    /**
     * 加载学年下拉（幂等，并发去重）
     *
     * @param {boolean} [force] 强制刷新（学年管理页新增/切换主时钟后调）
     */
    async ensureLoaded(force = false) {
      if (this.loading) return
      if (this.loaded && !force) return
      this.loading = true
      try {
        // 两个接口并发；任一失败不影响另一个（allSettled 不抛）。
        // ★ 一律传 silent：无权限的角色（major_leader / review_expert 实测返回 code 403）
        //   不应每次进页面都弹全局红色报错，降级由 unavailable 标志表达。
        const [optRes, listRes] = await Promise.allSettled([
          optionSchoolYear({ silent: true }),
          listSchoolYear({ pageNum: 1, pageSize: 200 }, { silent: true })
        ])

        // /option → R<List<{yearId, yearCode}>>，数组在 data
        const optRows =
          optRes.status === 'fulfilled' && Array.isArray(optRes.value?.data) ? optRes.value.data : []
        // /list → 若依平铺分页，行在 rows
        const listRows =
          listRes.status === 'fulfilled' && Array.isArray(listRes.value?.rows) ? listRes.value.rows : []

        // 以 /option 为准（它就是给切换器用的）；它没拿到时退回 /list
        const base = optRows.length ? optRows : listRows
        const metaMap = new Map(listRows.map((r) => [r.yearId, r]))

        this.options = base
          .filter((r) => r && r.yearId != null)
          .map((r) => {
            const meta = metaMap.get(r.yearId) || {}
            const { startYear, endYear } = parseYearCode(r.yearCode)
            return {
              yearId: r.yearId,
              yearCode: r.yearCode,
              yearName: meta.yearName || r.yearName || r.yearCode,
              isCurrent: meta.isCurrent === '1' || meta.isCurrent === 1 || meta.isCurrent === true,
              yearStatus: meta.yearStatus || '',
              startYear,
              endYear,
              // 顶部栏展示用：「2026~2027」；学年号解析不出来时退回原文
              label: startYear ? `${startYear}~${endYear}` : String(r.yearCode || r.yearId)
            }
          })
          // 后端 /option 按学年号「升序」下发，下拉习惯上新的在前 —— 这里倒序展示
          .sort((a, b) => (b.startYear ?? 0) - (a.startYear ?? 0))

        if (!this.options.length) {
          // 两个接口都没拿到（多为权限 403）——降级：不限定学年，交给后端 is_current
          this.unavailable = true
          this.selectedYearId = null
          Cookies.remove(COOKIE_KEY)
        } else {
          this.unavailable = false
          const valid = this.options.some((o) => o.yearId === this.selectedYearId)
          if (!valid) {
            // cookie 缺失或指向已被清理的学年：先兼容旧 cookie 的学年号，其次取服务端当前学年
            const legacy = parseInt(Cookies.get(LEGACY_COOKIE_KEY), 10)
            const byLegacy = Number.isNaN(legacy)
              ? null
              : this.options.find((o) => o.startYear === legacy)
            const current = this.options.find((o) => o.isCurrent)
            const picked = byLegacy || current || null
            this.selectedYearId = picked ? picked.yearId : null
            if (this.selectedYearId == null) Cookies.remove(COOKIE_KEY)
            else Cookies.set(COOKIE_KEY, this.selectedYearId)
          }
        }
        this.loaded = true
      } finally {
        this.loading = false
      }
    },

    /**
     * 切换学年（顶部切换器唯一入口）
     *
     * 只改状态 + 落 cookie + 自增 switchSeq；**不负责发请求**，
     * 「让页面重新取数」由切换器重挂当前路由完成（见 YearSelect/index.vue）。
     *
     * @param {number} yearId 目标学年ID
     * @returns {boolean} 是否真的发生了变化（false = 选的是同一学年，调用方可跳过刷新）
     */
    switchYear(yearId) {
      if (yearId == null || yearId === this.selectedYearId) return false
      this.selectedYearId = yearId
      Cookies.set(COOKIE_KEY, yearId)
      this.switchSeq += 1
      return true
    },

    /** 学年号映射（表格列用），如 2026-2027；查不到退回裸 ID */
    labelOf(yearId) {
      if (yearId == null) return '—'
      const hit = this.options.find((o) => o.yearId === yearId)
      return hit ? hit.yearCode || hit.label : String(yearId)
    },

    /** 学年展示名映射（后端 yearName，如「2026-2027 学年」）；查不到退回 labelOf */
    nameOf(yearId) {
      if (yearId == null) return '—'
      const hit = this.options.find((o) => o.yearId === yearId)
      return hit ? hit.yearName || hit.label : String(yearId)
    },

    /**
     * @deprecated 已由 `ensureLoaded()` 取代，仅为兼容旧调用保留
     * @returns {Promise<number|null>} 当前选中学年主键
     */
    async resolveYearId() {
      await this.ensureLoaded()
      return this.selectedYearId
    }
  }
})

/**
 * 把选中学年注册给请求层（`utils/request.js` 对声明 yearScope 的接口自动注入 yearId）
 *
 * 在此注册而非 main.js：注册随 store 模块加载自动完成，不依赖谁记得去接线。
 * 回调内延迟调用 useYearStore()，避免模块求值期就实例化 store（那时 pinia 可能还没装）。
 */
registerYearIdResolver(() => {
  try {
    return useYearStore().selectedYearId
  } catch (e) {
    return null
  }
})

export default useYearStore
