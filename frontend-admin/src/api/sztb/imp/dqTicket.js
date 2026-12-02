import request from '@/utils/request'

// 脏数据工单（模块 09 数据质量）
// 后端：ruoyi-sztb/.../imp/controller/DqTicketController.java  @RequestMapping("/sztb/imp/ticket")
// 信封：A 线 —— 列表直接返回 TableDataInfo，取 res.rows；详情为 R<DqTicketVo>，取 res.data
//
// 权限串（教务处 academic 全部持有）：
//   list / query / dispatch / handle / close / escalate
//   注：派单 = dispatch，**不是** add；开始处理 = handle

/** 查询脏数据工单列表（overdueFlag=1 只看已超时未闭环的） */
export function listDqTicket(query) {
  return request({
    url: '/sztb/imp/ticket/list',
    method: 'get',
    params: query
  })
}

/**
 * 工单列表页「导入批次」**筛选框**的下拉数据源（不是全量批次清单）
 *
 * ★ 2026-10-10：与 /sztb/imp/import/list **用途不同、不可互换**。
 *   本接口只返回「当前用户可见范围内确实有工单」的批次，收窄口径与工单列表 / 统计同源
 *   （ImpPermissionSupport#applyTicketScope）：学院管理员 ＝ 本院专业下或责任人是自己的，
 *   专业负责人 ＝ 本专业或自己名下，教务处 / 校领导 / 超管不受限。
 *   若筛选框继续吃全量批次清单，受限账号会选到一堆「查不出数据」的空批次。
 *   派单弹窗则**必须**用全量 —— 它要能选到「还没派过单」的批次（那种批次没有工单，本接口出不来）。
 *
 * 信封：R<List<DqTicketImportBatchVo>> ⇒ 取 res.data（**不是** res.rows）
 * 字段：importId / fileName / dataType / status / failRows(全批口径) / uploadTime
 */
export function listTicketImportBatchOptions() {
  return request({
    url: '/sztb/imp/ticket/options/importBatch',
    method: 'get'
  })
}

/** 查询工单统计：总数 + 四状态分项 + 超时未闭环数 + 闭环率（工单数为 0 时闭环率是 null） */
export function statsDqTicket(query) {
  return request({
    url: '/sztb/imp/ticket/stats',
    method: 'get',
    params: query
  })
}

/** 查询工单详情（含专业名称、责任人姓名、挂住的失败行数） */
export function getDqTicket(ticketId) {
  return request({
    url: '/sztb/imp/ticket/' + ticketId,
    method: 'get'
  })
}

/**
 * 派发工单：把一批未生成工单的失败行按「专业 + 命中规则」自动分组，每组生成一张工单
 * @param {Object} data { importId(必填), ownerUserId(必填), ruleCode?, errorRowIds?, ownerDept?, priority?, slaWorkdays?, remark? }
 */
export function dispatchDqTicket(data) {
  return request({
    url: '/sztb/imp/ticket',
    method: 'post',
    data: data
  })
}

/** 开始处理（open → processing） */
export function startDqTicket(ticketId) {
  return request({
    url: '/sztb/imp/ticket/start/' + ticketId,
    method: 'post'
  })
}

/**
 * 闭环：open / processing / escalated → closed
 * ⚠ 后端只登记「办完了」，**不校验数据是否真补进来**（数据修正走驳回批次后重传）
 * @param {number} ticketId 工单ID
 * @param {Object} data { closeEvidenceFileId?, remark? }
 */
export function closeDqTicket(ticketId, data) {
  return request({
    url: '/sztb/imp/ticket/close/' + ticketId,
    method: 'post',
    data: data
  })
}

/** 升级：仅超时未闭环的工单可升级（escalate_level 置 1、状态置已升级） */
export function escalateDqTicket(ticketId) {
  return request({
    url: '/sztb/imp/ticket/escalate/' + ticketId,
    method: 'post'
  })
}
