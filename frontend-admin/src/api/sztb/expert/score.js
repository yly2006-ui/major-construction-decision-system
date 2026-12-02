import request from '@/utils/request'

/**
 * 查询专家评分列表
 *
 * 专家端流程：COI 申报 → 五维打分（暂存）→ 提交锁定 → 计入汇总。
 * 列表不含五维明细，需要明细请调 getScore。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.assignId] 评审任务ID，一份任务只能有一条评分
 * @param {number} [query.batchId] 评审批次ID
 * @param {number} [query.expertId] 专家ID
 * @param {number} [query.majorId] 被评专业ID
 * @param {string} [query.scoreStatus] 状态，字典 eval_score_status：draft暂存 / submitted已提交 / withdrawn已撤回 / locked已锁定
 * @param {number} [query.submissionId] 提报册ID
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listScore(query) {
  return request({
    url: '/sztb/expert/score/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询专家评分详情（含五维明细）
 *
 * @param {number} scoreId 评分ID
 * @returns {Promise} data 为 EvalScoreVo
 */
export function getScore(scoreId) {
  return request({
    url: '/sztb/expert/score/' + scoreId,
    method: 'get'
  })
}

/**
 * 按评审任务查询评分
 *
 * 专家端进入评分页用它判断是否已评；未评时 data 为 null。
 *
 * @param {number} assignId 评审任务ID
 * @returns {Promise} data 为 EvalScoreVo 或 null
 */
export function getScoreByAssign(assignId) {
  return request({
    url: '/sztb/expert/score/byAssign/' + assignId,
    method: 'get'
  })
}

/**
 * 查询评语字数下限（参数 score.commentMinLength）
 *
 * 评语下限以前写死在前端（MIN_COMMENT=50），参数一改就与后端不一致：
 * 参数调大 → 前端放行、后端拒；参数改 0 取消下限 → 前端仍然拦着不让提交。
 * 改成每次进评分页取一次，后端是唯一真源。
 *
 * @returns {Promise} data = { minLength, unlimited }；minLength=0 表示不设下限
 */
export function getScoreCommentRule() {
  return request({
    url: '/sztb/expert/score/commentRule',
    method: 'get'
  })
}

/**
 * 新增专家评分（存为暂存态）
 *
 * 五维明细（dims）随主表一起提交；总分由服务端按 weights.* 参数加权计算，不接受前端传值。
 * COI 问卷未提交或任务处于冲突锁定态时拒绝。
 *
 * @param {Object} data 评分数据（EvalScoreBo，含 dims 五维明细）
 * @returns {Promise} data 为新增后的 EvalScoreVo
 */
export function addScore(data) {
  return request({
    url: '/sztb/expert/score',
    method: 'post',
    data: data
  })
}

/**
 * 修改专家评分（仅暂存态可改）
 *
 * 传了五维明细则整体重建并重算总分；已提交的拒绝修改。
 *
 * @param {Object} data 评分数据（EvalScoreBo）
 * @returns {Promise} data 为修改后的 EvalScoreVo
 */
export function updateScore(data) {
  return request({
    url: '/sztb/expert/score',
    method: 'put',
    data: data
  })
}

/**
 * 提交专家评分（提交后锁定不可改）
 *
 * 硬校验三项：COI 问卷已提交且任务未处于冲突锁定态、评语不少于 score.commentMinLength 个字、五维评分齐全。
 * 已按 2026-09-17 会议口径收口（不再硬拦，字段保留供页面提示）：
 * 材料引用 commentRef 在 1.0 非必填；材料不完整不再强制「维持原类」。
 * 提交后锁定并联动分配单状态。
 *
 * @param {number} scoreId 评分ID
 * @returns {Promise}
 */
export function submitScore(scoreId) {
  return request({
    url: '/sztb/expert/score/' + scoreId + '/submit',
    method: 'post'
  })
}

/**
 * 删除专家评分（仅暂存态可删）
 *
 * 连带删除五维明细；已提交的不允许删除。
 *
 * @param {number} scoreId 评分ID
 * @returns {Promise}
 */
export function delScore(scoreId) {
  return request({
    url: '/sztb/expert/score/' + scoreId,
    method: 'delete'
  })
}
