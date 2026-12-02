/**
 * 招生图 / 就业图取数（`imp_row_data` × `dim_indicator`）
 *
 * 把「两个接口 + 归一化」封成一处，P07 / P08 / S01 三页共用：
 *   · 指标口径  GET /sztb/org/indicator/list（**全量取回**，再按 Vo.pageCode 本地过滤）
 *   · 逐年数值  GET /sztb/imp/row/list?majorId={id}
 * 都是 A 线**平铺**分页 → `res.rows`。
 *
 * ★★ 为什么要 `silent` + 三态（denied / empty / hasData）
 *   两个接口都受权限保护，而目标用户恰好都没被授权（实测 sys_role_menu）：
 *     `sztb:impRow:list` / `sztb:indicator:list` → 只授给 school_leader / college_admin / academic
 *     专业负责人（major_leader）没有 → P07/P08 专业画像页
 *     评审专家（review_expert）没有 → S01 评分页图 3 / 图 4
 *   所以生产环境这两页必然拿不到数据。区分三态是为了让页面说人话：
 *     · `denied`  接口不可用/未授权 → 「指标数据接口未授权，请联系教务处开通 sztb:impRow:list」
 *     · `empty`   接口通但该专业没有行 → 「该专业尚无招生/就业指标数据（需教务处导入）」
 *     · 有数据    正常出图
 *   把「没权限」和「没数据」混成一个空态，是排查时最容易被误导的地方。
 */
import { ref } from 'vue'
import { listIndicator } from '@/api/sztb/org/indicator'
import { listImpRowData } from '@/api/sztb/imp/impRowData'
import { buildTrend } from '@/utils/mjuTrend'

/**
 * @param {string} pageCode 归属图编码：`P07` 招生 / `P08` 就业
 *   后端 2026-10-05 废弃 `componentCode`，改由指标编码前缀判定 `pageCode`，
 *   且 `indicator/list` 不提供按图过滤参数 ⇒ 本 composable 拉全量、由 buildTrend 本地过滤。
 * @returns {{trend:import('vue').Ref, loading:import('vue').Ref<boolean>,
 *            denied:import('vue').Ref<boolean>, empty:import('vue').Ref<boolean>,
 *            load:(majorId:number|string, opts?:Object)=>Promise<void>}}
 */
export function useMajorTrend(pageCode) {
  const trend = ref({ pageCode, series: [], years: [], hasData: false })
  const loading = ref(false)
  const denied = ref(false)
  const empty = ref(false)

  /**
   * @param {number|string} majorId 专业ID（`imp_row_data.major_id`）
   * @param {Object} [opts]
   * @param {number} [opts.pageSize=200] 指标行一次性取回（趋势图要全量，别分页）
   */
  async function load(majorId, opts = {}) {
    const { pageSize = 200 } = opts
    if (!majorId) {
      trend.value = { pageCode, series: [], years: [], hasData: false }
      denied.value = false
      empty.value = true
      return
    }
    loading.value = true
    denied.value = false
    empty.value = false
    try {
      // 口径表与前两行要并行；口径表挂了不算致命（图形退化为「数据里出现过谁」）
      const [indRes, rowRes] = await Promise.all([
        // 后端已无 componentCode 参数、也不支持按 pageCode 过滤 ⇒ 拉全量，由 buildTrend 本地过滤
        listIndicator({ pageNum: 1, pageSize: 200 }, true).catch(() => null),
        listImpRowData({ majorId, pageNum: 1, pageSize }, true).catch(() => null)
      ])

      // 行数据拿不到 = 未授权或接口异常 —— 这一条是硬失败（指标口径可选）
      if (!rowRes) {
        denied.value = true
        trend.value = { pageCode, series: [], years: [], hasData: false }
        return
      }

      const built = buildTrend(rowRes.rows || [], indRes?.rows || [], { pageCode })
      trend.value = built
      empty.value = !built.hasData
    } catch (e) {
      denied.value = true
      trend.value = { pageCode, series: [], years: [], hasData: false }
    } finally {
      loading.value = false
    }
  }

  return { trend, loading, denied, empty, load }
}
