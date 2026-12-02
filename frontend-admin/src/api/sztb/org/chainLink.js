import request from '@/utils/request'

/**
 * 产业链环节（模块 01 · BR-CHAIN-02）
 *
 * 环节序列：增删改查（同链内环节名唯一；被企业挂链的环节拒绝删除）。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询环节列表
 *
 * 按产业链精确、环节名模糊查询，按 link_order 升序返回。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.chainId] 产业链ID（精确）
 * @param {string} [query.linkName] 环节名称（模糊）
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listChainLink(query) {
  return request({
    url: '/sztb/org/chainLink/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询环节详情
 *
 * @param {number} linkId 环节ID
 * @returns {Promise} data 为 DimChainLinkVo
 */
export function getChainLink(linkId) {
  return request({
    url: '/sztb/org/chainLink/' + linkId,
    method: 'get'
  })
}

/**
 * 新增环节
 *
 * 同链内环节名唯一；新增后同步产业链环节数冗余计数。
 *
 * @param {Object} data 环节数据（DimChainLinkCreate）
 * @returns {Promise}
 */
export function addChainLink(data) {
  return request({
    url: '/sztb/org/chainLink',
    method: 'post',
    data: data
  })
}

/**
 * 修改环节
 *
 * **环节不允许变更所属产业链**；删除标志不可通过本接口改动。
 *
 * @param {Object} data 环节数据（DimChainLinkUpdate）
 * @returns {Promise}
 */
export function updateChainLink(data) {
  return request({
    url: '/sztb/org/chainLink',
    method: 'put',
    data: data
  })
}

/**
 * 删除环节
 *
 * 逻辑删除（del_flag=2，审计留痕）；被企业挂接的环节拒绝删除。
 *
 * @param {number} linkId 环节ID
 * @returns {Promise}
 */
export function delChainLink(linkId) {
  return request({
    url: '/sztb/org/chainLink/' + linkId,
    method: 'delete'
  })
}
