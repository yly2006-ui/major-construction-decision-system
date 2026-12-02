import request from '@/utils/request'

/**
 * 计算规则分
 *
 * 以最新快照为输入，五维加权（权重走 weights.* 参数）；一册只保留一条计算留痕。
 * 流程：冻结快照 → 计算规则分 → 生成审定 → 双闸门审核 → 教务处审定通过。
 *
 * @param {number} submissionId 提报册ID
 * @returns {Promise} data 为 EvalRuleScoreVo
 */
export function calcRuleScore(submissionId) {
  return request({
    url: '/sztb/verdict/rule/calc/' + submissionId,
    method: 'post'
  })
}

/**
 * 查询规则分列表
 *
 * @param {Object} query 查询参数
 * @param {number} [query.batchId] 批次ID
 * @param {number} [query.submissionId] 提报册ID
 * @param {number} [query.majorId] 专业ID
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listRuleScore(query) {
  return request({
    url: '/sztb/verdict/rule/list',
    method: 'get',
    params: query
  })
}

/**
 * 生成审定记录
 *
 * 加权汇总（规则分/专家均分比例走参数）→ 按加权分对照分界线划三类 → 系统建议类别。
 *
 * @param {number} submissionId 提报册ID
 * @returns {Promise} data 为 EvalVerdictVo
 */
export function generateVerdict(submissionId) {
  return request({
    url: '/sztb/verdict/generate/' + submissionId,
    method: 'post'
  })
}

/**
 * 查询审定记录列表
 *
 * @param {Object} query 查询参数
 * @param {number} [query.batchId] 批次ID
 * @param {number} [query.majorId] 专业ID
 * @param {number} [query.submissionId] 提报册ID
 * @param {string} [query.verdictStatus] 状态，字典 eval_verdict_status：draft待审 / college_audit学院审核中 / cross_audit交叉审核中 / office_audit教务处审定中 / approved已审定 / published已发布
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listVerdict(query) {
  return request({
    url: '/sztb/verdict/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询审定详情
 *
 * 含加权分依据、系统建议与最终类别。
 *
 * @param {number} verdictId 审定记录ID
 * @returns {Promise} data 为 EvalVerdictVo
 */
export function getVerdict(verdictId) {
  return request({
    url: '/sztb/verdict/' + verdictId,
    method: 'get'
  })
}

/**
 * 提交闸门审核
 *
 * 会议口径两层：college 学院初审通过后进教务处审定；office 审定通过即完成。
 * 可在 formalCheckJson 里携带 {"finalCategory":"xx","adjustReason":"xx"} 调整类别（调整必填理由）。
 *
 * @param {Object} data 审核留痕（WfVerdictAuditBo）
 * @returns {Promise}
 */
export function auditVerdictGate(data) {
  return request({
    url: '/sztb/verdict/gate/audit',
    method: 'post',
    data: data
  })
}

/**
 * 批量提交闸门审核
 *
 * 与单条 `auditVerdictGate` **同一套校验**（闸门顺序、学院初审限本院、并发幂等），
 * 只是把「逐条点」收成「一次点一批」：闸门类型 / 结论 / 意见**整批共享**，
 * 逐条变的只有 verdictIds。
 *
 * ★ 逐单独立事务、**允许部分成功**：某单失败只记该单原因，不影响其余单
 *   （本院册子里混进一条别院的，其余照常通过）。⇒ 返回体不是单一成败，而是
 *   `{ total, successCount, failCount, results: [{ verdictId, success, message }] }`，
 *   调用方必须把 failCount / results 展示出来，不能只看 promise 有没有 reject。
 * ★ 单批上限 50 条（后端 `WfVerdictAuditBatchBo.MAX_BATCH_SIZE`），超限整批拒绝（400）。
 * ★ **不支持调整最终类别**：教务处审定的改判要逐条填理由，理由无法整批共享，
 *   带了 finalCategory 后端直接报错（不静默忽略）。要改判请走单条 `auditVerdictGate`。
 * ★ 后端把影响面放大（一次最多过 50 册），调用方应在提交前把本批条数与涉及专业
 *   回显给用户确认。
 *
 * @param {Object} data 批量提交入参（WfVerdictAuditBatchBo）
 * @param {number[]} data.verdictIds 审定记录ID列表（服务端按 ID 去重后保序处理）
 * @param {string} data.gateType 闸门，字典 eval_gate_type（college / office）
 * @param {string} data.auditResult 结果，字典 eval_audit_result（pass / reject），整批同一结论
 * @param {string} [data.reason] 退回/审核意见（退回必填），整批共用一条
 * @returns {Promise} data 为 WfVerdictAuditBatchResultVo
 */
export function auditVerdictGateBatch(data) {
  return request({
    url: '/sztb/verdict/gate/auditBatch',
    method: 'post',
    data: data
  })
}

/**
 * 查询闸门留痕
 *
 * @param {number} verdictId 审定记录ID
 * @returns {Promise} data 直接是数组（WfVerdictAuditVo[]），没有分页，不要取 res.data.rows
 */
export function listVerdictGate(verdictId) {
  return request({
    url: '/sztb/verdict/gate/' + verdictId,
    method: 'get'
  })
}
