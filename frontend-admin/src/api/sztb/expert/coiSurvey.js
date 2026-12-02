import request from '@/utils/request'

/**
 * 查询 COI 利益冲突申报问卷列表
 *
 * COI 双防线第一道：四项强制申报，任一为「是」即命中并生成明细。列表不含命中明细。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.assignId] 评审任务ID，一个任务只能有一份问卷
 * @param {number} [query.batchId] 评审批次ID
 * @param {string} [query.declareAvoid] 是否主动申报回避（1是 0否）
 * @param {number} [query.expertId] 专家ID
 * @param {string} [query.hitFlag] 是否任一项命中（1是 0否），由四项自动推导
 * @param {number} [query.majorId] 被评专业ID
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listCoiSurvey(query) {
  return request({
    url: '/sztb/expert/coi/survey/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询 COI 问卷详情（含命中明细）
 *
 * @param {number} surveyId 问卷ID
 * @returns {Promise} data 为 EvalCoiSurveyVo
 */
export function getCoiSurvey(surveyId) {
  return request({
    url: '/sztb/expert/coi/survey/' + surveyId,
    method: 'get'
  })
}

/**
 * 按评审任务查询 COI 问卷（含命中明细）
 *
 * 专家端进入评分前用它判断问卷是否已提交。
 * 注意：未申报时后端返回失败响应，会触发全局错误提示；
 * 若页面只是「探测是否已申报」，建议改用 listCoiSurvey({ assignId }) 判断条数。
 *
 * @param {number} assignId 评审任务ID
 * @returns {Promise} data 为 EvalCoiSurveyVo
 */
export function getCoiSurveyByAssign(assignId) {
  return request({
    url: '/sztb/expert/coi/survey/byAssign/' + assignId,
    method: 'get'
  })
}

/**
 * 新增 COI 问卷
 *
 * 四项（本校毕业/合作企业任职/近三年横向课题/师生关系）必须明确选择是或否；
 * 专家/专业/批次从分配单带出；任一为「是」自动生成命中明细（hits）。
 *
 * @param {Object} data 问卷数据（EvalCoiSurveyBo，含 hits 命中明细）
 * @returns {Promise} data 为新增后的 EvalCoiSurveyVo
 */
export function addCoiSurvey(data) {
  return request({
    url: '/sztb/expert/coi/survey',
    method: 'post',
    data: data
  })
}

/**
 * 修改 COI 问卷（仅未提交时允许）
 *
 * 会整体重建命中明细。
 *
 * @param {Object} data 问卷数据（EvalCoiSurveyBo）
 * @returns {Promise} data 为修改后的 EvalCoiSurveyVo
 */
export function updateCoiSurvey(data) {
  return request({
    url: '/sztb/expert/coi/survey',
    method: 'put',
    data: data
  })
}

/**
 * 提交 COI 问卷（提交后锁定不可再改）
 *
 * 提交后据是否命中联动分配单的 COI 状态。
 *
 * @param {number} surveyId 问卷ID
 * @returns {Promise}
 */
export function submitCoiSurvey(surveyId) {
  return request({
    url: '/sztb/expert/coi/survey/' + surveyId + '/submit',
    method: 'post'
  })
}

/**
 * 查询本人待申报 COI 的评审任务（问卷缺失或未提交）
 *
 * 给「一屏多专业、一次提交」的批量申报页用：已提交问卷的任务不会出现在清单里。
 *
 * @param {Object} [query] 查询参数
 * @param {number} [query.expertId] 专家ID；留空即当前登录账号绑定的专家（专家端一律留空）
 * @returns {Promise} data 为 EvalCoiPendingVo 数组（含 batchName / majorName）
 */
export function listCoiPending(query) {
  return request({
    url: '/sztb/expert/coi/survey/pending',
    method: 'get',
    params: query
  })
}

/**
 * 批量申报并提交 COI 问卷（一次录入多个任务）
 *
 * 落库仍是一个任务一份问卷、各自提交后锁定并写审计，证据链不合并。
 * 四项按任务分别给值——合作企业/师生关系/横向课题都指向具体被评专业，不能跨专业套用。
 * 已提交过的任务返回 result=skipped 而不报错。
 *
 * @param {Array<Object>} items 待申报项：[{ assignId, qGraduate, qEnterprise, qProject, qStudent, declareAvoid }]
 * @returns {Promise} data 为 [{ assignId, surveyId, result, message }]
 */
export function batchCoiSurvey(items) {
  return request({
    url: '/sztb/expert/coi/survey/batch',
    method: 'post',
    data: { items }
  })
}

/**
 * 删除 COI 问卷（级联删除命中明细）
 *
 * 已提交的不允许删除。
 *
 * @param {number} surveyId 问卷ID
 * @returns {Promise}
 */
export function delCoiSurvey(surveyId) {
  return request({
    url: '/sztb/expert/coi/survey/' + surveyId,
    method: 'delete'
  })
}
