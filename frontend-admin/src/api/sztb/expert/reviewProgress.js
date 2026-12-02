import request from '@/utils/request'

/**
 * 批次评审进度（模块 05 · 页面 P11a）
 *
 * 给教务处看的运营视图：某个批次下评审任务推进到哪、谁还没交、谁已经逾期。
 * 与驾驶舱的「评审进度摘要」是两回事 —— 那边是**全局/学年概览**给大屏看，
 * 这边是**单批次逐条催办**。
 *
 * 分页信封：本接口是**聚合对象**（不是分页列表），响应体 `{code,msg,data:<Vo>}`
 * —— 取 `res.data`，**不要按 `res.data.rows` 解析**。
 */

/**
 * 查询批次评审进度
 *
 * ⚠️ 口径（画进度条/算占比时务必照此）：
 * - `total = done + pending`（三者不要相加）；
 * - `overdue` 是 **`pending` 的子集**（已逾期仍未提交的那部分），
 *   **不是并列项** —— 拿它和 pending 相加会重复计数。
 * - 明细 `perTask` 上限 500 条；需要真正的翻页请改走
 *   `/sztb/expert/assign/list?batchId=xxx`（支持分页 + 名称回填）。
 *
 * @param {number} batchId 批次ID
 * @returns {Promise} data 为 BatchReviewProgressVo：
 *   batchId 批次ID；batchCode 批次号（如 B-2026-2027）；batchName 批次规范名；
 *   stage 批次当前阶段 dict:eval_batch_stage；
 *   overall { total 任务总数, done 已完成(assign_status=submitted),
 *             pending 待评(total-done，**含已逾期部分**), overdue 已逾期未提交(**pending 的子集**) }；
 *   overdueExperts[] 逾期未提交的任务（含专家姓名，供催办）：
 *     assignId / assignCode / expertId / expertName / deadlineAt 评分截止时间；
 *   perTask[] 任务明细（上限 500 条）：
 *     assignId / assignCode / expertId / expertName / majorId / majorName /
 *     coiStatus dict:eval_coi_status / assignStatus dict:eval_assign_status /
 *     submitted 是否已提交（= assignStatus==='submitted' 的布尔冗余，画勾叉更省事）/ deadlineAt
 */
export function getBatchReviewProgress(batchId) {
  return request({
    url: '/sztb/review/progress/' + batchId,
    method: 'get'
  })
}
