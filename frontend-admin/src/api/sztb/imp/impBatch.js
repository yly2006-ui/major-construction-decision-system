import request from '@/utils/request'

/**
 * 数据导入工作台（模块 03 · T03-1、T03-2 · BR-DQ-01、BR-DQ-02）
 *
 * 四步流程：上传 → 校验 → 差异确认 → 定格入库。后端把「上传」与「校验」
 * 实现在同一个接口里（服务端同步跑完解析 + 六类校验），所以对外只有三个动作：
 * 上传解析、确认入库、驳回。
 *
 * 使用顺序：
 * 1. POST /sztb/file/upload（bizType=import_src）拿到 fileId；
 * 2. POST /sztb/imp/import 带上 fileId → 返回批次与差异报告（status=diff_confirm）；
 * 3. GET /sztb/imp/errorRow/list?importId=N 看失败行明细（失败行**不入** imp_row_data）；
 * 4. 认可 → POST /sztb/imp/import/confirm/{importId}；不认可 → POST .../reject/{importId}。
 *
 * ★ 分页信封：本模块 Controller 继承若依 BaseController 直接返回 TableDataInfo，
 *   响应是**平铺**形态 `{code,msg,rows,total}` → 取 `res.rows` / `res.total`
 *   （不是 B 线的 `res.data.rows`）。
 * ★ 无删除接口：imp_batch 是证据链的一环、没有 del_flag 列，且已入库批次的行是
 *   模块 04 招生图/就业图的数据源，要作废走 reject。
 * ★ 同一年学 + 同一数据类型只允许一个在途批次（uploaded / validating / diff_confirm）；
 *   已入库（stored）的批次不可驳回 —— 作废属数据重导，需二级审批（BR-SYS-04）。
 * ★ 页面上的批次名称、学年名称后端**不下发**（ImpBatchVo 只有 batchId / yearId），
 *   需要前端用 /sztb/batch/schoolYear/list 与 /sztb/batch/batch/list 自行建映射。
 */

/**
 * 查询导入批次列表
 *
 * ★ 学年作用域（yearScope）：未显式传 `yearId` 时自动跟随顶部学年切换器；
 *   要全部学年请显式传 `yearId: null`。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.batchId] 评审批次ID（精确）
 * @param {number} [query.yearId] 学年ID（精确；不传=跟随顶部切换器，null=全部学年）
 * @param {string} [query.dataType] 数据类型，字典 eval_imp_data_type
 * @param {string} [query.status] 状态，字典 eval_imp_status
 * @param {number} [query.step] 四步流程进度：1上传 / 2校验 / 3差异确认 / 4入库
 * @param {number} [query.fileId] 源文件ID（精确）
 * @param {string} [query.fileName] 源文件名（模糊）
 * @param {number} [query.pageNum] 页码，默认 1
 * @param {number} [query.pageSize] 每页条数，默认 10
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total；按导入批次倒序（最近上传的排最前）
 */
export function listImpBatch(query) {
  return request({
    url: '/sztb/imp/import/list',
    method: 'get',
    params: query,
    yearScope: true
  })
}

/**
 * 查询导入批次详情
 *
 * @param {number} importId 导入批次ID
 * @returns {Promise} data 为 ImpBatchVo，含差异报告摘要 diffJson（JSON 字符串）
 */
export function getImpBatch(importId) {
  return request({
    url: '/sztb/imp/import/' + importId,
    method: 'get'
  })
}

/**
 * 上传并解析导入源文件（四步流程第 1+2 步）
 *
 * 源文件须先走 uploadBizFile(file, 'import_src') 拿到 fileId。
 * 服务端解析 Excel → 六类校验 → 通过行落 imp_row_data、失败行落 imp_error_row
 * → 生成差异报告，批次状态直接置 diff_confirm（解析校验同步完成，观察不到 validating）。
 *
 * ★ 同键重复（批内重复，或与本学年已入库数据重复）会**整批拒绝**且不覆盖既有数据（BR-DQ-02）；
 *   模板缺「专业编码 / 指标编码 / 数据年份」任一必填列也直接判整份不合格。
 * ★ 传了 batchId 时，该批次必须处于 filling 填报期，否则后端拒绝。
 * ★ file_name 由服务端从附件台账带出，前端不要传；total_rows / ok_rows / fail_rows /
 *   status / step / diff_json 均为解析结果，由服务端写入。
 *
 * @param {Object} data 上传参数（ImpBatchCreate）
 * @param {number} [data.batchId] 评审批次ID（可空；填了须处于 filling 阶段）
 * @param {number} data.yearId 学年ID（必填）
 * @param {string} data.dataType 数据类型（必填），字典 eval_imp_data_type
 * @param {number} data.fileId 源文件ID（必填），来自 uploadBizFile('import_src')
 * @param {string} [data.templateVer] 模板版本号
 * @param {string} [data.remark] 备注
 * @returns {Promise} data 为 ImpBatchVo（含 diffJson）；解析大文件耗时较长，超时放宽到 2 分钟
 */
export function uploadImpBatch(data) {
  return request({
    url: '/sztb/imp/import',
    method: 'post',
    timeout: 120000,
    data: data
  })
}

/**
 * 差异确认并定格入库（四步流程第 3+4 步）
 *
 * 差异报告只读，确认不改任何行数据，只把批次推进到 stored 并记下确认人与入库时间。
 * ★ 只有 stored 的批次，其行才算「既有数据」，会被后续导入的重复检查拦住。
 * ★ 只有 diff_confirm 状态可入库；重复点击会被后端状态机拦下。
 *
 * @param {number} importId 导入批次ID
 * @returns {Promise}
 */
export function confirmImpBatch(importId) {
  return request({
    url: '/sztb/imp/import/confirm/' + importId,
    method: 'post'
  })
}

/**
 * 驳回导入批次（四步流程之外的出口）
 *
 * 差异报告出来后判定这批数据不可用（编码错太多、来源不对等）时使用，驳回后可重传。
 * ★ 理由必填（后端 @NotBlank）—— 数据导入是证据链的一环，作废必须说清为什么。
 * ★ imp_batch **没有驳回理由列**，理由落在 biz_audit_log 的 after_json 与操作日志里，
 *   页面无法从批次接口回显理由（需 2.0 加列）。
 * ★ 已入库（stored）与已驳回（rejected）的批次不可驳回。
 *
 * @param {number} importId 导入批次ID
 * @param {Object} data 驳回参数
 * @param {string} data.reason 驳回理由（必填，≤500 字）
 * @returns {Promise}
 */
export function rejectImpBatch(importId, data) {
  return request({
    url: '/sztb/imp/import/reject/' + importId,
    method: 'post',
    data: data
  })
}
