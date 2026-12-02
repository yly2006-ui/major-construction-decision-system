import request from '@/utils/request'

/**
 * 评审批次与阶段状态机（模块 02 · T02-2 / T02-3 / T02-4 · BR-ACAD-03/04）
 *
 * 批次七阶段状态机：只能顺推不能跳级，逆向需二级审批并留痕（BR-ACAD-04）。
 * 阶段迁移是独立动作（stage），不走修改接口；迁移留痕作为子资源只读（stage/log/list）。
 * **不提供删除接口**：20 张下游表挂 batch_id，批次只能推进到归档。
 *
 * ★ 2026-10-09 起阶段迁移分两条路（**方向由服务端判定，前端按序位分流**）：
 *   · 顺向（目标阶段序位更靠后）→ `changeBatchStage`，**即时生效**，无需审批；
 *   · 逆向（目标阶段序位更靠前）→ `applyReverseStage` 提交申请单 → 被指定的
 *     二级审批人经 `listStageApplyTodo` 看到待办、`auditStageApply` 通过后**才**生效。
 *   逆向不再即时生效：提交时 `batch.stage` 不变，这也是「提了申请但列表还是原阶段」的原因。
 *
 * 分页信封：本模块 Controller 直接返回 TableDataInfo，响应**平铺** `{code,msg,rows,total}`
 * —— 取 `res.rows` / `res.total`（不是 B 线的 `res.data.rows`）。
 */

/**
 * 查询批次列表
 *
 * 批次号/规范名模糊，学年/类型/阶段精确查询；按学年与批次倒序。
 *
 * ★ 学年作用域（yearScope）：调用方**未显式传 `yearId`** 时，请求拦截器会自动注入
 *   顶部学年切换器选中的学年；要「全部学年」请显式传 `yearId: null`（null 不会拼进 URL）。
 *
 * @param {Object} query 查询参数
 * @param {string} [query.batchCode] 批次号（模糊），如 B-2026-2027
 * @param {string} [query.batchName] 批次规范名（模糊）
 * @param {number} [query.yearId] 学年ID（精确；不传=跟随顶部切换器，null=全部学年）
 * @param {string} [query.batchType] 批次类型，字典 eval_batch_type：annual年度评审 / special专项
 * @param {string} [query.stage] 阶段，字典 eval_batch_stage：prepare筹备 / filling填报期 / snapshot快照定格 / reviewing评审期 / verdict审定 / list_lock清单锁定 / archived归档
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listBatch(query) {
  return request({
    url: '/sztb/batch/batch/list',
    method: 'get',
    params: query,
    yearScope: true
  })
}

/**
 * 查询批次详情
 *
 * @param {number} batchId 批次ID
 * @returns {Promise} data 为 EvalBatchVo
 */
export function getBatch(batchId) {
  return request({
    url: '/sztb/batch/batch/' + batchId,
    method: 'get'
  })
}

/**
 * 新增批次
 *
 * 批次号唯一、学年须已存在；**出生即 prepare 阶段，stage 不接受传入**；
 * 同学年同类型已有进行中批次则拒绝（BR-ACAD-03）。
 *
 * @param {Object} data 批次数据（EvalBatchCreate）
 * @returns {Promise}
 */
export function addBatch(data) {
  return request({
    url: '/sztb/batch/batch',
    method: 'post',
    data: data
  })
}

/**
 * 修改批次
 *
 * 仅基础信息与时间点；**阶段不通过本接口改动，走 changeBatchStage**。
 *
 * @param {Object} data 批次数据（EvalBatchUpdate）
 * @returns {Promise}
 */
export function updateBatch(data) {
  return request({
    url: '/sztb/batch/batch',
    method: 'put',
    data: data
  })
}

/**
 * 批次阶段迁移（★ 只承接**顺向**）
 *
 * 方向由服务端比对阶段序位自动判定；顺向只能逐级推进不能跳级。
 *
 * ★ 2026-10-09 后端改为**审批流制**（BR-ACAD-04）：本接口只承接顺向，
 *   传逆向目标阶段会被明确拒绝并引导到 `applyReverseStage`。
 *   ⇒ 顺向**不再传** `secondApproveBy` / `reason`（传了也不生效：留痕里
 *     second_approve_by 恒为 null）；逆向一律走 `applyReverseStage`。
 *
 * @param {number} batchId 批次ID
 * @param {Object} change 迁移参数（EvalBatchStageChange）
 * @param {string} change.toStage 目标阶段，字典 eval_batch_stage
 * @param {string} [change.reason] 迁移理由（顺向可选，仅留痕用）
 * @returns {Promise} R，data 无；成功后阶段**立即**变更
 */
