import {
  loadUserOptions,
  loadMajorOptions,
  loadBatchOptions,
  loadSubmissionOptions,
  loadExpertOptions,
  loadAssignOptions
} from '@/utils/optionSources'

/**
 * 审计日志「业务对象」的中文名解析
 *
 * 【要解决的问题】`biz_audit_log` 只存 `biz_type`（表名/虚拟对象名）+ `biz_id`（自增主键），
 *   列表直接渲染这两列 ⇒ 人看到的是 `sys_user_ext` / `220` 这种「看不懂的 ID」。
 *
 * 【为什么放在前端解】后端 `BizAuditLogVo` 没有 `bizName` 字段，`/sztb/audit/list` 也不带名称，
 *   `IOrgNameService` 只服务内部、没有对外接口 ⇒ 前端能用的只有「接口已经回给我的东西」。
 *   所以走两条路，按优先级：
 *     ① **业务对象快照**：`after_json` / `before_json` 里通常就有名称字段
 *        （`majorName` / `batchName` / `collegeName` / `expertName` / `fileName` ...），
 *        这是零成本、最准的一手信息；
 *     ② **ID → 名称映射**：快照里只落了外键 ID 的那些（册子、评审任务、专家…），
 *        借用项目已有的 `utils/optionSources` 缓存下拉源里查一次名称。
 *   两条都拿不到就回落后端给的可读业务编码 `bizCode`，最后才回落 `#ID`。
 *
 * 【为什么不干脆去掉那列】名称覆盖率取决于后端在快照里记了什么，各家类型不一，
 *   所以保留「名称在上一行、业务编码在下一行」的两行渲染 —— 不能因为拿不到中文名就丢信息。
 *
 * ★ 需要后端配合才能彻底做准：`BizAuditLogVo` 加 `bizName`（写入审计时由
 *   `BizAuditServiceImpl` 按 bizType 批量回填名称）。本模块是前端侧的尽力而为版本。
 */

/* ------------------------------------------------------------------ *
 * 一、业务对象类型 → 中文
 *
 * 权威源 = 后端 `biz_audit_log.biz_type` 的取值（表名或虚拟对象名），中文取自各表
 * 的 `information_schema.TABLES.TABLE_COMMENT`（2026-10-10 直连库导出后逐条校对，
 * 其中 eval_batch_stage_apply 的表注释在库里是乱码，此处按源码语义手工订正）。
 * ★ 遇到表里没有的值**不要慌**：回落原码，同时把新值补进本表即可。
 * ------------------------------------------------------------------ */
export const BIZ_TYPE_LABELS = {
  // —— 组织与主数据 ——
  org_major: '专业档案',
  org_college: '学院组织',
  sys_user_ext: '账号归属绑定',
  sys_dept: '部门',
  sys_user: '用户',
  sys_role: '角色',
  sys_menu: '菜单',
  sys_dict_type: '字典类型',
  sys_dict_data: '字典数据',
  sys_config: '参数配置',
  sys_notice: '通知公告',
  dim_indicator: '指标字典',
  dim_course: '课程主数据',
  dim_capability_point: '能力点主数据',
  dim_anchor_scale: '锚点评级量表',
  dim_gb_industry: '行业分类（GB/T 4754）',
  dim_industry_chain: '产业链库',
  dim_chain_link: '产业链环节',
  dim_chain_apply: '产业链申请单',
  dim_sample_enterprise: '样本企业库',
  dim_enterprise_chain: '企业-产业链关联',

  // —— 学年与批次 ——
  eval_school_year: '学年',
  eval_batch: '评审批次',
  eval_batch_major: '批次-专业范围',
  eval_batch_stage_apply: '批次阶段逆迁申请单',
  eval_batch_stage_log: '批次阶段迁移留痕',

  // —— 填报 ——
  eval_submission: '专业提报册子',
  eval_submission_log: '提报流转留痕',
  fill_ability_self: '能力表五维自评',
  fill_industry_map: '产业图挂接',
  fill_industry_evidence: '产业图链上证据企业',
  fill_post_map: '岗位图核心岗位',
  fill_post_enterprise: '岗位-样本企业',
  fill_post_course_map: '岗位-能力-课程映射',
  eval_time_cost: '填报耗时埋点',
  eval_gap_task: '差异说明任务',

  // —— 评审 ——
  eval_review_assign: '评审任务分配',
  eval_score: '专家评分',
  eval_score_dim: '专家评分维度明细',
  eval_rule_score: '规则分计算留痕',
  eval_expert: '专家档案',
  eval_expert_account: '专家账号',
  eval_expert_relation: '专家企业关系',
  eval_coi_survey: '利益冲突申报问卷',
  eval_coi_hit: 'COI 命中明细',
  eval_conflict_log: '冲突匹配处置日志',
  eval_sla_task: 'SLA 流转待办',

  // —— 审定 / 清单 / 决策 ——
  eval_snapshot: '年度数据快照',
  eval_verdict: '审定记录',
  office_verdict: '教务处审定',
  wf_verdict_audit: '双闸门审核留痕',
  eval_evidence_check: '佐证抽验',
  out_three_list: '三张清单',
  out_three_list_item: '清单条目',
  out_list_unlock_log: '清单解锁审批留痕',
  decision_order: '决策单',
  decision_task: '决策单行动任务',
  decision_task_log: '决策任务进度留痕',

  // —— 数据质量 / 导入 / 参数 / 附件 ——
  dq_ticket: '脏数据工单',
  dq_objection: '口径异议',
  objection: '异议附件',
  imp_batch: '导入批次',
  imp_row_data: '导入指标明细',
  imp_error_row: '导入失败行',
  import_src: '导入源文件',
  eval_param_def: '参数字典',
  eval_param_value: '参数值',
  eval_param_log: '参数变更历史',
  biz_file: '附件台账',
  biz_audit_log: '审计日志',
  industry_evidence: '产业证据附件',
  ability_evidence: '能力表佐证附件',
  ticket_evidence: '工单佐证附件',
  decision_evidence: '决策任务佐证附件'
}

