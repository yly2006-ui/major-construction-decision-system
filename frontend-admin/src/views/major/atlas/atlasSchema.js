/**
 * 图谱填报 · 数据结构定义（产业图 / 岗位图 两个页面共用）
 *
 * 甲方样例（2026-11-01 提供两张图，是两个**独立页面**）：
 *   · 产业图 7 列：产业链 → 典型企业 → 核心岗位 → 典型工作任务 → 知识模块 → 技能模块 → 核心课程
 *   · 岗位图 6 列：产业链（上/中/下游）→ 典型企业 → 岗位链 → 典型项目 → 技术能力链 → 课程链
 *
 * ★ 多值列一律是条目数组 `[{ id, text }]`，不是逗号拼接字符串：
 *   条目要能单独删除、要保留录入顺序，拼成字符串后含逗号的条目就再也拆不回来。
 * ★ `id` 只用于 v-for key 和删除定位，不参与入库（后端若不需要可忽略）。
 */

let uidSeed = 0

export function uid() {
  uidSeed += 1
  return `it_${Date.now().toString(36)}_${uidSeed}`
}

export function makeItem(text = '') {
  return { id: uid(), text }
}

/* ============================ 列定义 ============================ */

/** 产业图：首列（产业链名）单列输入，其余 6 列是多值格 */
export const INDUSTRY_COLS = [
  { key: 'companies', label: '典型企业', placeholder: '企业名称' },
  { key: 'posts', label: '核心岗位', placeholder: '岗位名称' },
  { key: 'tasks', label: '典型工作任务', placeholder: '工作任务' },
  { key: 'knowledge', label: '知识模块', placeholder: '知识模块' },
  { key: 'skills', label: '技能模块', placeholder: '技能要求' },
  { key: 'courses', label: '核心课程', placeholder: '课程名称' }
]

/** 岗位图：首列（链段）是下拉，其余 5 列是多值格 */
export const POST_COLS = [
  { key: 'companies', label: '典型企业', placeholder: '企业名称' },
  { key: 'posts', label: '岗位链', placeholder: '岗位名称' },
  { key: 'projects', label: '典型项目', placeholder: '典型项目' },
  { key: 'abilities', label: '技术能力链', placeholder: '技术能力' },
  { key: 'courses', label: '课程链', placeholder: '课程名称' }
]

export const STAGES = [
  { value: 'up', label: '上游' },
  { value: 'mid', label: '中游' },
  { value: 'down', label: '下游' }
]

export const INDUSTRY_KEYS = INDUSTRY_COLS.map((c) => c.key)
export const POST_KEYS = POST_COLS.map((c) => c.key)

/** 按 type 取列定义 / 多值列键名 / 表头文字 */
export function colsOf(type) {
  return type === 'industry' ? INDUSTRY_COLS : POST_COLS
}

export function keysOf(type) {
  return type === 'industry' ? INDUSTRY_KEYS : POST_KEYS
}

export function headsOf(type) {
  return ['产业链', ...colsOf(type).map((c) => c.label)]
}

/* ============================ 行的构造与规整 ============================ */

/** 空白行：每个多值列预置一个空条目，避免整格只剩「新增」按钮 */
export function emptyRow(type) {
  const row = { id: uid() }
  if (type === 'industry') {
    // 产业图一行就是一条产业链，名称只有一个
    row.chain = ''
    INDUSTRY_KEYS.forEach((k) => {
      row[k] = [makeItem()]
    })
  } else {
    // ★ 岗位图一行 = 一个链段，但链段下可能挂多条产业链（「上游：核心零部件、原材料」），
    //   所以这里与其它多值列同构，用条目数组而不是单个字符串
    row.stage = ''
    row.chains = [makeItem()]
    POST_KEYS.forEach((k) => {
      row[k] = [makeItem()]
    })
  }
  return row
}

/** 老草稿 / 未来后端返回的字符串数组，统一补成条目数组 */
function normalizeItems(list) {
  const arr = Array.isArray(list)
    ? list.map((it) => {
        if (typeof it === 'string') return makeItem(it)
        return { id: it?.id || uid(), text: typeof it?.text === 'string' ? it.text : '' }
      })
    : []
  return arr.length ? arr : [makeItem()]
}

/** 把一份原始行数据（后端 / 旧草稿）规整成页面可用的行对象 */
export function normalizeRow(raw, type) {
  const row = { id: raw?.id || uid() }
  if (type === 'industry') {
    row.chain = typeof raw?.chain === 'string' ? raw.chain : ''
    INDUSTRY_KEYS.forEach((k) => {
      row[k] = normalizeItems(raw?.[k])
    })
  } else {
    row.stage = STAGES.some((o) => o.value === raw?.stage) ? raw.stage : ''
    // 兼容三种历史写法：chains（多值，现行）、chain（早期的单字符串）、都没有
    if (Array.isArray(raw?.chains)) {
      row.chains = normalizeItems(raw.chains)
    } else if (typeof raw?.chain === 'string' && raw.chain.trim()) {
      row.chains = [makeItem(raw.chain.trim())]
    } else {
      row.chains = [makeItem()]
    }
    POST_KEYS.forEach((k) => {
      row[k] = normalizeItems(raw?.[k])
    })
  }
  return row
}

