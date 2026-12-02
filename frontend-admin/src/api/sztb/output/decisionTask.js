import request from '@/utils/request'

/**
 * 查询行动任务列表
 *
 * 任务进度由责任主体自填、自己勾完成，不做强制校验，进度到 100 也不自动置完成
 * （后端不校验「是否真完成」，也不自动升级 —— escalateLevel 由人工判断）。
 * 但**留痕链已启用**：新增 / 改进度 / 传佐证 / 写复盘各自追加一条 decision_task_log（只追加不改历史），
 * 供专业主任复盘与院系、教务处追溯 —— 读见 listDecisionTaskLogs，写见 addDecisionTaskLog。
 * 任务截止时间（dueAt）为**必填**（甘特时间条要终点、逾期统计要基准）。
 *
 * @param {Object} query 查询参数
 * @param {number} [query.collegeId] 学院ID
 * @param {number} [query.majorId] 专业ID（跨学年滚动查询）
 * @param {number} [query.orderId] 决策单ID
 * @param {string} [query.ownerType] 责任主体，字典 eval_decision_owner_type：college学院 / major专业 / office教务处
 * @param {string} [query.taskCategory] 任务类别，字典 eval_task_category：evidence佐证 / course课程 / faculty师资 / facility实训 / enterprise企业
 * @param {string} [query.taskCode] 任务编码
 * @param {string} [query.taskStatus] 状态，字典 eval_task_status：pending待启动 / in_progress进行中 / done已完成 / cancelled已取消
 * @returns {Promise} 分页结果，取 res.data.rows / res.data.total
 */
export function listDecisionTask(query) {
  return request({
    url: '/sztb/output/task/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询行动任务详情
 *
 * @param {number} taskId 任务ID
 * @returns {Promise} data 为 DecisionTaskVo
 */
export function getDecisionTask(taskId) {
  return request({
    url: '/sztb/output/task/' + taskId,
    method: 'get'
  })
}

/**
 * 新增决策单行动任务
 *
 * 任务编码留空时服务端自动生成；**截止时间必填**（后端会拦，不给默认值）。
 * 注意：本接口路径无尾缀，不要写成 /sztb/output/task/。
 *
 * @param {Object} data 任务数据（DecisionTaskBo）
 * @returns {Promise} data 为新增后的 DecisionTaskVo
 */
export function addDecisionTask(data) {
  return request({
    url: '/sztb/output/task',
    method: 'post',
    data: data
  })
}

/**
 * 更新行动任务进度 / 佐证 / 完成状态 / 复盘正文
 *
 * 四个参数 progress / evidenceFileId / taskStatus / note **至少传一项**（全空后端直接拒）。
 * · 只传 note：任务主表不动，仅追加一条留痕；
 * · 其余情况：条件更新主表（「原进度 + 原状态」做并发幂等，抢不到会抛「已被他人变更，请刷新后重试」）
 *   并追加一条留痕，动作由后端判定 —— 勾完成记 finish、动了进度记 progress、只传佐证记 update。
 * ★ note 只进留痕、**不落任务主表**：复盘内容从列表接口读不到，要看去 listDecisionTaskLogs。
 * 参数走 query string，因此关闭防重复提交校验（否则连续两次更新会被误判为重复提交）。
 *
 * @param {number} taskId 任务ID
 * @param {Object} params 更新参数
 * @param {number} [params.progress] 进度百分比 0-100
 * @param {number} [params.evidenceFileId] 佐证附件ID
 * @param {string} [params.taskStatus] 任务状态，传 done 表示本人勾选完成
 * @param {string} [params.note] 复盘正文（今天干了啥、签了几个企业），只写留痕、不改任务主表
 * @returns {Promise}
 */
export function updateDecisionTaskProgress(taskId, params) {
  return request({
    url: '/sztb/output/task/' + taskId + '/progress',
    method: 'put',
    params: params,
    headers: { repeatSubmit: false }
  })
}

/**
 * 新增一条任务进度 / 复盘留痕（只追加，不修改历史）
 *
 * 会议口径（2026-09-12）：复盘记录就是「他可以去新增，填报今天签了多少个企业、进度、佐证材料」。
 * 与 updateDecisionTaskProgress 的分工：本接口**直接写留痕**（动作由调用方指定）且**不碰任务主表**；
 * 那个接口是「改主表顺带留痕」。
 *
 * @param {number} taskId 任务ID
 * @param {Object} data 留痕内容（DecisionTaskLogBo）
 * @param {string} data.action 动作（必填，后端校验必须命中字典，否则报「留痕动作非法」）
 *        字典 eval_task_action：create新增 / update编辑 / progress进度更新 / escalate升级 /
 *        review复盘 / confirm专业确认 / finish完成 / archive归档
 * @param {string} [data.content] 说明 / 复盘正文，自由文本，最长 1500 字
 * @param {number} [data.evidenceFileId] 佐证附件ID（先在「系统支撑 → 附件管理」上传，业务类型选「任务佐证」）
 * @returns {Promise}
 */
export function addDecisionTaskLog(taskId, data) {
  return request({
    url: '/sztb/output/task/' + taskId + '/log',
    method: 'post',
    data: data
  })
}

/**
 * 查询任务留痕列表
 *
 * 按操作时间倒序（同一时刻按 id 倒序），只追加不修改，供复盘与追溯。
 * 后端直接返回**实体数组**、没有分页信封 —— 取 res.data 本体，不要取 res.data.rows。
 * ★ 后端未回填操作人姓名：只有 operatorUserId + operatorRole，要显示人名得调用方自己补映射。
 *
 * @param {number} taskId 任务ID
 * @returns {Promise} data 直接是数组（DecisionTaskLog[]）
 */
export function listDecisionTaskLogs(taskId) {
  return request({
    url: '/sztb/output/task/' + taskId + '/logs',
    method: 'get'
  })
}

/**
 * 查询任务甘特图数据（按决策单）
 *
 * 会议口径：甘特就是「按截止日期排的时间条」——
 * 条起点 = 任务创建时间（createTime）、条终点 = 截止时间（dueAt）、填充比例 = 进度（progress）。
 * 已定截止日的排前，**未定截止日的沉底**：这类任务画不出时间条，调用方要单独列出而不是静默丢弃。
 * 只做展示层，不做依赖编排 / 关键路径 / 资源平衡。
 * 不分页，返回该决策单下全部任务 —— 取 res.data 本体，不要取 res.data.rows。
 *
 * @param {number} orderId 决策单ID（必填，为 null 后端直接拒）
 * @returns {Promise} data 直接是数组（DecisionTaskVo[]，含 ownerName 等展示名）
 */
export function getTaskGantt(orderId) {
  return request({
    url: '/sztb/output/task/gantt',
    method: 'get',
    params: { orderId: orderId }
  })
}
