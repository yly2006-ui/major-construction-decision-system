import { useDict } from '@/utils/dict'
import { DICT_LABEL_FALLBACK } from '@/utils/voDictLabel'

/**
 * 标签样式补丁：前端展示层显式指定的标签样式（elTagType）。
 *
 * ★★ 2026-09-28 反向决策 —— 配色改回前端代码控制（用户明确要求「纯前端、不动后端」）
 *
 * 背景：2026-09-27 曾把这份补色表整体删除，改为在后端 sys_dict_data.list_class 补齐
 * （脚本 sql/2026-09-27-dict-listclass-backfill.sql）。但 2026-09-28 用户要求：
 * 「改前端代码，不要改后端」—— 即标签配色不要再依赖生产库改动，交回前端代码。
 *
 * 处置：
 *   ① 后端那 70 项 list_class 已通过 `PUT /system/dict/data` 复位为 default
 *      （见 _frontend_dict_snapshot.mjs，服务端自动刷新 dictCache，无需清 Redis）；
 *   ② 本文件恢复 EL_TAG_TYPE_PATCH，把同样的 (字典类型, 取值) -> 色 映射搬回前端。
 *
 * ★ 沿用原 `normalizeTagType` 的生效规则：仅当后端 `list_class` 为
 *   default / 空（或登记在 PATCH_FORCE_OVERRIDE）时，前端补丁才覆盖。
 *   后端复位成 default 后，下面这张表即成为这些标签的**唯一**配色来源。
 *
 * ⚠ 漂移风险（已知，用户知情）：这张表重新成为「第二处真相」。
 *   今后若后端改了某字典的中文标签/值域，此处无需动；但若**新增取值想配色**，
 *   必须同时改这里，否则会回到「无色」。保持本表与业务语义一致是后续维护要点。
 *
 * 取值口径 = 原前端 EL_TAG_TYPE_PATCH 的展示层决策 + 同列一致性原则 + 用户口径
 * （如 eval_chain_status.inactive=danger 红「停用=不可用」、eval_ent_scale.small=warning 等）。
 */

/**
 * 链段层级（字典 `eval_chain_stage`）标签色 → 上游绿 / 中游蓝 / 下游橙 / 未配置灰。
 *
 * ★ 单独导出是给**不走 dict-tag** 的页面复用（四图一表 charts.vue、专家评分 score.vue
 *   里是 `el-tag :type="..."` 而不是 `<dict-tag>`）。这些地方以前各抄了一份映射，
 *   score.vue 抄成了「上游蓝 / 中游橙 / 下游绿」的反色，与四图岗位图撞口径。
 *   统一从这里取，避免再出现「第二处真相」。
 */
export const CHAIN_STAGE_TAG_TYPE = {
  up: 'success',
  mid: 'primary',
  down: 'warning'
}

/** 链段码 → el-tag type；空值 / 未知码回落 info 灰（与「未配置分段」同色） */
export function chainStageTagType(code) {
  return CHAIN_STAGE_TAG_TYPE[code] || 'info'
}

/**
 * 标签样式补丁（前端着色权威表）。
 *
 * 覆盖条件（见 normalizeTagType）：后端 `list_class` 为 `default` / 空时由本表决定颜色。
 * 当前登记 36 个字典类型 / 68 个取值；批量类字典（学位/组件编号/参数值类型/附件前缀/国标层级/
 * 业务模块）整类兜底为 info 灰，显式类（清单类型/产业链状态/企业规模等）按语义逐项定色。
 */
