/**
 * 行动任务「任务状态」自动判定口径（全项目单一真源）
 *
 * 后端口径（`DecisionTaskServiceImpl#updateProgress`，源码注释原文）：
 *   「完成与否由专业主任自己勾选，不按进度自动推导」—— 只传进度时状态维持原值。
 *
 * 本模块把「人工勾选」换成「按规则自动算」，两条消费路径共用同一份规则，不各写各的：
 *   ① 写：`填报任务进度` 弹窗提交时把算出的状态一并回传（接口本来就收 taskStatus，后端零改动）；
 *   ② 读：列表「状态」列实时派生 —— 没人操作也会到点自动变「已逾期」。
 *
 * 判定优先级（自上而下，命中即返回）：
 *   1. 库里已是 `cancelled`（已取消）  → 人工终态，派生不得覆盖
 *   2. 库里已是 `closed`（已归档）     → 人工终态，派生不得覆盖
 *   3. 当前时间已过截止时间且进度 < 100 → 已逾期
 *   4. 进度 = 100                      → 已完成
 *   5. 进度 > 0                        → 进行中
 *   6. 进度 = 0                        → 待启动
 *
 * ★★ 2026-10-12 口径调整：「已归档」不再跟批次走。
 *   原规则是「决策单所在批次 stage=archived ⇒ 该批次下所有任务派生成已归档」——
 *   批次归档是台账级动作（一年一个批次），把批次里每条任务都改写成已归档等于批量冻结，
 *   实际业务要的是**任务级**归档（这条任务收尾了 / 不用再跟了）。用户原话：
 *   「已归档不要跟着批次走了，在操作栏加一个按钮，让他的状态变为已归档」。
 *   ⇒ 判据里的 `batchStage` 已整体移除，「已归档」只由操作列「归档」按钮显式落库（closed）。
 *
 * ⚠ 已知口径差（纯前端方案的固有限制，页面上如实提示，不藏着）：
 *   列表「状态」列是**派生值**，而筛选栏的 `taskStatus` 仍按库中存量过滤 ——
 *   到点自动变成「已逾期」的行（库里还是 in_progress）用筛选选「逾期」不一定选得到。
 *   要彻底一致得后端加定时任务或列表接口回算状态，本次不动后端。
 */

/** 任务状态枚举，key 与后端字典 `eval_task_status` 的 dictValue 严格一致 */
export const TASK_STATUS = {
  PENDING: 'pending',
  IN_PROGRESS: 'in_progress',
  DONE: 'done',
  OVERDUE: 'overdue',
  CLOSED: 'closed',
  CANCELLED: 'cancelled'
}

/** 是否已被人工取消（终态） */
export function isTaskCancelled(status) {
  return status === TASK_STATUS.CANCELLED
}

/** 是否已被人工归档（终态） */
export function isTaskArchived(status) {
  return status === TASK_STATUS.CLOSED
}

/**
 * 是否处于人工终态（已取消 / 已归档）。
 *
 * 两个终态的派生优先级最高、不被进度与截止时间覆盖，判据也常被共用
 * （列表页决定「归档 / 取消」按钮是否可见、提交进度时决定要不要回写状态）。
 */
export function isTaskFinal(status) {
  return isTaskCancelled(status) || isTaskArchived(status)
}

/**
 * 把后端的时间串转成时间戳。
 *
 * ★ 后端返回形如 `2027-06-30 23:59:59`（空格分隔、无时区），直接 `new Date()` 在部分内核下
 *   会得到 Invalid Date ⇒ 统一先换成 `YYYY/MM/DD HH:mm:ss` 再解析（各引擎都按本地时区解析）。
 * 解析不出来时返回 null（调用方按「未逾期」处理，不臆造逾期）。
 */
export function toTimestamp(value) {
  if (value === null || value === undefined || value === '') return null
  if (value instanceof Date) {
    const t = value.getTime()
    return Number.isNaN(t) ? null : t
  }
  if (typeof value === 'number') return value
  const t = new Date(String(value).replace(/-/g, '/')).getTime()
  return Number.isNaN(t) ? null : t
}

/**
 * 截止时间是否已过（已完成的任务不算逾期）。
 *
 * @param {string|Date} dueAt 截止时间
 * @param {number} progress 进度 0~100
 * @param {number} now 当前时间戳（默认真实现在，页面会传入每分钟刷新的 tick，让「到点」自动生效）
 */
export function isTaskOverdue(dueAt, progress, now = Date.now()) {
  const n = Number(progress)
  if (Number.isFinite(n) && n >= 100) return false
  const due = toTimestamp(dueAt)
  if (due === null) return false
  return due < now
}

/**
 * 派生任务状态（唯一的判定入口）。
 *
 * @param {Object} task
 * @param {number} [task.progress] 进度 0~100
 * @param {string|Date} [task.dueAt] 截止时间
 * @param {string} [task.dbStatus] 库里存的 task_status（用来识别「已取消」「已归档」两个人工终态）
 * @param {number} [task.now] 当前时间戳
 * @returns {string} TASK_STATUS 之一
 */
export function deriveTaskStatus({ progress, dueAt, dbStatus, now = Date.now() } = {}) {
  if (isTaskCancelled(dbStatus)) return TASK_STATUS.CANCELLED
  if (isTaskArchived(dbStatus)) return TASK_STATUS.CLOSED
  if (isTaskOverdue(dueAt, progress, now)) return TASK_STATUS.OVERDUE
  const n = Number(progress)
  if (Number.isFinite(n) && n >= 100) return TASK_STATUS.DONE
  if (Number.isFinite(n) && n > 0) return TASK_STATUS.IN_PROGRESS
  return TASK_STATUS.PENDING
}

/**
 * 派生状态 → **可写库**的状态（写入前必须过一道）。
 *
 * ★ `overdue`（逾期）是**只读派生值**：库里没有这一列存它，后端也从不写入 ——
 *   它由「过截止日且未完成」现算（后端列表按该值筛选时同样走派生判定、不是列等值）。
 *   把派生值当状态回传，等于让「截止时间过了没」这个时间事实去覆盖库里的人工状态：
 *   库态被改成 `overdue` 后，筛选（按 `due_at < now AND 状态未完成`）与行内显示看起来一致，
 *   但驾驶舱只认 `in_progress` 算「进行中」，统计会凭空少掉这些行。
 *   ⇒ 写入前归一：`overdue` → `in_progress`（其余值原样透传，含人工终态）。
 *
 * @param {string} status deriveTaskStatus 的返回值
 * @returns {string} 可安全回传后端的 taskStatus
 */
export function toWritableTaskStatus(status) {
  return status === TASK_STATUS.OVERDUE ? TASK_STATUS.IN_PROGRESS : status
}