/** 初始骨架：产业图 2 行待填；岗位图 上/中/下游 各一段 */
export function seedRows(type) {
  if (type === 'industry') return [emptyRow('industry'), emptyRow('industry')]
  return STAGES.map((o) => ({ ...emptyRow('post'), stage: o.value }))
}

/* ---------------------------- 岗位图链段（最多三段，每段一行） ---------------------------- */

/**
 * 已被占用的链段
 *
 * @param {Array} rows 全部行
 * @param {Object} [skipRow] 排除这一行（给下拉选项判重时用：自己占的段不该禁自己）
 * @returns {Set<string>} 形如 {'up','mid'}
 */
export function usedStages(rows, skipRow) {
  const set = new Set()
  ;(Array.isArray(rows) ? rows : []).forEach((r) => {
    if (!r || r === skipRow) return
    if (STAGES.some((o) => o.value === r.stage)) set.add(r.stage)
  })
  return set
}

/** 下一个还空着的链段；三段都占了返回 ''（这是「不能再新增」的判据） */
export function nextFreeStage(rows) {
  const free = STAGES.find((o) => !usedStages(rows).has(o.value))
  return free ? free.value : ''
}

/** 三段是否已经占满（岗位图最多三行：上/中/下游各一行） */
export function postStageFull(rows) {
  return usedStages(rows).size >= STAGES.length
}

/** 把 source 行里非空、且 target 没有的条目并进 target（链段重复时的兜底，别丢内容） */
function mergeItems(target, source) {
  // 产业链名称同理：来源行有、目标行没有的，接过来，别让合并把名字吞掉
  const tgtChains = Array.isArray(target?.chains) ? target.chains : (target.chains = [])
  const srcChains = Array.isArray(source?.chains) ? source.chains : []
  srcChains.forEach((it) => {
    const text = typeof it?.text === 'string' ? it.text.trim() : ''
    if (!text) return
    if (tgtChains.some((x) => (x.text || '').trim() === text)) return
    tgtChains.push({ id: uid(), text })
  })
  POST_KEYS.forEach((k) => {
    const tgt = Array.isArray(target[k]) ? target[k] : (target[k] = [])
    const src = Array.isArray(source?.[k]) ? source[k] : []
    src.forEach((it) => {
      const text = typeof it?.text === 'string' ? it.text.trim() : ''
      if (!text) return
      if (tgt.some((x) => (x.text || '').trim() === text)) return
      tgt.push({ id: uid(), text })
    })
  })
}

/**
 * 岗位图读回后整理成「上游 → 中游 → 下游」三行
 *
 * 落库时**空行不入 payload**（见 atlasPayload#toPayload），所以只填了上游一段的话，
 * 库里只有那一段。直接渲染会出现「明明是三段表，打开却只剩一行」，让人以为另外两段丢了。
 * 这里按 STAGES 顺序把有内容的三段放回原位，缺的段补一行空骨架 ——
 * 只在展示层补，保存时又会被滤掉，不会反过来污染 row_count。
 *
 * ★ 2026-11-02：链段最多三段且不可重复。老数据里可能已经有 4 行 / 两行同为「上游」，
 *   所以这里顺手收口：同段只留第一行，重复行的条目**并入**保留行（不悄悄丢内容）；
 *   没选链段的行塞进空着的段，三段都满了就并进下游。
 *
 * @param {Array} rows 后端读回的行
 * @returns {Array} 恰好三行（上游 / 中游 / 下游）
 */
export function padPostStages(rows) {
  const list = Array.isArray(rows) ? rows : []
  const byStage = new Map()
  const pending = []
  list.forEach((r) => {
    if (!r) return
    const v = STAGES.some((o) => o.value === r.stage) ? r.stage : ''
    if (v && !byStage.has(v)) byStage.set(v, r)
    else pending.push({ row: r, stage: v })
  })
  pending.forEach(({ row, stage }) => {
    if (stage) {
      mergeItems(byStage.get(stage), row)
      return
    }
    const free = STAGES.find((o) => !byStage.has(o.value))
    if (free) byStage.set(free.value, { ...row, stage: free.value })
    else mergeItems(byStage.get(STAGES[STAGES.length - 1].value), row)
  })
  return STAGES.map((o) => byStage.get(o.value) || { ...emptyRow('post'), stage: o.value })
}

