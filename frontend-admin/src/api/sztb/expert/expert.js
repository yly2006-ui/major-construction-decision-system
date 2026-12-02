import request from '@/utils/request'

/**
 * 查询专家档案列表
 *
 * 只返回未删除的专家（del_flag=2 已过滤）。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.expertCode] 专家编码（模糊）
 * @param {string} [query.expertName] 姓名（模糊）
 * @param {string} [query.expertStatus] 状态，字典 eval_expert_status：active启用 / inactive停用 / blacklist黑名单
 * @param {string} [query.expertType] 专家类型，字典 eval_expert_type：academic校内学术 / industry产业 / peer兄弟院校
 * @param {string} [query.orgName] 所在单位/学校（模糊）
 * @param {string} [query.sourceType] 来源，字典 eval_data_source，默认 manual
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listExpert(query) {
  return request({
    url: '/sztb/expert/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询专家档案详情
 *
 * @param {number} expertId 专家ID
 * @returns {Promise} data 为 EvalExpertVo；专家不存在或已删除时返回业务错误
 */
export function getExpert(expertId) {
  return request({
    url: '/sztb/expert/' + expertId,
    method: 'get'
  })
}

/**
 * 新增专家档案
 *
 * expertCode 留空时服务端按 EXP-XXX 自动生成；专家类型必填且须在字典内。
 *
 * @param {Object} data 专家数据（EvalExpertBo）
 * @returns {Promise} data 为新增后的 EvalExpertVo
 */
export function addExpert(data) {
  return request({
    url: '/sztb/expert',
    method: 'post',
    data: data
  })
}

/**
 * 修改专家档案
 *
 * 专家编码不可修改；删除标志不可通过本接口改动。
 *
 * @param {Object} data 专家数据（EvalExpertBo）
 * @returns {Promise} data 为修改后的 EvalExpertVo
 */
export function updateExpert(data) {
  return request({
    url: '/sztb/expert',
    method: 'put',
    data: data
  })
}

/**
 * 删除专家档案（逻辑删除 del_flag=2）
 *
 * 已参与评审或存在企业关系的专家会拒绝删除，需改为停用。
 *
 * @param {number} expertId 专家ID
 * @returns {Promise}
 */
export function delExpert(expertId) {
  return request({
    url: '/sztb/expert/' + expertId,
    method: 'delete'
  })
}
