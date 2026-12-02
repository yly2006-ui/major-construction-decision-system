import request from '@/utils/request'

/**
 * 学年管理（模块 02 · T02-1 · BR-ACAD-01）
 *
 * 全局时间轴：学年主时钟 is_current 切换，档案永久保留不可删。
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 主时钟切换是独立动作（setCurrent），不走修改接口。
 *
 * 分页信封：本模块 Controller 继承若依 BaseController 并直接返回 TableDataInfo，
 * 所以响应是**平铺**形态 `{code,msg,rows,total}` —— 取 `res.rows` / `res.total`
 * （不是 B 线的 `res.data.rows`）。若依的 request 拦截器原样返回 body。
 */

/**
 * 查询学年列表
 *
 * @param {Object} query 查询参数
 * @param {string} [query.yearCode] 学年号，如 2026-2027
 * @param {string} [query.yearName] 学年显示名（模糊）
 * @param {string} [query.yearStatus] 学年状态，字典 eval_year_status：plan规划 / running进行 / closed已归档
 * @param {number} [query.pageNum] 页码，默认 1
 * @param {number} [query.pageSize] 每页条数，默认 10
 * @param {Object} [options] 可选设置
 * @param {boolean} [options.silent=false] 静默模式：无权限/失败时不弹全局报错（同 option 接口）
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listSchoolYear(query, { silent = false } = {}) {
  return request({
    url: '/sztb/batch/schoolYear/list',
    method: 'get',
    params: query,
    headers: silent ? { silent: true } : undefined
  })
}

/**
 * 查询学年下拉列表（顶部学年切换器 / 各页学年筛选用）
 *
 * 后端 `/sztb/batch/schoolYear/option` —— **不分页全量下发**，只含 yearId 与 yearCode，
 * 按学年号升序（由小到大）。是专为「切换器 / 筛选框」设计的接口，
 * 比 list 接口更轻（不带状态、时间、审计字段）。
 *
 * ★ 信封与 list 不同：本接口返回 `R<List<EvalSchoolYearOptionVo>>`，
 *   数组在 **`res.data`**（不是平铺的 res.rows，也不是 res.data.rows）。
 *
 * ★ 权限：仍要求 `sztb:schoolYear:list`（与 list 相同）。实测生产库该权限串只授权了
 *   academic / college_admin / dean / school_leader —— `major_leader`、`review_expert`
 *   调本接口会 403。store 侧对此做了静默降级，不弹全局报错。
 *
 * @param {Object} [options] 可选设置
 * @param {boolean} [options.silent=false] 静默模式：无权限/失败时不弹全局报错
 *   （学年切换器属于「尽力而为」的旁路，`major_leader` / `review_expert` 无此权限，
 *    探测时应传 true，否则每次进页面都会弹两个红色提示）
 * @returns {Promise} data 为数组 [{ yearId, yearCode }]，如 [{ yearId: 1, yearCode: '2026-2027' }]
 */
export function optionSchoolYear({ silent = false } = {}) {
  return request({
    url: '/sztb/batch/schoolYear/option',
    method: 'get',
    headers: silent ? { silent: true } : undefined
  })
}

/**
 * 查询学年详情
 *
 * @param {number} yearId 学年ID
 * @returns {Promise} data 为 EvalSchoolYearVo
 */
export function getSchoolYear(yearId) {
  return request({
    url: '/sztb/batch/schoolYear/' + yearId,
    method: 'get'
  })
}

/**
 * 新增学年
 *
 * 学年号格式 YYYY-YYYY 且全局唯一（BR-ACAD-01）；
 * 新增的学年一律不是当前学年，需切换请调用 setCurrentSchoolYear。
 *
 * @param {Object} data 学年数据（EvalSchoolYearCreate）
 * @returns {Promise}
 */
export function addSchoolYear(data) {
  return request({
    url: '/sztb/batch/schoolYear',
    method: 'post',
    data: data
  })
}

/**
 * 修改学年
 *
 * 学年号与是否当前学年不可改（前者是唯一键，后者走 setCurrent）。
 *
 * @param {Object} data 学年数据（EvalSchoolYearUpdate）
 * @returns {Promise}
 */
export function updateSchoolYear(data) {
  return request({
    url: '/sztb/batch/schoolYear',
    method: 'put',
    data: data
  })
}

/**
 * 切换当前学年（全局主时钟）
 *
 * 先把原当前学年清零再置一，同事务完成，保证全局唯一为 1（BR-ACAD-01）；
 * 已归档学年不可设为当前。
 *
 * @param {number} yearId 目标学年ID
 * @returns {Promise}
 */
export function setCurrentSchoolYear(yearId) {
  return request({
    url: '/sztb/batch/schoolYear/setCurrent/' + yearId,
    method: 'post'
  })
}
