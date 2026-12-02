import request from '@/utils/request'

/**
 * 导入指标明细（模块 03 · T03-3）
 *
 * 招生/就业指标长表（指标 × 年份 × 维度）：**只读** —— 行数据由导入引擎产生，
 * 不开放手工增删改，要改数据只能驳回批次后重传。
 *
 * P07 招生图 / P08 就业图的数据源就是这里：按 majorId 取一个专业的
 * 「招生五指标 × 5 年」或「就业六维 × 3 年」趋势。
 *
 * ★ 分页信封为 A 线**平铺**形态 `{code,msg,rows,total}` → 取 `res.rows` / `res.total`。
 * ★ 本表只存 row_status = ok 的行（失败行在 imp_error_row，见 impErrorRow.js）。
 * ★ 导入路径写入的 quality_tag 恒为 auto_verified（客观数据由教务处导入并过了 E1 校验）。
 */

/**
 * 查询导入指标明细列表
 *
 * @param {Object} query 查询参数
 * @param {number} [query.importId] 导入批次ID（精确）
 * @param {number} [query.majorId] 专业ID（精确），供按专业取招生图 / 就业图数据
 * @param {number} [query.indicatorId] 指标ID（精确）
 * @param {string} [query.indicatorCode] 指标编码（精确，如 enroll.completeRate）
 * @param {number} [query.dataYear] 数据年份（精确）
 * @param {string} [query.dimKey] 维度细分键（精确）
 * @param {string} [query.qualityTag] 数据质量标签，字典 eval_quality_tag
 * @param {string} [query.rowStatus] 行状态，字典 eval_row_status；本表只存 ok
 * @param {number} [query.pageNum] 页码，默认 1
 * @param {number} [query.pageSize] 每页条数，默认 10
 * @param {boolean} [silent=false] 传 true 时加 `headers: { silent: true }`，
 *   由 request.js 的响应拦截器**吞掉全局错误提示**，供调用方自行降级。
 *   ★ 为什么需要：本接口受 `sztb:impRow:list` 保护，而该权限只授给了
 *     school_leader / college_admin / academic；**major_leader（专业负责人）与
 *     review_expert（评审专家）都没有**（实测 sys_role_menu：菜单 2279 未挂这两个角色）。
 *     P07/P08 专业画像页由专业负责人使用、S01 评分页由专家使用 ⇒ 生产环境必然 403，
 *     页面须以空态 + 说明收场，而不是弹一个看不懂的「没有权限」。
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total；
 *                   按专业、指标编码、年份升序（趋势图取数顺序）
 */
export function listImpRowData(query, silent = false) {
  return request({
    url: '/sztb/imp/row/list',
    method: 'get',
    params: query,
    headers: silent ? { silent: true } : {}
  })
}
