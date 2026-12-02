import request from '@/utils/request'

/**
 * 查询冲突处置日志列表
 *
 * 冲突证据一旦写入只能追加更正记录，因此本模块只提供查询与新增，不提供修改/删除。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.actionTaken] 处置动作，字典 eval_conflict_action：locked锁定分配 / re_assigned重派任务 / exempted人工豁免
 * @param {number} [query.assignId] 评审任务ID，可为空（人工发现时可能还没有分配单）
 * @param {number} [query.batchId] 评审批次ID
 * @param {number} [query.expertId] 专家ID
 * @param {number} [query.majorId] 被评专业ID
 * @param {string} [query.matchSource] 命中来源，字典 eval_coi_source：auto_assign分配时自动匹配 / coi_survey问卷申报 / manual人工发现
 * @param {string} [query.matchType] 匹配方式，字典 eval_match_type：uscc统一代码精确匹配 / alias别名模糊匹配
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total；按日志ID倒序
 */
export function listConflictLog(query) {
  return request({
    url: '/sztb/expert/coi/conflict/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询冲突处置日志详情
 *
 * @param {number} id 日志ID
 * @returns {Promise} data 为 EvalConflictLogVo
 */
export function getConflictLog(id) {
  return request({
    url: '/sztb/expert/coi/conflict/' + id,
    method: 'get'
  })
}

/**
 * 新增冲突处置记录
 *
 * actionTaken=exempted 时必须填豁免理由；传 assignId 时自动联动分配单状态。
 * 日志只可追加，不支持修改与删除。
 *
 * @param {Object} data 处置数据（EvalConflictLogBo）
 * @returns {Promise} data 为新增后的 EvalConflictLogVo
 */
export function addConflictLog(data) {
  return request({
    url: '/sztb/expert/coi/conflict',
    method: 'post',
    data: data
  })
}
