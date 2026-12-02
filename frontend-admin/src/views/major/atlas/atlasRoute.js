/**
 * 图谱填报页（`/atlas/industry`、`/atlas/post`）的跳转构造器
 *
 * ★ 为什么单独抽一个文件：
 *   这两个页面是**按册子**（`submissionId`）存的，跳转时若不带上册子上下文，
 *   目标页会自己按「该专业最近一份册子」重新挑一份 —— 很可能不是当前正在填的这份
 *   （实测过同类事故：工作台显示 917，进填报表却是 918，学年切换器停在往届时
 *   还会挑到被驳回的老批次 907）。所以凡是跳进这两个页面的地方，
 *   一律通过本模块拼 URL，别在调用处手写 `/atlas/${tab}`。
 *
 * ★ 参数口径：
 *   · `submissionId` —— 首选，目标页直接认它，不做二次挑选；
 *   · `majorId`      —— 只知道专业时给，目标页取该专业最近一份；
 *   · 两者都没有     —— 目标页会走「我的批次」兜底，拿不到就给空态引导（不自动建册子）。
 */

/** 已改用表格填报的两张图。其余子页（capability / review）仍在 `/profile/:majorId/*` */
export const ATLAS_TABS = ['industry', 'post']

/** 该 tab 是否已迁到 `/atlas/*` */
export function isAtlasTab(tab) {
  return ATLAS_TABS.includes(tab)
}

/**
 * 拼 `/atlas/{type}` 的路由对象
 *
 * @param {'industry'|'post'} type 图类型
 * @param {{ majorId?: number|string|null, submissionId?: number|string|null }} ctx 册子上下文
 * @returns {{ path: string, query: Record<string, number|string> }}
 */
export function atlasLocation(type, ctx = {}) {
  const query = {}
  const sid = ctx.submissionId
  const mid = ctx.majorId
  // 空串 / null / undefined / NaN / 0 都不进 query —— 后端与页面都按「没传」处理，
  // 传个空串反而会让 `Number('')` 变成 0 被当成有效值。
  if (vid(sid) > 0) {
    query.submissionId = vid(sid)
  }
  if (vid(mid) > 0) {
    query.majorId = vid(mid)
  }
  return { path: `/atlas/${type}`, query }
}

/** 归一成正整数 ID；不是有效 ID 时给 NaN（与 `> 0` 比较恒 false） */
function vid(v) {
  if (v === null || v === undefined || v === '') return NaN
  const n = Number(v)
  return Number.isFinite(n) ? n : NaN
}
