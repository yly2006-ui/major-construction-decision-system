import request from '@/utils/request'

/**
 * 查询审计日志列表
 *
 * 审计日志只可追加，应用层不开放修改与删除入口，因此本模块只有查询接口。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.action] 动作，命名规则 {资源}.{动作}
 * @param {number} [query.bizId] 业务对象ID
 * @param {string} [query.bizModule] 业务模块，字典 eval_biz_module：fill / review / verdict / list / decision / import / param / file / auth
 * @param {string} [query.bizType] 业务对象类型
 * @param {number} [query.operatorUserId] 操作人用户ID
 * @param {string} [query.sensitiveFlag] 是否敏感操作（1是 0否）；敏感操作含清单锁定/参数变更/数据重导/逆迁移
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total；按操作时间倒序
 */
export function listBizAuditLog(query) {
  return request({
    url: '/sztb/audit/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询审计日志详情
 *
 * 含变更前/后 JSON 快照。
 *
 * @param {number} id 日志ID
 * @returns {Promise} data 为 BizAuditLogVo
 */
export function getBizAuditLog(id) {
  return request({
    url: '/sztb/audit/' + id,
    method: 'get'
  })
}
