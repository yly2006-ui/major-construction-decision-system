import request from '@/utils/request'

/**
 * 查询专家账号列表
 *
 * 专家账号是评审端登录凭据，随批次创建、评审期结束由定时任务自动停用。
 * 注意：与「专家档案」不同，本接口的账号是登录账号，主键字段为 id。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.accountStatus] 账号状态，字典 eval_expert_account_status：created已建号 / enabled已启用 / disabled已停用 / expired已过期
 * @param {number} [query.batchId] 评审批次ID
 * @param {number} [query.expertId] 专家ID
 * @param {string} [query.loginMode] 登录方式，字典 eval_login_mode：password通用密码 / sms_code验证码（二期）
 * @param {string} [query.loginName] 登录名（模糊），批次内唯一，通常为手机号或专家编码
 * @param {number} [query.userId] 若依用户ID，批量建号后回填
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listExpertAccount(query) {
  return request({
    url: '/sztb/expert/account/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询专家账号详情
 *
 * @param {number} id 账号ID
 * @returns {Promise} data 为 EvalExpertAccountVo
 */
export function getExpertAccount(id) {
  return request({
    url: '/sztb/expert/account/' + id,
    method: 'get'
  })
}

/**
 * 新增专家账号
 *
 * 同一批次内登录名唯一，且一名专家只能有一个账号。
 *
 * @param {Object} data 账号数据（EvalExpertAccountBo）
 * @returns {Promise} data 为新增后的 EvalExpertAccountVo
 */
export function addExpertAccount(data) {
  return request({
    url: '/sztb/expert/account',
    method: 'post',
    data: data
  })
}

/**
 * 批量新增专家账号
 *
 * 评审期批量创建临时账号，一次最多 200 条。
 * 整批全成功或全回滚；逐条复用单条新增规则，并额外自查本次提交内部的登录名/专家重复。
 *
 * @param {Array<Object>} data 账号清单，元素为 EvalExpertAccountBo
 * @returns {Promise} data 为实际创建条数（number）
 */
export function batchAddExpertAccount(data) {
  return request({
    url: '/sztb/expert/account/batch',
    method: 'post',
    data: data
  })
}

/**
 * 修改专家账号
 *
 * 状态改为 enabled 时服务端自动补启用时间，改为 disabled/expired 时自动补停用时间。
 *
 * @param {Object} data 账号数据（EvalExpertAccountBo）
 * @returns {Promise} data 为修改后的 EvalExpertAccountVo
 */
export function updateExpertAccount(data) {
  return request({
    url: '/sztb/expert/account',
    method: 'put',
    data: data
  })
}

/**
 * 删除专家账号（物理删除）
 *
 * @param {number} id 账号ID
 * @returns {Promise}
 */
export function delExpertAccount(id) {
  return request({
    url: '/sztb/expert/account/' + id,
    method: 'delete'
  })
}
