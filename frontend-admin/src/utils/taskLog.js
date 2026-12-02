/**
 * 任务留痕动作（字典 `eval_task_action`）的展示口径 —— 全仓唯一一份。
 *
 * `decision_task_log.action` 由后端写定时落的是**码值**（create / update / progress /
 * escalate / review / confirm / finish / archive），字典 `eval_task_action` 是后端
 * 2026-09-30 才登记的（SztbDictTypes.TASK_ACTION），库里可能尚未配全、或调用方
 * 权限集拿到不字典接口 ⇒ 直接渲染会把 `progress`、`review` 这样的英文码甩给用户。
 *
 * 因此这里给一份静态兜底：**文案 + 标签色**都写在一处，
 * `views/output/task/index.vue`（管理端任务页）与 `views/major/decision.vue`（P10 专业视角）
 * 共用，免得两处各写一份、改一处漏一处。
 *
 * ★ 与 `sztbDict.js#EL_TAG_TYPE_PATCH` 的分工：那张表管 **dict-tag** 的色彩权威，
 *   本文件只管本组件时间线里 `<el-tag :type>` 的取值（同一语义，不冲突）。
 *   字典接口能取到标签时以字典为准（调用方传 dictLabel 进来）。
 */

/** 动作码 → 展示文案 + 标签色。顺序即下拉里的推荐顺序（日常最常用在前）。 */
export const TASK_ACTION_OPTIONS = [
  { value: 'progress', label: '进度更新', tagType: 'warning' },
  { value: 'review', label: '复盘', tagType: 'primary' },
  { value: 'confirm', label: '专业确认', tagType: 'primary' },
  { value: 'finish', label: '完成', tagType: 'success' },
  { value: 'create', label: '新增', tagType: 'info' },
  { value: 'update', label: '编辑', tagType: 'info' },
  { value: 'escalate', label: '升级', tagType: 'danger' },
  { value: 'archive', label: '归档', tagType: 'info' }
]

function pickOption(value) {
  if (value === null || value === undefined || value === '') return null
  return TASK_ACTION_OPTIONS.find((o) => o.value === value) || null
}

/**
 * 动作码 → 中文文案
 *
 * @param {string} value 动作码
 * @param {(type:string, value:string)=>string} [dictLabel] 可选的字典取值函数；
 *        返回非空时优先用字典标签（字典是权威，静态表是兜底）
 * @returns {string} 中文文案；两级都没有时回落原始码
 */
export function actionLabelOf(value, dictLabel) {
  if (value === null || value === undefined || value === '') return '—'
  const fromDict = typeof dictLabel === 'function' ? dictLabel('eval_task_action', value) : ''
  if (fromDict && fromDict !== '—') return fromDict
  return pickOption(value)?.label || String(value)
}

/**
 * 动作码 → el-tag 的 type
 *
 * @param {string} value 动作码
 * @returns {string} success / primary / warning / danger / info
 */
export function actionTagTypeOf(value) {
  return pickOption(value)?.tagType || 'info'
}
