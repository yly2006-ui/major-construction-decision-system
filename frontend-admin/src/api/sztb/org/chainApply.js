import request from '@/utils/request'

/**
 * 产业链新增申请（模块 01 · T01-3 · BR-CHAIN-03）
 *
 * 专业提报 → 教务处审批：通过后同事务落地产业链与环节序列；驳回需填理由。
 * **审批意见（reason）通过 query 参数传递**：通过可选、驳回必填。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询申请单列表
 *
 * 按审批状态/发起专业精确、链名模糊查询，只返回未删除的。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.chainName] 申请链名（模糊）
 * @param {number} [query.applyMajorId] 发起专业ID（org_major.major_id）
 * @param {string} [query.applyStatus] 审批状态，字典 eval_apply_status：pending待审 / approved已入库 / rejected已驳回
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listChainApply(query) {
  return request({
    url: '/sztb/org/chainApply/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询申请单详情
 *
 * @param {number} applyId 申请单ID
 * @returns {Promise} data 为 DimChainApplyVo（linksJson 是拟建环节序列 JSON 字符串）
 */
export function getChainApply(applyId) {
  return request({
    url: '/sztb/org/chainApply/' + applyId,
    method: 'get'
  })
}

/**
 * 新增申请单
 *
 * 专业在产业图挂接时发起（BR-CHAIN-03）；状态置 pending 待审。
 *
 * @param {Object} data 申请单数据（DimChainApplyCreate）
 * @returns {Promise}
 */
export function addChainApply(data) {
  return request({
    url: '/sztb/org/chainApply',
    method: 'post',
    data: data
  })
}

/**
 * 修改申请单
 *
 * **仅 pending 待审状态可修改**；审批相关字段不可通过本接口改动。
 *
 * @param {Object} data 申请单数据（DimChainApplyUpdate）
 * @returns {Promise}
 */
export function updateChainApply(data) {
  return request({
    url: '/sztb/org/chainApply',
    method: 'put',
    data: data
  })
}

/**
 * 删除申请单
 *
 * 逻辑删除（del_flag=2）；仅 pending 待审状态可删。
 *
 * @param {number} applyId 申请单ID
 * @returns {Promise}
 */
export function delChainApply(applyId) {
  return request({
    url: '/sztb/org/chainApply/' + applyId,
    method: 'delete'
  })
}

/**
 * 审批通过
 *
 * 同事务落地产业链一行 + 环节序列，回填 createdChainId；拟挂行业与环节序列必填。
 *
 * @param {number} applyId 申请单ID
 * @param {string} [reason] 审批意见（可选）
 * @returns {Promise}
 */
export function approveChainApply(applyId, reason) {
  return request({
    url: '/sztb/org/chainApply/approve/' + applyId,
    method: 'post',
    params: { reason: reason }
  })
}

/**
 * 审批驳回
 *
 * **驳回理由必填**，驳回后留痕。
 *
 * @param {number} applyId 申请单ID
 * @param {string} reason 驳回理由（必填）
 * @returns {Promise}
 */
export function rejectChainApply(applyId, reason) {
  return request({
    url: '/sztb/org/chainApply/reject/' + applyId,
    method: 'post',
    params: { reason: reason }
  })
}