/** biz_type → 中文；未登记的类型回落原码（不吞信息，也便于发现新类型） */
export function bizTypeLabel(bizType) {
  if (!bizType) return '业务对象'
  return BIZ_TYPE_LABELS[bizType] || bizType
}

/* ------------------------------------------------------------------ *
 * 二、ID → 名称映射（按需加载，借 optionSources 的会话级缓存）
 * ------------------------------------------------------------------ */
const CONTEXT_LOADERS = {
  user: () => loadUserOptions().then(list => new Map(list.map(o => [o.value, o.label]))),
  major: () => loadMajorOptions().then(list => new Map(list.map(o => [o.value, o.label]))),
  batch: () => loadBatchOptions().then(list => new Map(list.map(o => [o.value, o.label]))),
  submission: () => loadSubmissionOptions().then(list => new Map(list.map(o => [o.value, o.label]))),
  expert: () => loadExpertOptions().then(list => new Map(list.map(o => [o.value, o.label]))),
  assign: () => loadAssignOptions().then(list => new Map(list.map(o => [o.value, o.label])))
}

/**
 * 各 bizType 解析名称时要用到哪几张映射表
 *
 * ★ 只列**快照里没有名称、必须回查**的类型。快照里已经带 `<xxx>Name` 的类型
 *   （org_major / org_college / eval_batch / eval_expert / fill_post_map / import_src …）
 *   一律不用登记 —— 那是零成本的，交给下面的快照扫描即可。
 */
const CONTEXT_NEEDS = {
  sys_user_ext: ['user', 'major'],
  eval_submission: ['submission'],
  eval_rule_score: ['submission'],
  fill_ability_self: ['submission'],
  eval_score: ['assign'],
  eval_coi_survey: ['assign'],
  eval_coi_hit: ['assign'],
  eval_review_assign: ['assign'],
  eval_expert_relation: ['expert'],
  eval_conflict_log: ['expert'],
  eval_verdict: ['major'],
  eval_batch_major: ['batch', 'major'],
  eval_batch_stage_apply: ['batch'],
  eval_batch_stage_log: ['batch']
}

/** 会话级缓存：每张映射表只建一次 Map */
const ctxCache = {}

function loadCtx(key) {
  if (!CONTEXT_LOADERS[key]) return Promise.resolve(null)
  if (!ctxCache[key]) ctxCache[key] = CONTEXT_LOADERS[key]().catch(() => null)
  return ctxCache[key]
}

/**
 * 按当前列表里**真实出现过的** bizType，只加载需要的映射表（不去拉全量 6 张）
 *
 * @param {string[]} bizTypes 当前页出现的 biz_type 集合
 * @returns {Promise<Object>} 解析上下文（键：user/major/batch/submission/expert/assign）
 */
export function ensureBizResolvers(bizTypes) {
  const keys = new Set()
  ;(bizTypes || []).forEach(t => (CONTEXT_NEEDS[t] || []).forEach(k => keys.add(k)))
  const ctx = {}
  return Promise.all(Array.from(keys).map(async k => { ctx[k] = await loadCtx(k) }))
    .then(() => ctx)
}

/* ------------------------------------------------------------------ *
 * 三、具体对象的名称解析
 * ------------------------------------------------------------------ */

/** 行对象 → 解析过的快照对（WeakMap 缓存，行对象每次请求都会换新，不会积存） */
const snapCache = new WeakMap()

function safeParse(raw) {
  if (!raw) return null
  try {
    const o = JSON.parse(raw)
    return o && typeof o === 'object' ? o : null
  } catch (e) {
    return null
  }
}

function snapsOf(row) {
  if (!snapCache.has(row)) {
    snapCache.set(row, [safeParse(row.afterJson), safeParse(row.beforeJson)])
  }
  return snapCache.get(row)
}

/** 取 «映射表里的 id → 名称»，取不到返回空串（不返回 undefined，便于 || 串联） */
function pick(map, id) {
  if (id === null || id === undefined || !map) return ''
  return map.get(id) || ''
}

function join(parts) {
  return parts.filter(Boolean).join(' · ')
}

/** 通用扫描：优先取**含中文**的 `*Name` / `*Title` 字段，其次取任意非空的同名字段 */
const NAME_KEY = /(name|title)$/i
const CJK = /[\u4e00-\u9fff]/

