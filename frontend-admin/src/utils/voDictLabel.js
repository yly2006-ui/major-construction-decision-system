/**
 * 聚合接口漏回填字典 label 时的前端兜底 —— 全仓唯一一份，别在页面里再抄一遍。
 *
 * ── 为什么要兜底（2026-09-30 探针实测，同一批数据两个接口口径不一致）──
 * `/sztb/fill/submission/detail/{id}`（聚合接口，四图一表/评分材料一次取回）在服务层
 * **漏了字典 label 的回填**，同字段恒为 null：
 *     industryMap/list → schoolPositionLabel="智能制造" ／ detail 同字段 = null
 *     postMap/list     → eduReqLabel="本科"              ／ detail 同字段 = null
 *     abilitySelf/list → dimLabel="师资队伍"              ／ detail 同字段 = null
 *   （证据企业行的 `entRoleLabel` 同样缺失；岗位图的 `chainName`/`linkName` 也缺，
 *     那两项是「主数据名」不是字典 label，判定方式不同，见 my-major.vue#ensureIndustryNames）
 * 根因在后端 `SubmissionServiceImpl`：`toIndustryMapVos` / `toPostMapVos` 与
 * `vo.setAbilities(...)` 各自复刻了一套精简转换，只填主数据名、没调字典回填
 * （对照 `IndustryMapServiceImpl#fillChainLabels`、`PostMapServiceImpl` 的
 *  `setEduReqLabel`、`AbilitySelfServiceImpl#toVos` 的 `setDimLabel`，那三处都有）。
 * ⇒ 前端若直接写 `row.schoolPositionLabel || row.schoolPosition`，就会把英文码
 *   `intelligent_mfg` 甩给用户（专业填报摘要页中过招）。
 *   ⚠ 2026-09-30 起**专家评分页已改走** `/sztb/expert/material/{id}`（后端提交 b7e2fad 新增）——
 *     那条路径的 ChartRowVo / ChartStageVo 把取值都转成了**名称**，不再需要本兜底；
 *     本表继续服务于专业填报摘要页（my-major.vue）等仍在使用 submission/detail 的页面。
 *
 * ── 兜底两级（服务端下发的字段永远优先）──
 *   ① 字典接口：传 `useSztbDict(...)` 拿到的 ref 进 `labelFromDict()`
 *      （⚠ 专家端 `review_expert` 权限集很窄，字典接口可能无权 → 会返回空）
 *   ② 静态映射 `DICT_LABEL_FALLBACK`：**只收录库里确有的项**，缺项仍回落原始码，绝不臆造
 * 后端补齐回填后这两级自动失效，调用方不需要回头删代码。
 *
 * ── 用法（两级串起来，写成一行）──
 *   const { eval_school_position } = useSztbDict('eval_school_position')
 *   dictLabel('eval_school_position', row.schoolPosition)   // 内部：labelFromDict || fallbackLabel
 * 模板里一律 `{{ row.xxxLabel || dictLabel('类型', row.xxxCode) || '—' }}` —— 顺序别反。
 */

/**
 * 字典静态兜底表。值域与 `/system/dict/data/type/{type}` 保持一致（改库需同步这里）。
 * 键 = dictType，值 = { 字典值: 中文标签 }
 */
export const DICT_LABEL_FALLBACK = {
  /** 学校切入位置（产业图挂接行） */
  eval_school_position: {
    product_design: '产品设计',
    intelligent_mfg: '智能制造',
    industrial_ctrl: '工业控制',
    industrial_software: '工业软件',
    digital_ops: '数字化运营',
    tech_service: '技术服务与人才培训'
  },
  /** 岗位学历需求（岗位图） */
  eval_post_edu_req: {
    high_school: '高中及以下',
    college: '专科',
    bachelor: '本科',
    master: '硕士',
    doctor: '博士'
  },
  /**
   * 岗位数据来源（岗位图）。★ 值域以 sys_dict_data 为准（2026-10-03 实测）：
   * enterprise_survey=企业调研 / job_platform=招聘平台数据 / alumni=校友访谈。
   * ⚠ 曾把第三项写成自造的 `alumni_interview`（当时按命名风格猜的）——它被
   * optionsWithFallback() 并进下拉后成了「第二个校友访谈」选项，选中提交即被
   * 后端 checkSourceFlags 逐段校验拒绝（数据来源非法：alumni_interview）。
   * 兜底表只许收录库里确有的码值，绝不臆造。
   */
  eval_post_source: {
    enterprise_survey: '企业调研',
    job_platform: '招聘平台数据',
    alumni: '校友访谈'
  },
  /** 能力表五维 */
  eval_ability_dim: {
    faculty: '师资队伍',
    course: '课程体系',
    training: '实训条件',
    enterprise: '企业合作',
    cost: '办学成本'
  },
  /** 证据企业在链上的角色（产业图证据行） */
  eval_ent_attr: {
    dragon: '链上龙头',
    dragon_support: '龙头配套',
    normal: '一般'
  }
}

/**
 * 从字典接口结果里取中文标签（服务端 ref 优先）
 *
 * @param {import('vue').Ref<Array>|undefined} dictRef `useSztbDict(type)` 返回的 ref
 * @param {string|number} value 字典值（原始码）
 * @returns {string} 中文标签；字典里没有 / 接口未就绪 → ''
 */
export function labelFromDict(dictRef, value) {
  if (value === null || value === undefined || value === '') return ''
  const items = (dictRef && dictRef.value) || []
  const hit = items.find((i) => String(i.value) === String(value))
  return (hit && hit.label) || ''
}

/**
 * 静态表兜底（字典接口无权/未就绪时用）
 *
 * @param {string} type dictType
 * @param {string|number} value 字典值（原始码）
 * @returns {string} 中文标签；表里没有 → ''（**不回落原始码**，由调用方决定怎么显示）
 */
export function fallbackLabel(type, value) {
  if (value === null || value === undefined || value === '') return ''
  return (DICT_LABEL_FALLBACK[type] || {})[value] || ''
}

/**
 * 字典值 → 中文标签的通用解析器：字典接口优先，静态表兜底。
 *
 * @param {Record<string, import('vue').Ref<Array>>} refs 形如 { eval_school_position } 的 ref 表
 * @param {string} type dictType
 * @param {string|number} value 字典值
 * @returns {string} 中文标签；两级都查不到 → ''
 */
export function dictLabelOf(refs, type, value) {
  return labelFromDict(refs && refs[type], value) || fallbackLabel(type, value)
}