const EL_TAG_TYPE_PATCH = {
  "eval_list_type": {
    "key_build": "success",
    "restrict": "danger"
  },
  "eval_biz_module": {
    "file": "info",
    "auth": "info",
    "decision": "info",
    "org": "info",
    "batch": "info"
  },
  "eval_param_group": {
    "snapshot": "info",
    "file": "info"
  },
  "eval_imp_data_type": {
    "equipment": "info",
    "fund": "info"
  },
  "eval_dq_rule": {
    "format": "info",
    "required": "info",
    "enum": "info"
  },
  "eval_ent_attr": {
    "normal": "info"
  },
  "eval_chain_attr": {
    "normal": "info"
  },
  // 链段层级：口径与四图岗位图一致（上游绿 / 中游蓝 / 下游橙），见 CHAIN_STAGE_TAG_TYPE
  "eval_chain_stage": CHAIN_STAGE_TAG_TYPE,
  "eval_ent_scale": {
    "small": "warning",
    "micro": "info"
  },
  "eval_ent_status": {
    "inactive": "info"
  },
  "eval_chain_status": {
    "inactive": "danger"
  },
  "eval_submission_status": {
    "snapshot": "success"
  },
  "eval_school_position": {
    "tech_service": "info"
  },
  "eval_trend_source": {
    "other": "info"
  },
  "eval_year_status": {
    "closed": "info"
  },
  "eval_batch_stage": {
    "archived": "info"
  },
  "eval_course_type": {
    "general": "info"
  },
  "eval_course_level": {
    "normal": "info"
  },
  "eval_ability_dim": {
    "cost": "info"
  },
  "eval_expert_status": {
    "inactive": "info"
  },
  "eval_expert_account_status": {
    "disabled": "info"
  },
  "eval_task_category": {
    "other": "info"
  },
  "eval_task_status": {
    "closed": "info",
    "cancelled": "info"
  },
  "eval_order_status": {
    "archived": "info"
  },
  "eval_post_edu_req": {
    "high_school": "info"
  },
  "eval_user_type": {
    "sysadmin": "info"
  },
  "eval_submission_action": {
    "snapshot": "info"
  },
  "eval_priority": {
    "low": "info"
  },
  "eval_sla_status": {
    "closed": "info"
  },
  "eval_task_action": {
    "archive": "info"
  },
  "eval_gap_status": {
    "closed": "info"
  },
  "eval_verdict_category": {
    "focus": "success",
    "restructure": "danger"
  },
  "eval_degree_type": {
    "engineering": "info",
    "science": "info",
    "management": "info",
    "economics": "info",
    "arts": "info",
    "literature": "info",
    "law": "info",
    "education": "info",
    "medicine": "info",
    "agriculture": "info"
  },
  "eval_gb_level": {
    "section": "info",
    "division": "info"
  },
  "eval_comp_code": {
    "P10": "info",
    "P11": "info",
    "P11a": "info",
    "P11b": "info"
  },
  "eval_param_value_type": {
    "decimal": "info",
    "text": "info",
    "date": "info",
    "bool": "info",
    "json": "info"
  },
  "eval_file_prefix": {
    "产业图": "info",
    "岗位图": "info",
    "能力表": "info",
    "产业证据": "info"
  }
}

/**
 * 1.0 未实现取值 —— 展示层隐藏表（2026-11-01，用户明确要求「没实现的部分，不要显示」）
 *
 * 【为什么要这张表】
 *   字典里有不少「为将来预留」的取值，业务上 1.0 根本不产生。它们照样会被灌进下拉选项和
 *   状态标签，老师一看就会问「这个交叉审定什么时候出」。与其逐页 filter（漏一页就冒出来），
 *   不如在**统一取字典入口**这里摘掉。
 *
 * 【当前登记】
 *   · `eval_verdict_status.cross_audit`（交叉审核中，即「交叉审定」）—— 兄弟学院交叉审核 1.0 不实现：
 *     后端 `EvalVerdictServiceImpl#submitGateAudit` 只接受 `college` / `office` 两种闸门，
 *     学院初审通过后**直接**置 `office_audit` 进教务处审定，`cross_audit` 永远不会被写入。
 *     ⇒ 审定状态的下拉（三页筛选）、列表标签、详情标签里都不该出现它。
 *
 * 【刻意不动的两个】
 *   · `eval_gate_type.college_cross`（兄弟学院交叉审核**闸门**）：仍要留给审定留痕渲染历史数据
 *     （见 `views/division/index.vue` 顶部注释），且两个入口页的闸门下拉早已各自 filter 到
 *     college / office，不会再冒出来。这里再摘一次反而会让留痕显示英文码。
 *   · `eval_verdict_category` 五类结论（转型升级 / 交叉融合 …）：业务已实现，L3 不自动产出的
 *     由教务处人工调整给予，属正常值域，不能隐藏。
 *
 * ⚠ 副作用（已知且可接受）：隐藏后，若库里真存在该值的历史行，`<dict-tag>` 会退化成显示
 *   英文码（DictTag 的 showValue 兜底）。1.0 口径下该状态从不产生，等于零影响；
 *   将来真启用交叉审核时，删掉本表里的这一行即可恢复。
 */
const HIDDEN_DICT_VALUES = {
  eval_verdict_status: ['cross_audit']
}

/**
 * 摘掉 1.0 未实现的取值（见 HIDDEN_DICT_VALUES）。
 * ★ filter 返回新数组，不改动 `useDict` 的缓存，别处按原值域取用时不受影响。
 */
function hideUnimplemented(type, items) {
  const hidden = HIDDEN_DICT_VALUES[type]
  if (!hidden || !Array.isArray(items)) return items
  return items.filter(function (item) {
    return hidden.indexOf(item.value) === -1
  })
}

