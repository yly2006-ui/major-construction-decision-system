import request from '@/utils/request'

/**
 * 指标字典（模块 01 · BR-DICT-02）
 *
 * **全系统指标口径唯一登记处**：增删改查（编码全局唯一；被导入数据引用时拒绝删除）。
 * `refParamKey` 指向 `eval_param_def.param_key`（B 线参数表只读引用）。
 *
 * 分页信封：平铺 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`。
 */

/**
 * 查询指标列表
 *
 * 按编码/名称模糊、方向/来源/状态精确查询，只返回未删除的。
 *
 * ★ 后端 2026-10-05 起：`componentCode` 已废弃（接口不收也不返回），归属页面 `pageCode`
 *   改由指标编码前缀在**服务端**判定（enroll. → P07 / employ. → P08 …）。
 *   ⚠ 本接口**没有 pageCode 查询参数** —— 要按图取指标，只能拉全量后在前端按 `Vo.pageCode`
 *   过滤（见 utils/mjuTrend.js#buildTrend 与 composables/useMajorTrend.js）。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.indicatorCode] 指标编码（模糊），如 enroll.completeRate
 * @param {string} [query.indicatorName] 指标名称（模糊）
 * @param {string} [query.direction] 方向，字典 eval_direction：up越大越好 / down越小越好
 * @param {string} [query.dataSource] 数据来源，字典 eval_data_source
 * @param {string} [query.status] 状态（0正常 1停用）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @param {boolean} [silent=false] 传 true 时加 `headers: { silent: true }`，吞掉全局错误提示。
 *   ★ 本接口受 `sztb:indicator:list` 保护，只授给 school_leader / college_admin / academic；
 *     major_leader 与 review_expert 都没有 ⇒ P07/P08/S01 取指标口径时要允许它失败。
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listIndicator(query, silent = false) {
  return request({
    url: '/sztb/org/indicator/list',
    method: 'get',
    params: query,
    headers: silent ? { silent: true } : {}
  })
}

/**
 * 查询指标详情
 *
 * @param {number} indicatorId 指标ID
 * @returns {Promise} data 为 DimIndicatorVo
 */
export function getIndicator(indicatorId) {
  return request({
    url: '/sztb/org/indicator/' + indicatorId,
    method: 'get'
  })
}

/**
 * 新增指标
 *
 * 指标编码全局唯一；refParamKey 指向 eval_param_def.param_key（B 线参数表只读引用）。
 *
 * @param {Object} data 指标数据（DimIndicatorCreate）
 * @returns {Promise}
 */
export function addIndicator(data) {
  return request({
    url: '/sztb/org/indicator',
    method: 'post',
    data: data
  })
}

/**
 * 修改指标
 *
 * 指标编码不可修改（被导入数据与红线参数引用）；删除标志不可通过本接口改动。
 *
 * @param {Object} data 指标数据（DimIndicatorUpdate）
 * @returns {Promise}
 */
export function updateIndicator(data) {
  return request({
    url: '/sztb/org/indicator',
    method: 'put',
    data: data
  })
}

/**
 * 删除指标
 *
 * 逻辑删除（del_flag=2，审计留痕）；被导入行数据引用时拒绝删除；
 * **删除后指标编码不可复用**。
 *
 * @param {number} indicatorId 指标ID
 * @returns {Promise}
 */
export function delIndicator(indicatorId) {
  return request({
    url: '/sztb/org/indicator/' + indicatorId,
    method: 'delete'
  })
}
