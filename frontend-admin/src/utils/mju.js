/**
 * 四图一表 · 通用工具
 * 迁移自 mvp/web/src/utils/format.js，去掉 dayjs 依赖，改用原生 Date。
 */

function pad(n) {
  return String(n).padStart(2, '0')
}

/**
 * 日期格式化。支持的占位符：YYYY MM DD HH mm ss
 * @param {string|number|Date} value
 * @param {string} fmt
 */
export function formatDate(value, fmt = 'YYYY-MM-DD') {
  if (!value) return '-'
  const d = value instanceof Date ? value : new Date(value)
  if (Number.isNaN(d.getTime())) return '-'
  return fmt
    .replace('YYYY', d.getFullYear())
    .replace('MM', pad(d.getMonth() + 1))
    .replace('DD', pad(d.getDate()))
    .replace('HH', pad(d.getHours()))
    .replace('mm', pad(d.getMinutes()))
    .replace('ss', pad(d.getSeconds()))
}

export function formatDateTime(value) {
  return formatDate(value, 'YYYY-MM-DD HH:mm:ss')
}

/** 小数 → 百分比字符串，入参是 0~1 的小数 */
export function formatPct(v, decimals = 0) {
  if (v == null) return '-'
  return `${(Number(v) * 100).toFixed(decimals)}%`
}

export function formatNumber(v, decimals = 2) {
  if (v == null || v === '') return '-'
  return Number(v).toFixed(decimals)
}

// ============ 五类目 ============

export const CATEGORY_META = {
  focus: { label: '重点强化', color: '#2B5BFF', tag: 'primary' },
  upgrade: { label: '升级改造', color: '#16A34A', tag: 'success' },
  fuse: { label: '交叉融合', color: '#9333EA', tag: 'warning' },
  incubating: { label: '培育观察', color: '#F59E0B', tag: 'warning' },
  adjust: { label: '结构调整', color: '#DC2626', tag: 'danger' }
}

export function categoryLabel(c) {
  return CATEGORY_META[c]?.label || c || '-'
}

export function categoryColor(c) {
  return CATEGORY_META[c]?.color || '#6B7280'
}

export function categoryTag(c) {
  return CATEGORY_META[c]?.tag || 'info'
}

// ============ BR 业务规则表 ============

export const BR_RULES = {
  'BR-ACAD-01': '学年为全局唯一时间轴，顶部学年切换器',
  'BR-ACAD-02': '批次命名按"学年+阶段"',
  'BR-ACAD-04': '批次状态机 7 步：筹备→填报→快照→评审→审定→清单→归档',
  'BR-ACAD-05': '快照定格日期 11-30',
  'BR-DICT-01': '专业档案主数据，46 个（含 5 个暂停招）',
  'BR-DICT-03': '参数字典化（7 组阈值可在 UI 调整）',
  'BR-DICT-05': '锚点量表 5 维×5 档',
  'BR-FILL-01': '产业图挂接 ≥ 2 条链（不设上限）',
  'BR-FILL-02': '每条链证据企业 ≥ 3 家且含龙头/龙头配套 ≥ 1 家',
  'BR-FILL-03': '岗位样本企业 ≥ 3 家',
  'BR-FILL-04': '能力表五维锚点评级',
  // ★ 以下两条原为 MVP 旧文（'专业台账学院过滤' / '能力表锚点档位描述'），
  //   与后端模块 04 的规则号对不上；按 IndustryMapController / SubmissionController
  //   的 @Operation 说明订正（2026-09-26）。BR-FILL-05 是提交即锁，不是学院过滤。
  'BR-FILL-05': '册子提交即锁，改动须先退回或解锁',
  'BR-FILL-06': '填报进度统计口径随可见范围收窄',
  'BR-FILL-07': '净编辑耗时按三模块汇总（BR-FILL-07）',
  'BR-FILL-08': '超填报基准线派帮扶工单',
  'BR-GEN-01': '招生图 5 指标 5 年趋势',
  'BR-GEN-02': '就业图 6 维 + 省均对标 + 红线判定',
  'BR-GEN-03': '规则分 = 五维档位加权（各 0.2）',
  'BR-GEN-04': '招生/就业图组合异常规则',
  'BR-CHAIN-01': '产业链主链 GB/T 4754',
  'BR-CHAIN-06': '产业链环节序列',
  'BR-ENT-01': '样本企业属性分类',
  'BR-ENT-04': '岗位图样本企业关联',
  'BR-REV-01': '产业专家占比 ≥ 1/3',
  'BR-REV-03': 'COI 强制申报',
  'BR-REV-04': '冲突自动匹配（企业名）',
  'BR-REV-05': '五维锚点评分 + 评语 ≥ 50 字',
  'BR-REV-06': '分级署名（教务处实名 / 被评专业匿名）',
  'BR-REV-09': '评审进度 + SLA',
  'BR-VERDICT-01': '加权 40/60',
  'BR-VERDICT-02': '五类判定树 L1/L2/L3',
  'BR-VERDICT-03': '滞回带 A4',
  'BR-VERDICT-04': '双闸门审核',
  'BR-VERDICT-05': 'SLA 流转',
  'BR-VERDICT-06': '审定即生成清单 + 决策单',
  'BR-VERDICT-07': '三张清单锁定不可改',
  'BR-VERDICT-09': '三张清单版本号',
  'BR-TASK-01': '决策结论自动写入',
  'BR-TASK-02': '任务升级 15/30 天',
  'BR-TASK-03': '任务甘特可视化',
  'BR-TASK-04': '复盘记录',
  'BR-DQ-01': '数据导入字段校验',
  'BR-DQ-02': '校验失败行不出库、不覆盖既有数据',
  'BR-DQ-03': '脏数据工单闭环率进驾驶舱',
  'BR-DQ-04': '红线预扫描',
  'BR-DQ-05': '差异报告',
  'BR-SYS-01': '用户与角色',
  'BR-SYS-02': '当前登录态识别',
  'BR-SYS-03': '审计日志仅可追加',
  'BR-SYS-04': '参数变更二级审批'
}

