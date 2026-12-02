import request from '@/utils/request'

/**
 * 批次参评专业范围（模块 02 · T02-5）
 *
 * 本批次哪些专业参评：填报进度分母与台账过滤基数，**只能在筹备期调整**。
 * 范围行无 del_flag，排除某专业用 `inScopeFlag=0`，**不提供删除接口**。
 *
 * 分页信封：本模块 Controller 直接返回 TableDataInfo，响应**平铺** `{code,msg,rows,total}`
 * —— 取 `res.rows` / `res.total`（不是 B 线的 `res.data.rows`）。
 */

/**
 * 查询参评专业范围列表
 *
 * 批次/学年/专业/学院/是否纳入/五类结论精确查询；按学院与专业升序。
 *
 * ★ 学年作用域（yearScope）：未显式传 `yearId` 时自动跟随顶部学年切换器；
 *   要全部学年请显式传 `yearId: null`。注意批次内查询通常已传 `batchId`，
 *   此时 `yearId` 是冗余过滤条件，两者需一致。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.batchId] 批次ID（精确）
 * @param {number} [query.yearId] 学年ID（冗余列；不传=跟随顶部切换器，null=全部）
 * @param {number} [query.majorId] 专业ID（精确，用于回溯某专业的跨批次历史）
 * @param {number} [query.collegeId] 学院ID（冗余列，学院台账过滤）
 * @param {string} [query.inScopeFlag] 是否纳入本批次评审（1是 0否）
 * @param {string} [query.prevCategory] 上学年五类结论，字典 eval_verdict_category
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listBatchMajor(query) {
  return request({
    url: '/sztb/batch/batchMajor/list',
    method: 'get',
    params: query,
    yearScope: true
  })
}

/**
 * 查询范围行详情
 *
 * @param {number} id 范围行主键
 * @returns {Promise} data 为 EvalBatchMajorVo
 */
export function getBatchMajor(id) {
  return request({
    url: '/sztb/batch/batchMajor/' + id,
    method: 'get'
  })
}

/**
 * 新增范围行
 *
 * 批次须处于筹备期；学年与学院由服务端从批次与专业档案冗余带出；(批次,专业) 唯一。
 *
 * @param {Object} data 范围行数据（EvalBatchMajorCreate）
 * @returns {Promise}
 */
export function addBatchMajor(data) {
  return request({
    url: '/sztb/batch/batchMajor',
    method: 'post',
    data: data
  })
}

/**
 * 修改范围行
 *
 * 批次须处于筹备期；**批次与专业不可改**；排除某专业用 `inScopeFlag=0`，不用删除。
 *
 * @param {Object} data 范围行数据（EvalBatchMajorUpdate）
 * @returns {Promise}
 */
export function updateBatchMajor(data) {
  return request({
    url: '/sztb/batch/batchMajor',
    method: 'put',
    data: data
  })
}

/**
 * 按专业档案生成参评范围
 *
 * 取 `org_major` 中未删除且参评标记为 1 的专业批量落范围行；
 * 已存在的跳过，**可重复执行（幂等）**；仅筹备期可生成。
 *
 * @param {number} batchId 批次ID
 * @returns {Promise} data 为 EvalBatchScopeGenerateVo：
 *   batchId 批次ID；generated 本次新增行数；skipped 本次跳过行数；total 生成后该批次范围行总数
 */
export function generateBatchScope(batchId) {
  return request({
    url: '/sztb/batch/batchMajor/scope/generate/' + batchId,
    method: 'post'
  })
}

/**
 * 回填上学年五类结论
 *
 * 滞回带输入（BR-VERDICT-03），**1.0 仅预留不消费**；
 * 按 (批次,专业) 逐条定位，有一条对不上即整笔回滚。
 *
 * @param {Object} data 回填数据（EvalBatchPrevCategoryUpdate）
 * @returns {Promise}
 */
export function updateBatchMajorPrevCategory(data) {
  return request({
    url: '/sztb/batch/batchMajor/prevCategory',
    method: 'put',
    data: data
  })
}
