import request from '@/utils/request'

/**
 * 样本企业库（模块 01 · T01-5 · BR-ENT-01）
 *
 * 全校共享企业库：增删改查（uscc 唯一；被 COI 比对等引用时拒绝删除）。
 * ⚠ 路径用的是 `enterprise`（不是 `sampleEnterprise`）。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询企业列表
 *
 * 按编码/名称/信用代码模糊、属性/状态/来源精确查询，只返回未删除的。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.entCode] 企业编码（模糊），如 E-001
 * @param {string} [query.entName] 企业名称（模糊）
 * @param {string} [query.uscc] 统一社会信用代码（模糊）
 * @param {string} [query.entAttr] 企业属性，字典 eval_ent_attr：dragon链上龙头 / dragon_support龙头配套 / normal一般
 * @param {string} [query.sourceType] 来源，字典 eval_ent_source：office教务处维护 / import导入 / apply专业申报
 * @param {string} [query.entStatus] 状态，字典 eval_ent_status：active正常 / inactive注销 / pending待核验
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listEnterprise(query) {
  return request({
    url: '/sztb/org/enterprise/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询企业详情
 *
 * @param {number} entId 企业ID
 * @returns {Promise} data 为 DimSampleEnterpriseVo
 */
export function getEnterprise(entId) {
  return request({
    url: '/sztb/org/enterprise/' + entId,
    method: 'get'
  })
}

/**
 * 新增企业
 *
 * **uscc 必填且全局唯一**（BR-ENT-01）；编码留空自动生成 E-XXX。
 *
 * @param {Object} data 企业数据（DimSampleEnterpriseCreate）
 * @returns {Promise}
 */
export function addEnterprise(data) {
  return request({
    url: '/sztb/org/enterprise',
    method: 'post',
    data: data
  })
}

/**
 * 修改企业
 *
 * 企业编码与统一社会信用代码不可修改（COI 比对基准）；删除标志不可通过本接口改动。
 *
 * @param {Object} data 企业数据（DimSampleEnterpriseUpdate）
 * @returns {Promise}
 */
export function updateEnterprise(data) {
  return request({
    url: '/sztb/org/enterprise',
    method: 'put',
    data: data
  })
}

/**
 * 删除企业
 *
 * **物理删除**（表无 del_flag，审计留痕）；被挂链/专家关系/岗位样本/产业证据引用时拒绝。
 *
 * @param {number} entId 企业ID
 * @returns {Promise}
 */
export function delEnterprise(entId) {
  return request({
    url: '/sztb/org/enterprise/' + entId,
    method: 'delete'
  })
}
