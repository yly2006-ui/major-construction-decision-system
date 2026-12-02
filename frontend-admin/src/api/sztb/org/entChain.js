import request from '@/utils/request'

/**
 * 企业挂链（模块 01 · BR-CHAIN-04）
 *
 * 企业×产业链×环节三元挂接：环节必须属于所选链（逻辑外键校验）。
 * `linkId=0` 表示仅到链、未指定环节。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询挂链关系列表
 *
 * 按企业/产业链/环节精确查询。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.entId] 企业ID（dim_sample_enterprise.ent_id）
 * @param {number} [query.chainId] 产业链ID（dim_industry_chain.chain_id）
 * @param {number} [query.linkId] 所在环节ID（0=仅到链、未指定环节）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listEntChain(query) {
  return request({
    url: '/sztb/org/entChain/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询挂链关系详情
 *
 * @param {number} id 关联ID
 * @returns {Promise} data 为 DimEnterpriseChainVo
 */
export function getEntChain(id) {
  return request({
    url: '/sztb/org/entChain/' + id,
    method: 'get'
  })
}

/**
 * 新增挂链关系
 *
 * linkId=0 表示仅到链；三元组唯一；环节必须属于所选链。
 *
 * @param {Object} data 挂链数据（DimEnterpriseChainCreate）
 * @returns {Promise}
 */
export function addEntChain(data) {
  return request({
    url: '/sztb/org/entChain',
    method: 'post',
    data: data
  })
}

/**
 * 修改挂链关系
 *
 * 三元组变更时查重；环节必须属于所选链。
 *
 * @param {Object} data 挂链数据（DimEnterpriseChainUpdate）
 * @returns {Promise}
 */
export function updateEntChain(data) {
  return request({
    url: '/sztb/org/entChain',
    method: 'put',
    data: data
  })
}

/**
 * 删除挂链关系
 *
 * 逻辑删除（del_flag=2），审计留痕。
 *
 * @param {number} id 关联ID
 * @returns {Promise}
 */
export function delEntChain(id) {
  return request({
    url: '/sztb/org/entChain/' + id,
    method: 'delete'
  })
}
