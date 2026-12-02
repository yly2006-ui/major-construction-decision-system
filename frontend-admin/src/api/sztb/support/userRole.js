import request from '@/utils/request'

/**
 * 用户与角色总览（支撑管理）
 *
 * 「用户与角色」总览页（角色卡矩阵 / 用户↔角色绑定关系表 / 角色→用户反向统计）
 * 三块内容共用的只读聚合查询。
 *
 * 分页信封：**聚合对象**（不是分页列表），响应体是 `{code, msg, data: [...]}`，
 * 取 `res.data`（数组）。不是平铺的 `res.rows`，也不要按 `res.data.rows` 解析。
 */

/**
 * 用户 ↔ 角色绑定关系全量查询
 *
 * 一行 = 一个 (用户, 角色) 组合；一人多角色出多行，页面按 userId 聚合成角色标签组。
 * 含 sys_user_ext 学院 / 专业绑定（后端已回填名称）。
 * 超管（admin）无显式授权行、不在结果内——账号全集走若依用户管理 CRUD。
 *
 * 角色卡人数 / 反向统计均由本列表在前端聚合，不要另调接口拼数。
 *
 * @returns {Promise} data 为 UserRoleBindingVo[]：
 *   userId / userName / displayName 用户三件套（displayName 已做 nick_name → user_name 回落）；
 *   roleId / roleKey / roleName 角色三件套（roleKey 如 school_leader / academic / eval_admin）；
 *   collegeId / collegeName / majorId / majorName 学院·专业绑定（未绑定为 null）；
 *   status 账号状态（'0' 正常 / '1' 停用）；createTime 绑定生效时间（账号建立时间）
 */
export function listUserRoleBindings() {
  return request({
    url: '/sztb/support/user-role/bindings',
    method: 'get'
  })
}