/**
 * 与后端 `list_class` 语义冲突、需要**强制覆盖**的取值（白名单）。
 *
 * 未登记的取值遵守「本表优先」原则：EL_TAG_TYPE_PATCH 已登记的，后端即使是 default
 * 也以本表为准（normalizeTagType 在非 force 时仅在后端为 default/空 才覆盖，而本表登记项
 * 后端恰已复位为 default，因此本表即生效）。
 *
 * 历史上 `eval_verdict_category.focus`（重点强化）后端曾给 danger 红，与「结构调整/限制撤销」
 * 负面语义撞色，原在前端 PATCH_FORCE_OVERRIDE 强制 success；现已把 focus/restructure 一并
 * 纳入 EL_TAG_TYPE_PATCH 并复位后端。
 *
 * ★ 2026-10-05 新增 `eval_chain_stage`：库内 list_class = up info / mid primary / down default，
 *   `up` 是非 default 的 info，按上面规则**不会被补丁覆盖**（仍然是灰），与用户口径
 *   「上游绿 / 中游蓝 / 下游橙」不符 → 三档一律登记强制覆盖（库与后端零改动）。
 */
const PATCH_FORCE_OVERRIDE = {
  eval_chain_stage: ['up', 'mid', 'down']
}

/**
 * 按补丁表修正标签样式。
 * 默认只覆盖「无效样式」（default / 空），让前端补色表保持权威；
 * 但对 PATCH_FORCE_OVERRIDE 登记的取值无条件覆盖。
 */
function normalizeTagType(type, items) {
  const patch = EL_TAG_TYPE_PATCH[type]
  if (!patch || !Array.isArray(items)) return items
  const forced = PATCH_FORCE_OVERRIDE[type] || []
  return items.map(function (item) {
    if (!Object.prototype.hasOwnProperty.call(patch, item.value)) return item
    const shouldForce = forced.indexOf(item.value) > -1
    if (!shouldForce && item.elTagType && item.elTagType !== 'default') return item
    return Object.assign({}, item, { elTagType: patch[item.value] })
  })
}

/**
 * 获取字典数据（**纯接口，无前端值域兜底**）
 *
 * 用法与原 `useDict` 一致，按字典类型名解构：
 * const { eval_expert_type } = useSztbDict('eval_expert_type')
 *
 * ★ 接口为空时返回空数组 —— 这是**故意**的：宁可页面上是个空下拉，
 *   也不要一份与后端不一致的选项被提交上去（写死值会直接被
 *   `IndustryRequiredCheck` 之类的按字典校验的校验器判非法）。
 *   若发现某字典为空，正确的处置是往 `sys_dict_data` 补种子数据，
 *   而不是在这里恢复一张本地值域表。
 *
 * ★ 标签色：经 EL_TAG_TYPE_PATCH 在本文件内着色（2026-09-28 起恢复前端权威）。
 * ★ 1.0 未实现的取值（如审定状态 `cross_audit` 交叉审核中）在此处**统一摘除**，
 *   见 HIDDEN_DICT_VALUES —— 各页不必再自己 filter。
 *
 * @param {...string} types 字典类型，可传多个
 * @returns {Object} 键为字典类型名的响应式字典集合
 */
export function useSztbDict(...types) {
  const dictRefs = useDict(...types)
  const result = {}
  types.forEach(function (type) {
    result[type] = computed(function () {
      const fromApi = dictRefs[type] ? dictRefs[type].value : null
      const items = Array.isArray(fromApi) && fromApi.length ? fromApi : dictValueFallback(type)
      return hideUnimplemented(type, normalizeTagType(type, items))
    })
  })
  return result
}

/**
 * 字典**值域**静态兜底 —— 接口为空 / 失败时把中文标签垫上。
 *
 * ★ 为什么放在这里：本文件的 `useSztbDict` 是四图五页的**统一取字典入口**，
 *   在源头垫一层，比让每个页面各自 `|| fallbackLabel(...)` 更稳（漏一个就又出英文码）。
 * ★ 与 `utils/voDictLabel.js#DICT_LABEL_FALLBACK` 是**同一份表**：那边管「值 → 中文」，
 *   这边管「值域兜底」，同源避免两处漂移。
 * ★ 只补**缺项**，接口已有的项原样保留（接口回来即覆盖，后端改字典这里无需动）。
 * ★ 明令禁止在此臆造值域：`DICT_LABEL_FALLBACK` 只收录库里确有的项。
 */
function dictValueFallback(type) {
  const table = DICT_LABEL_FALLBACK[type]
  if (!table) return []
  return Object.keys(table).map(function (value) {
    return { value: value, label: table[value] }
  })
}
