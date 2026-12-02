import request from '@/utils/request'

/**
 * 产业链库
 *
 * 产业链主数据：增删改查（链名+行业代码联合唯一；删除带环节/挂链/申请单守卫）。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询产业链列表
 *
 * 按编码/链名模糊、行业/属性/状态/来源精确查询，只返回未删除的。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.chainCode] 链编码（模糊），如 IC-001
 * @param {string} [query.chainName] 链名（模糊）
 * @param {number} [query.gbId] 行业分类ID（dim_gb_industry.gb_id）
 * @param {string} [query.chainAttr] 属性标签，字典 eval_chain_attr：pillar支柱 / emerging新兴 / normal一般
 * @param {string} [query.chainStatus] 链状态，字典 eval_chain_status：active生效 / inactive停用
 * @param {string} [query.sourceType] 来源，字典 eval_chain_source：office教务处建 / major_apply专业提报
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listChain(query) {
  return request({
    url: '/sztb/org/chain/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询产业链详情
 *
 * @param {number} chainId 产业链ID
 * @returns {Promise} data 为 DimIndustryChainVo（含 linkCount 环节数、majorCount 关联专业数）
 */
export function getChain(chainId) {
  return request({
    url: '/sztb/org/chain/' + chainId,
    method: 'get'
  })
}

/**
 * 新增产业链
 *
 * 链编码留空自动生成 IC-XXX；链名+行业代码联合唯一（BR-CHAIN-01）。
 *
 * @param {Object} data 产业链数据（DimIndustryChainCreate）
 * @returns {Promise}
 */
export function addChain(data) {
  return request({
    url: '/sztb/org/chain',
    method: 'post',
    data: data
  })
}

/**
 * 修改产业链
 *
 * 链编码不可修改；删除标志不可通过本接口改动。
 *
 * @param {Object} data 产业链数据（DimIndustryChainUpdate）
 * @returns {Promise}
 */
export function updateChain(data) {
  return request({
    url: '/sztb/org/chain',
    method: 'put',
    data: data
  })
}

/**
 * 删除产业链
 *
 * 逻辑删除（del_flag=2，审计留痕）；链下有环节、被企业挂接或由申请单落地时拒绝；
 * 删除后链编码不可复用。
 *
 * @param {number} chainId 产业链ID
 * @returns {Promise}
 */
export function delChain(chainId) {
  return request({
    url: '/sztb/org/chain/' + chainId,
    method: 'delete'
  })
}