function scanSnapshot(snaps) {
  let withCjk = ''
  let plain = ''
  for (const snap of snaps) {
    if (!snap) continue
    for (const key of Object.keys(snap)) {
      if (!NAME_KEY.test(key)) continue
      const val = snap[key]
      if (typeof val !== 'string' || !val.trim()) continue
      const text = val.trim()
      if (CJK.test(text)) {
        if (!withCjk) withCjk = text
      } else if (!plain) {
        plain = text
      }
    }
  }
  return withCjk || plain
}

/**
 * 按类型定制的解析器（快照里没有名称字段，或需要组合多个字段）
 * 签名：(row, snap, ctx) => string
 */
const RESOLVERS = {
  // 工单：快照的 title 就是「专业 · 规则 校验失败 N 行」，比编号更像「具体对象」
  dq_ticket: (row, snap) => snap.title || '',

  // 账号归属绑定：业务对象是「人」，快照只有 userId / majorId，得回查姓名与专业名
  sys_user_ext: (row, snap, ctx) => {
    const who = pick(ctx.user, snap.userId)
    if (!who) return ''
    const major = pick(ctx.major, snap.majorId)
    return major ? `${who} → ${major}` : `账号 ${who}`
  },

  // 册子类：submissionId → 「专业 · 学年 · 批次」
  eval_submission: (row, snap, ctx) => pick(ctx.submission, snap.submissionId),
  eval_rule_score: (row, snap, ctx) => pick(ctx.submission, snap.submissionId),
  fill_ability_self: (row, snap, ctx) => pick(ctx.submission, snap.submissionId),

  // 评分 / 问卷 / 分配：assignId → 「RA-xxx · 专家 · 专业」
  eval_score: (row, snap, ctx) => pick(ctx.assign, snap.assignId),
  eval_coi_survey: (row, snap, ctx) => pick(ctx.assign, snap.assignId),
  eval_coi_hit: (row, snap, ctx) => pick(ctx.assign, snap.assignId),
  eval_review_assign: (row, snap, ctx) => pick(ctx.assign, snap.assignId) || snap.assignCode || '',

  // 专家企业关系 / 冲突日志：expertId → 「EXP-016 · 花满楼」
  eval_expert_relation: (row, snap, ctx) => pick(ctx.expert, snap.expertId),
  eval_conflict_log: (row, snap, ctx) => pick(ctx.expert, snap.expertId),

  // 审定记录：专业 + 结论类型（listType 的中文由调用方从字典 eval_list_type 传入）
  eval_verdict: (row, snap, ctx) =>
    join([pick(ctx.major, snap.majorId), pick(ctx.listType, snap.listType)]),

  // 批次范围 / 阶段迁移：批次（+专业）
  eval_batch_major: (row, snap, ctx) => join([pick(ctx.batch, snap.batchId), pick(ctx.major, snap.majorId)]),
  eval_batch_stage_apply: (row, snap, ctx) => pick(ctx.batch, snap.batchId),
  eval_batch_stage_log: (row, snap, ctx) => pick(ctx.batch, snap.batchId),

  // 决策任务：快照里通常带标题
  decision_task: (row, snap) => snap.taskTitle || snap.title || ''
}

/**
 * 解析出「业务对象」的中文名（取不到返回空串，由调用方决定怎么回落）
 *
 * @param {Object} row 审计日志行（需含 bizType / bizId / bizCode / beforeJson / afterJson）
 * @param {Object} ctx ensureBizResolvers 的产物（另可含 listType：Map）
 * @returns {string}
 */
export function bizObjectName(row, ctx = {}) {
  if (!row) return ''
  const snaps = snapsOf(row)
  const snap = snaps.find(Boolean) || {}
  const resolver = RESOLVERS[row.bizType]
  if (resolver) {
    const name = resolver(row, snap, ctx)
    if (name) return name
  }
  return scanSnapshot(snaps)
}

/** 列主行：中文名 → 业务编码 → #ID（三级回落，任一级有值就不留白） */
export function bizObjectPrimary(row, ctx = {}) {
  const name = bizObjectName(row, ctx)
  if (name) return name
  if (row && row.bizCode) return row.bizCode
  return row && row.bizId !== null && row.bizId !== undefined ? `#${row.bizId}` : '—'
}

/**
 * 列副行：已经有中文名时，把业务编码保留成小字，避免为了「好看」把信息删掉
 *
 * ⚠ 中文名恰好等于业务编码（常见于 `fileName` 那类快照）时不重复显示 —— 同一串出现两遍
 *   只会让人以为页面出错了。
 */
export function bizObjectSub(row, ctx = {}) {
  if (!row || !row.bizCode) return ''
  const name = bizObjectName(row, ctx)
  if (!name || name === row.bizCode) return ''
  return `业务编码 ${row.bizCode}`
}

/** 筛选项文案：`中文类型 · 具体对象` */
export function bizObjectOptionLabel(row, ctx = {}) {
  return `${bizTypeLabel(row && row.bizType)} · ${bizObjectPrimary(row, ctx)}`
}
