import request from '@/utils/request'

/**
 * 查询专家企业关系列表
 *
 * 关系数据供 COI 利益冲突自动比对使用。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.entId] 关联企业ID，0 表示企业未入库
 * @param {string} [query.entNameText] 企业名称文本（模糊），entId=0 时必填
 * @param {number} [query.expertId] 专家ID
 * @param {string} [query.relationType] 关系类型，字典 eval_expert_ent_rel：employment任职 / parttime兼职 / shareholding持股 / cooperation合作
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listExpertRelation(query) {
  return request({
    url: '/sztb/expert/relation/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询专家企业关系详情
 *
 * @param {number} id 关系ID
 * @returns {Promise} data 为 EvalExpertRelationVo
 */
export function getExpertRelation(id) {
  return request({
    url: '/sztb/expert/relation/' + id,
    method: 'get'
  })
}

/**
 * 新增专家企业关系
 *
 * entId=0 表示企业未入库，此时必须填 entNameText；entId>0 时该企业须存在于共享企业库。
 * 同一专家 + 企业 + 关系类型唯一。
 *
 * @param {Object} data 关系数据（EvalExpertRelationBo）
 * @returns {Promise} data 为新增后的 EvalExpertRelationVo
 */
export function addExpertRelation(data) {
  return request({
    url: '/sztb/expert/relation',
    method: 'post',
    data: data
  })
}

/**
 * 修改专家企业关系
 *
 * 改动专家/企业/关系类型时会重新做唯一性校验（排除自身）。
 *
 * @param {Object} data 关系数据（EvalExpertRelationBo）
 * @returns {Promise} data 为修改后的 EvalExpertRelationVo
 */
export function updateExpertRelation(data) {
  return request({
    url: '/sztb/expert/relation',
    method: 'put',
    data: data
  })
}

/**
 * 删除专家企业关系（物理删除）
 *
 * @param {number} id 关系ID
 * @returns {Promise}
 */
export function delExpertRelation(id) {
  return request({
    url: '/sztb/expert/relation/' + id,
    method: 'delete'
  })
}
