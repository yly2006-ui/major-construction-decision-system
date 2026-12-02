import request from '@/utils/request'

/**
 * 导入失败行（模块 03 · T03-2 差异报告明细）
 *
 * 每条没通过校验的行及其命中规则、错误说明、原始内容。**只读**。
 *
 * ★ 这些行**不在** imp_row_data 里 —— 这正是 BR-DQ-02「校验失败行不出库」的含义，
 *   也是需求 3.10.3 验收标准「差异报告列明」的落点。
 * ★ 分页信封为 A 线**平铺**形态 `{code,msg,rows,total}` → 取 `res.rows` / `res.total`。
 * ★ ticket_id 为空表示这条失败行还没派工单（BR-DQ-03）；
 *   刻意不用 ticketId=0 之类的哨兵值，判空请用 `== null`。
 */

/**
 * 查询导入失败行列表
 *
 * @param {Object} query 查询参数
 * @param {number} [query.importId] 导入批次ID（精确）
 * @param {string} [query.ruleCode] 命中规则，字典 eval_dq_rule：
 *        format格式 / required必填 / enum枚举 / range区间 / cross_table跨表一致 /
 *        duplicate重复 / timeliness时效
 * @param {number} [query.sourceRowNo] 源文件行号（精确）
 * @param {number} [query.ticketId] 脏数据工单ID（精确）；看某张工单挂了哪些失败行
 * @param {string} [query.ticketPendingFlag] 是否仅看尚未生成工单的失败行（'1' 是）；
 *        与 ticketId 同时传时以 ticketId 为准
 * @param {number} [query.pageNum] 页码，默认 1
 * @param {number} [query.pageSize] 每页条数，默认 10
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total；
 *                   按源文件行号升序（与 Excel 里从上往下看的顺序一致）
 */
export function listImpErrorRow(query) {
  return request({
    url: '/sztb/imp/errorRow/list',
    method: 'get',
    params: query
  })
}
