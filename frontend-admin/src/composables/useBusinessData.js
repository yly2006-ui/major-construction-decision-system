/**
 * 业务数据加载
 *
 * 策略：请求若依后端接口；接口未就绪（404 / 连接失败 / 返回空）时不再造数据，
 *      只把 degraded 置为 true，页面据此展示提示条并走空态。
 *
 * A 线接口现状（2026-09-24 复查）：org / batch / imp 三支控制器**已实现并部署**
 * （如 /sztb/imp/import/list 实测返回 200），相应页面应直接接真实接口、不要再传 null；
 * 仍传 null（data 保持 null、degraded = true）的只剩尚无后端实现的占位页。
 * 后端接口就绪后，把 fetcher 传回即可，无需改其它代码。
 *
 * fallback 为可选参数，仅用于临时挂载兜底数据；项目已移除内置示例数据，默认不传。
 */
import { ref } from 'vue'

function isBlank(v) {
  if (v == null) return true
  if (Array.isArray(v)) return v.length === 0
  if (typeof v === 'string') return v.length === 0
  if (typeof v === 'object') return Object.keys(v).length === 0
  return false
}

function snapshot(fallback) {
  if (typeof fallback === 'function') return fallback()
  if (fallback == null) return null
  return JSON.parse(JSON.stringify(fallback))
}

/**
 * 单个数据源
 * @param {Function|null} fetcher  () => Promise<any>；为空表示后端接口未接入，data 保持 null
 * @param {any|Function} [fallback]  可选兜底数据（对象/数组，或返回数据的函数）
 */
export function useBusinessData(fetcher, fallback = null) {
  const data = ref(null)
  const loading = ref(false)
  const degraded = ref(false)
  const error = ref('')

  async function load() {
    loading.value = true
    error.value = ''
    // 后端接口未接入：data 保持 null，由页面走空态
    if (typeof fetcher !== 'function') {
      degraded.value = true
      data.value = snapshot(fallback)
      loading.value = false
      return
    }
    try {
      const res = await fetcher()
      if (isBlank(res)) {
        degraded.value = true
        data.value = snapshot(fallback)
      } else {
        degraded.value = false
        data.value = res
      }
    } catch (e) {
      degraded.value = true
      error.value = e?.message || String(e)
      data.value = snapshot(fallback)
    } finally {
      loading.value = false
    }
  }

  return { data, loading, degraded, error, load }
}

/**
 * 多个数据源（并行加载，单个失败不影响其它）
 * @param {Object} specs  { kpis: { fetcher }, ... }；fetcher 为空表示接口未接入，对应值保持 null
 * @returns { Object }    { kpis, batches, ... , loading, degraded, load }
 */
export function useBusinessBundle(specs) {
  const state = {}
  const entries = Object.entries(specs)

  for (const [key, spec] of entries) {
    state[key] = ref(null)
  }

  const loading = ref(false)
  const degraded = ref(false)

  async function load() {
    loading.value = true
    const results = await Promise.all(
      entries.map(async ([key, spec]) => {
        // 后端接口未接入：data 保持 null，由页面走空态
        if (typeof spec.fetcher !== 'function') {
          return { key, value: snapshot(spec.fallback), degraded: true }
        }
        try {
          const res = await spec.fetcher()
          if (isBlank(res)) return { key, value: snapshot(spec.fallback), degraded: true }
          return { key, value: res, degraded: false }
        } catch (e) {
          return { key, value: snapshot(spec.fallback), degraded: true }
        }
      })
    )

    let anyDegraded = false
    for (const r of results) {
      state[r.key].value = r.value
      if (r.degraded) anyDegraded = true
    }
    degraded.value = anyDegraded
    loading.value = false
  }

  return { ...state, loading, degraded, load }
}
