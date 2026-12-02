import request from '@/utils/request'

/**
 * 查询评审任务分配列表
 *
 * 一个「专家 × 专业 × 轮次」一条记录，是专家打分的入口单据。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.assignCode] 分配编码（模糊）
 * @param {string} [query.assignStatus] 分配状态，字典 eval_assign_status：assigned待接收 / accepted已接收 / scoring评分中 / submitted已提交 / coi_locked冲突锁定 / exempted人工豁免 / re_assigned已重派 / timeout逾期
 * @param {number} [query.batchId] 评审批次ID
 * @param {string} [query.coiStatus] COI 状态，字典 eval_coi_status：unfilled未申报 / cleared无冲突 / hit命中回避
 * @param {number} [query.collegeId] 学院ID
 * @param {number} [query.expertId] 专家ID
 * @param {string} [query.isFinalFlag] 是否终评（1是 0否）
 * @param {number} [query.majorId] 专业ID
 * @param {number} [query.roundNo] 轮次，默认 1
 * @param {number} [query.submissionId] 被评专业提报册ID
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listReviewAssign(query) {
  return request({
    url: '/sztb/expert/assign/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询评审任务分配详情
 *
 * @param {number} assignId 评审任务ID
 * @returns {Promise} data 为 EvalReviewAssignVo
 */
export function getReviewAssign(assignId) {
  return request({
    url: '/sztb/expert/assign/' + assignId,
    method: 'get'
  })
}

/**
 * 新增评审任务分配
 *
 * 分配编码留空时服务端按 RA-XXXXXX 自动生成；同一批次下专家 + 专业 + 轮次唯一。
 * 分配人与分配时间由服务端记录；COI 以专家自报问卷为准。
 *
 * @param {Object} data 分配数据（EvalReviewAssignBo）
 * @returns {Promise} data 为新增后的 EvalReviewAssignVo
 */
export function addReviewAssign(data) {
  return request({
    url: '/sztb/expert/assign',
    method: 'post',
    data: data
  })
}

/**
 * 修改评审任务分配
 *
 * 分配编码不可改；改动批次/专业/专家/轮次会重新做唯一性校验；分配人与分配时间不接受修改。
 *
 * @param {Object} data 分配数据（EvalReviewAssignBo）
 * @returns {Promise} data 为修改后的 EvalReviewAssignVo
 */
export function updateReviewAssign(data) {
  return request({
    url: '/sztb/expert/assign',
    method: 'put',
    data: data
  })
}

/**
 * 删除评审任务分配（物理删除）
 *
 * 已有 COI 问卷 / 冲突日志 / 评分引用时拒绝删除。
 *
 * @param {number} assignId 评审任务ID
 * @returns {Promise}
 */
export function delReviewAssign(assignId) {
  return request({
    url: '/sztb/expert/assign/' + assignId,
    method: 'delete'
  })
}

/**
 * 撤销评审任务
 *
 * 用于「专家迟迟不交分、又确实等不到」的场景：任务置为「已撤销」并移出终评汇总
 * （is_final_flag=0），此后不再计入专家均分，也不再阻塞「生成审定」的前置校验。
 *
 * 已提交评分的任务不允许撤销（分已产生，撤销会让已评变未评而评分记录还在），
 * 这类场景请走「重派」。撤销理由必填，会落审计留痕。
 *
 * @param {number} assignId 评审任务ID
 * @param {string} reason 撤销理由
 * @returns {Promise}
 */
export function cancelReviewAssign(assignId, reason) {
  return request({
    url: '/sztb/expert/assign/cancel/' + assignId,
    method: 'post',
    data: { reason }
  })
}
