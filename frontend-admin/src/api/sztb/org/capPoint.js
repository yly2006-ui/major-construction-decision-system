import request from '@/utils/request'

/**
 * 能力点主数据（模块 01 · T01-6）
 *
 * 三维映射中间级：增删改查（**1.0 专业自主填写**；专业+能力名联合唯一）。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询能力点列表
 *
 * 按名称模糊、专业/类型/状态精确查询，只返回未删除的。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.capName] 能力点名称（模糊）
 * @param {string} [query.capType] 能力类型，字典 eval_cap_type：知识/技能/素养
 * @param {number} [query.majorId] 归属专业ID（0=暂未归属）
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listCapPoint(query) {
  return request({
    url: '/sztb/org/capPoint/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询能力点详情
 *
 * @param {number} capId 能力点ID
 * @returns {Promise} data 为 DimCapabilityPointVo
 */
export function getCapPoint(capId) {
  return request({
    url: '/sztb/org/capPoint/' + capId,
    method: 'get'
  })
}

/**
 * 新增能力点
 *
 * 1.0 由专业负责人自主新增（sourceType 默认 manual）；专业+能力名联合唯一。
 *
 * @param {Object} data 能力点数据（DimCapabilityPointCreate）
 * @returns {Promise}
 */
export function addCapPoint(data) {
  return request({
    url: '/sztb/org/capPoint',
    method: 'post',
    data: data
  })
}

/**
 * 修改能力点
 *
 * 名称或专业变更时查重；删除标志不可通过本接口改动。
 *
 * @param {Object} data 能力点数据（DimCapabilityPointUpdate）
 * @returns {Promise}
 */
export function updateCapPoint(data) {
  return request({
    url: '/sztb/org/capPoint',
    method: 'put',
    data: data
  })
}

/**
 * 删除能力点
 *
 * 逻辑删除（del_flag=2）；被三维映射引用时拒绝删除。
 *
 * @param {number} capId 能力点ID
 * @returns {Promise}
 */
export function delCapPoint(capId) {
  return request({
    url: '/sztb/org/capPoint/' + capId,
    method: 'delete'
  })
}
