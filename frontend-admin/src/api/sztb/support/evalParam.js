import request from '@/utils/request'

/**
 * 查询参数定义列表
 *
 * @param {Object} query 查询参数
 * @param {string} [query.paramKey] 参数键（模糊）
 * @param {string} [query.paramName] 参数名称（模糊）
 * @param {string} [query.paramGroup] 参数组，字典 eval_param_group（精确）
 * @param {string} [query.status] 状态：0正常 / 1停用（精确）
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listParamDef(query) {
  return request({
    url: '/sztb/param/def/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询参数定义详情
 *
 * @param {number} paramId 参数ID
 * @returns {Promise} data 为 EvalParamDefVo
 */
export function getParamDef(paramId) {
  return request({
    url: '/sztb/param/def/' + paramId,
    method: 'get'
  })
}

/**
 * 新增参数定义
 *
 * 参数键全局唯一；参数组与值类型必须在字典内。
 *
 * @param {Object} data 参数定义数据（EvalParamDefBo）
 * @returns {Promise} data 为新增后的 EvalParamDefVo
 */
export function addParamDef(data) {
  return request({
    url: '/sztb/param/def',
    method: 'post',
    data: data
  })
}

/**
 * 修改参数定义
 *
 * 参数键不可修改（被参数值与变更历史引用），如需变更请停用后新建。
 *
 * @param {Object} data 参数定义数据（EvalParamDefBo）
 * @returns {Promise} data 为修改后的 EvalParamDefVo
 */
export function updateParamDef(data) {
  return request({
    url: '/sztb/param/def',
    method: 'put',
    data: data
  })
}

/**
 * 删除参数定义
 *
 * 该参数下已有参数值或变更历史时拒绝删除，避免产生孤儿数据；如需停用请改状态。
 *
 * @param {number} paramId 参数ID
 * @returns {Promise}
 */
export function delParamDef(paramId) {
  return request({
    url: '/sztb/param/def/' + paramId,
    method: 'delete'
  })
}

/**
 * 查询参数值列表（含历史版本）
 *
 * @param {Object} query 查询参数
 * @param {number} [query.paramId] 参数ID
 * @param {string} [query.paramKey] 参数键
 * @param {number} [query.yearId] 学年ID，0 表示全局兜底
 * @param {number} [query.batchId] 批次ID，0 表示不绑定批次
 * @param {string} [query.isCurrent] 是否当前生效（1是 0否）
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total；按主键倒序
 */
export function listParamValue(query) {
  return request({
    url: '/sztb/param/value/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询参数版本历史
 *
 * 按参数键 + 学年/批次作用域返回全部历史版本，最新在前。
 * 取值优先级：批次级 > 学年级 > 全局。
 *
 * @param {Object} params 查询参数
 * @param {string} params.paramKey 参数键（必填），如 weights.ruleScoreWeight
 * @param {number} [params.yearId] 学年ID
 * @param {number} [params.batchId] 批次ID
 * @returns {Promise} data 直接是数组（EvalParamValueVo[]），没有分页，不要取 res.data.rows
 */
export function listParamValueHistory(params) {
  return request({
    url: '/sztb/param/value/history',
    method: 'get',
    params: params
  })
}

/**
 * 变更参数值（版本化）
 *
 * 旧版本退役、新版本生效，不原地改值。
 * 1.0 收口：不做二级审批校验，审批人字段可空，传了原样落库（2.0 预留）。
 *
 * @param {Object} data 变更数据（ParamValueChangeBo）
 * @returns {Promise} data 为生效后的 EvalParamValueVo
 */
export function changeParamValue(data) {
  return request({
    url: '/sztb/param/value/change',
    method: 'post',
    data: data
  })
}
