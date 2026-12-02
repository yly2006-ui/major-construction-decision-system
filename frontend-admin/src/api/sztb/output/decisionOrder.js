import request from '@/utils/request'

/**
 * 查询决策单列表
 *
 * ★ 学年作用域（yearScope）：未显式传 `yearId` 时自动跟随顶部学年切换器；
 *   决策单本身是跨学年链路（同专业多年），要看全量历史请显式传 `yearId: null`。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.batchId] 批次ID
 * @param {string} [query.category] 分类结论，字典 eval_verdict_category
 * @param {number} [query.collegeId] 学院ID
 * @param {number} [query.majorId] 专业ID
 * @param {string} [query.orderCode] 决策单编号
 * @param {string} [query.orderStatus] 状态，字典 eval_order_status：active执行中 / rolling续办 / closed已闭环
 * @param {number} [query.yearId] 学年ID（不传=跟随顶部切换器，null=全部学年）
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listDecisionOrder(query) {
  return request({
    url: '/sztb/output/order/list',
    method: 'get',
    params: query,
    yearScope: true
  })
}

/**
 * 查询决策单详情
 *
 * @param {number} orderId 决策单ID
 * @returns {Promise} data 为 DecisionOrderVo
 */
export function getDecisionOrder(orderId) {
  return request({
    url: '/sztb/output/order/' + orderId,
    method: 'get'
  })
}

/**
 * 按专业查询决策单（跨学年链路）
 *
 * @param {number} majorId 专业ID
 * @returns {Promise} data 直接是数组（DecisionOrderVo[]），没有分页，不要取 res.data.rows
 */
export function listDecisionOrderByMajor(majorId) {
  return request({
    url: '/sztb/output/order/byMajor/' + majorId,
    method: 'get'
  })
}

/**
 * 按审定记录生成决策单
 *
 * 已有则返回既有记录。
 *
 * @param {number} verdictId 审定记录ID
 * @returns {Promise} data 为 DecisionOrderVo
 */
export function generateDecisionOrder(verdictId) {
  return request({
    url: '/sztb/output/order/generate/' + verdictId,
    method: 'post'
  })
}

/**
 * 调整决策单结论类别（教务处）
 *
 * 参数走 query string，因此关闭防重复提交校验（否则连续两次调整会被误判为重复提交）。
 *
 * @param {number} orderId 决策单ID
 * @param {string} category 目标类别，字典 eval_verdict_category
 * @param {string} adjustReason 调整理由（必填）
 * @returns {Promise}
 */
export function adjustDecisionOrder(orderId, category, adjustReason) {
  return request({
    url: '/sztb/output/order/' + orderId + '/adjust',
    method: 'put',
    params: { category: category, adjustReason: adjustReason },
    headers: { repeatSubmit: false }
  })
}

/**
 * 决策单闭环
 *
 * @param {number} orderId 决策单ID
 * @returns {Promise}
 */
export function closeDecisionOrder(orderId) {
  return request({
    url: '/sztb/output/order/' + orderId + '/close',
    method: 'put'
  })
}