export function brDesc(code) {
  return BR_RULES[code] || '业务规则'
}

// ============ 批次阶段机 ============

/**
 * 批次七阶段状态机
 *
 * ★ key 必须与后端字典 `eval_batch_stage` 完全一致（EvalBatchService 按序位判定顺向/逆向）：
 *   prepare → filling → snapshot → reviewing → verdict → list_lock → archived
 * 历史上这里曾用 'preparing' / 'snapshot-frozen' / 'list-locked'（MVP 旧命名），
 * 与后端对不上会导致阶段条永远停在第一格，已订正。
 */
export const BATCH_STAGES = [
  { key: 'prepare', title: '筹备', desc: '批次立项' },
  { key: 'filling', title: '填报期', desc: '专业填报' },
  { key: 'snapshot', title: '快照定格', desc: '年度快照固定时点' },
  { key: 'reviewing', title: '评审期', desc: '专家评分' },
  { key: 'verdict', title: '审定', desc: '分类判定' },
  { key: 'list_lock', title: '清单锁定', desc: '发布三张清单' },
  { key: 'archived', title: '归档', desc: '历史可查' }
]

export function stageIndex(stage) {
  const i = BATCH_STAGES.findIndex((s) => s.key === stage)
  return i === -1 ? 0 : i
}

export function stageLabel(stage) {
  const i = BATCH_STAGES.findIndex((s) => s.key === stage)
  return i === -1 ? stage : BATCH_STAGES[i].title
}

export function stageTagType(stage) {
  if (stage === 'prepare') return 'info'
  if (stage === 'reviewing') return 'warning'
  if (stage === 'archived') return 'success'
  return 'primary'
}

/** 阶段总数（含首阶段），用于判定「能否继续推进」 */
export const BATCH_STAGE_COUNT = BATCH_STAGES.length

/** 是否还能顺向推进（已在末阶段 archived 时不能再推） */
export function canAdvanceStage(stage) {
  const i = stageIndex(stage)
  return i >= 0 && i < BATCH_STAGES.length - 1
}

/** 取下一阶段（末阶段时返回 null） */
export function nextStage(stage) {
  const i = stageIndex(stage)
  return i >= 0 && i < BATCH_STAGES.length - 1 ? BATCH_STAGES[i + 1] : null
}