export function changeBatchStage(batchId, change) {
  return request({
    url: '/sztb/batch/batch/stage/' + batchId,
    method: 'post',
    data: change
  })
}

/**
 * ★ 2026-10-09 新增：提交**逆向迁移申请**（审批流的「发起」侧）
 *
 * 逆向迁移不再即时生效：本接口生成一条 `pending` 申请单，**批次阶段暂不改变**；
 * 由被指定的二级审批人审批通过后才真正回退。
 *
 * ⚠ 与 `changeBatchStage` 的分工：目标阶段序位更靠前 ⇒ 走本接口；靠后 ⇒ 走前者。
 *   方向仍由服务端判定，前端传错方向会被拒（文案里会说明该走哪个接口）。
 *
 * @param {number} batchId 批次ID
 * @param {Object} create 申请参数（EvalBatchStageApplyCreate）
 * @param {string} create.toStage 目标阶段，字典 eval_batch_stage（必须比当前阶段靠前）
 * @param {string} create.reason 迁移理由（**必填**，@NotBlank）
 * @param {number} create.secondApproveBy 二级审批人用户ID（**必填**，@NotNull；服务端校验其存在/未软删/未停用）
 * @returns {Promise} R，msg = 「逆向迁移申请已提交」
 */
export function applyReverseStage(batchId, create) {
  return request({
    url: '/sztb/batch/batch/stage/apply/' + batchId,
    method: 'post',
    data: create
  })
}

/**
 * ★ 2026-10-09 新增：**我的待审批申请**（审批流的「待办」侧）
 *
 * 行级收窄：只返回 `approve_user_id == 当前登录用户` 且 `status = pending` 的申请单。
 * ⚠ 是「谁被指定才看得见」，**不是「有 sztb:batch:stage 权限的人都能审」**。
 *
 * 无分页参数（服务端一次性返回该审批人的全部待办），响应为**平铺**信封：
 * 取 `res.rows` / `res.total`（不是 `res.data.rows`）。
 *
 * @returns {Promise} 平铺分页结果，行字段见 EvalBatchStageApplyVo：
 *   applyId / batchId / batchCode / yearName / fromStage / toStage / reason /
 *   applyUserId / applyUserName / approveUserId / approveUserName /
 *   status / approveRemark / applyTime / approveTime
 */
export function listStageApplyTodo() {
  return request({
    url: '/sztb/batch/batch/stage/apply/todo',
    method: 'get'
  })
}

/**
 * ★ 2026-10-09 新增：**审批**逆向迁移申请（通过 / 驳回）
 *
 * 幂等：仅 `pending` 态可审；非指定审批人调用会被拒（且报错文案不泄露单据状态）。
 * 通过 ⇒ 服务端复核批次阶段仍等于申请时的 fromStage 后**真正执行回退**；
 * 驳回 ⇒ 阶段不变，理由记入 `approve_remark`。
 *
 * @param {number} applyId 申请单ID
 * @param {Object} audit 审批参数（EvalBatchStageApplyAudit）
 * @param {boolean} audit.approved true 通过 / false 驳回（必填）
 * @param {string} [audit.approveRemark] 审批意见（**驳回时必填**）
 * @returns {Promise} 通过时 msg 同顺向迁移成功；驳回时 msg = 「已驳回」
 */
export function auditStageApply(applyId, audit) {
  return request({
    url: '/sztb/batch/batch/stage/apply/' + applyId + '/audit',
    method: 'post',
    data: audit
  })
}

/**
 * 查询阶段迁移留痕
 *
 * 按批次ID精确查询，可按原阶段/新阶段/是否顺向过滤；按操作时间倒序。
 * 传 `forwardFlag=0` 可筛出全部逆向迁移记录。
 *
 * @param {Object} query 查询参数
 * @param {number} query.batchId 批次ID（精确，最常用）
 * @param {string} [query.fromStage] 原阶段，字典 eval_batch_stage
 * @param {string} [query.toStage] 新阶段，字典 eval_batch_stage
 * @param {string} [query.forwardFlag] 是否顺向迁移（1顺向 0逆向）
 * @param {number} [query.pageNum] 页码
 * @param {number} [query.pageSize] 每页条数
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listBatchStageLog(query) {
  return request({
    url: '/sztb/batch/batch/stage/log/list',
    method: 'get',
    params: query
  })
}
