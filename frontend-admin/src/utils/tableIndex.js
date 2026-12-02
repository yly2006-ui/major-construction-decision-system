/**
 * 表格「序号」统一口径（2026-11-03）。
 *
 * 【为什么要它】列表里原来首列放的是内部主键（审定ID / 清单ID / 附件ID…），
 *   这些数字对业务老师没有任何信息量，却容易被当成业务编号读（「第 49 册」）；
 *   而很多表又压根没有行定位列。统一改成「序号」后：
 *     · 首列是内部 ID 的 → 换成序号
 *     · 首列是业务编码、或没有 ID 的 → 在最前面补一列序号
 *
 * 【为什么是全局属性而不是每页写一份】
 *   全站 30+ 张表都要用，各页各写一个 `indexMethod` 必然漂移
 *   （历史上「角色 ↔ 闸门」就在两页各写一份然后跑偏了）。这里一份实现，
 *   在 `main.js` 注册成全局属性 `seqIndex`，模板里直接：
 *
 *     <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" width="70" align="center" />
 *
 * 【为什么能跨页连续】`type="index"` 的 `index` 支持传函数 `(i) => number`；
 *   这里按「当前页在整体结果里的偏移」算：第 2 页第 1 行 = pageSize + 1，
 *   而不是又从 1 开始。分页对象直接传（必须是同一个响应式对象，
 *   这样页码变化时模板依赖能追踪到）。
 *
 * @param {object} query 分页查询对象（如 queryParams / query / subPage），需含 pageNum、pageSize
 * @param {number} [fallbackSize=10] 缺 pageSize 时的兜底每页条数
 * @returns {(index:number)=>number} 供 el-table-column 的 :index 使用
 */
export function seqIndex(query, fallbackSize = 10) {
  const q = query || {}
  const pageNum = Number(q.pageNum) || 1
  const pageSize = Number(q.pageSize) || Number(fallbackSize) || 10
  return (index) => (pageNum - 1) * pageSize + index + 1
}
