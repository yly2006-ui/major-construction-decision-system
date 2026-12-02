/**
 * 图谱表格 —— 页面数据（行/条目）与后端 payload 之间的**唯一**转换点
 *
 * 前端按「一行 + N 个多值列」渲染（`row.companies` 是 `[{id,text}]`），
 * 后端存的是栅格 JSON（`row.cells.enterprise` 是 `[{id,name,files}]`）。
 * 两套键名与条目字段都不同，转换全部收在这里，页面与接口层都不做映射：
 * 以后列名改了、或后端给条目加了附件字段，只动本文件。
 *
 * 后端形状（`FillChartSheet` 实体注释 + `ChartSheetSaveDto` 示例）：
 *   { columns: [{ key, label }],
 *     rows: [{ rowId, stage, name,
 *              cells: { enterprise:[{id,name,files:[]}], post:[], task:[],
 *                       knowledge:[], skill:[], course:[] } }] }
 * 服务端**原样存、不重排**，列的真相在前端 —— 所以 `columns` 也一并存进去，
 * 将来只读端（B 线渲染）不必反推列顺序。
 *
 * ★ 为什么不直接存前端的 `{id,text}`：后端口径里条目是 `{name,files}`，
 *   `files` 是附件挂载点（本期还没有上传入口，先固定 `[]`）。
 *   把 `text` 改写成 `name` 只多一行代码，却能让下游少一层兼容。
 * ★ `stage` 只有岗位图有值（up/mid/down），产业图固定空串。
 * ★ `name`（产业链名称）两张图都有：
 *     产业图 = 「AI 芯片」这种环节名；
 *     岗位图 = 「核心零部件」这种链段名（2026-11-08 甲方要求：岗位图也要能填名字，
 *     只写上/中/下游不够用）。老册子这个字段是空串，读出来就是空，不需要兼容分支。
 */

import { STAGES, colsOf, makeItem, uid } from './atlasSchema'

/** 前端列键 → 后端 cells 键。两张图共用的列（企业/岗位/课程）键名一致，便于下游统一取数 */
export const CELL_KEYS = {
  industry: {
    companies: 'enterprise',
    posts: 'post',
    tasks: 'task',
    knowledge: 'knowledge',
    skills: 'skill',
    courses: 'course'
  },
  post: {
    companies: 'enterprise',
    posts: 'post',
    projects: 'project',
    abilities: 'ability',
    courses: 'course'
  }
}

/** payload 结构版本：将来形状变了靠它分流（当前只有 v1） */
export const PAYLOAD_SCHEMA = 'chart-sheet/v1'

/** 首列（产业图=产业链名，岗位图=链段） */
function firstKeyOf(type) {
  return type === 'industry' ? 'name' : 'stage'
}

/** 列定义：首列 + 各多值列，供下游按顺序渲染表头 */
export function columnsOf(type) {
  return [
    { key: firstKeyOf(type), label: '产业链' },
    ...colsOf(type).map((c) => ({ key: CELL_KEYS[type][c.key], label: c.label }))
  ]
}

/* ============================ 页面 → 后端 ============================ */

function toCellItem(item) {
  const text = typeof item?.text === 'string' ? item.text.trim() : ''
  return {
    // id 只用于前端增删定位；后端只当字符串存，不解析
    id: item?.id || uid(),
    name: text,
    files: Array.isArray(item?.files) ? item.files : []
  }
}

/**
 * 行里有没有真人填的东西
 *
 * ★ 首列不能一刀切：
 *   · 产业图 `name` 是用户手填的产业链名 —— 有值就是填过了；
 *   · 岗位图 `stage` 是骨架**预置**的上/中/下游（`seedRows('post')` 直接给三段），
 *     它天然有值，绝不能拿来当「有内容」的证据，否则骨架行永远滤不掉。
 *   · 岗位图的 `name`（产业链名，2026-11-08 起可填）**算内容**：用户只写了
 *     「核心零部件」没填企业，那也是一行有效数据。
 */
function rowHasContent(type, row) {
  if (row.name) return true
  return Object.keys(row.cells).some((k) => Array.isArray(row.cells[k]) && row.cells[k].length > 0)
}

/**
 * 页面行 → 保存用 payload 对象（调用方再 JSON.stringify）
 *
 * 空条目（没填字、也没附件）会被丢掉：否则用户点了「+ 新增」又不填，
 * 每次重新打开都会多出一堆空行条目，看起来像数据越填越多。
 *
 * ★★ 空行同样丢掉，`rows` 只留**真填过的行**。这一条不是洁癖，而是
 *    「进度显示已完成」的判据：后端 `fill_chart_sheet.row_count` 数的是
 *    `payload.rows.length`，而 `FillCheckEngine#filledSheetTypes` 用它判断
 *    「这张图已用表格模式填过」→ 把 `industry.*` / `post.*` 的 BLOCK 降成 WARN
 *    → 工作台那一步直接点亮成「已完成」。骨架行一旦入 payload，用户一个字
 *    没填也会被判完成（2026-11-01 实测：2 行空骨架 → 产业图亮「已完成」）。
 *    row_count 与「有效行数」对齐后，这个误判自然消失。
 *
 * 整页一行有效内容都没有时 `rows` 是空数组 —— 「清空」正是靠这个把表写成空表。
 *
 * @param {'industry'|'post'} type 表格类型
 * @param {Array} rows 页面行数组
 * @returns {{schema: string, columns: Array, rows: Array}}
 */
export function toPayload(type, rows) {
  const cellKeys = CELL_KEYS[type]
  const list = Array.isArray(rows) ? rows : []
  const payloadRows = list
    .map((row) => {
      const cells = {}
      colsOf(type).forEach((col) => {
        cells[cellKeys[col.key]] = (Array.isArray(row[col.key]) ? row[col.key] : [])
          .map(toCellItem)
          .filter((it) => it.name || it.files.length)
      })
      const chainTexts = (type === 'post'
        ? (Array.isArray(row.chains) ? row.chains : []).map((it) => (typeof it?.text === 'string' ? it.text.trim() : ''))
        : [typeof row.chain === 'string' ? row.chain.trim() : '']
      ).filter(Boolean)
      return {
        rowId: row.id || uid(),
        stage: type === 'post' && STAGES.some((o) => o.value === row.stage) ? row.stage : '',
        // 产业链名称：`name` 仍是「、」拼好的字符串（老读法不改），
        // `names` 是数组（岗位图一个链段可挂多条，拆回来不靠切分隔符）
        name: chainTexts.join('、'),
        ...(type === 'post' ? { names: chainTexts } : {}),
        cells
      }
    })
    .filter((row) => rowHasContent(type, row))

  return {
    schema: PAYLOAD_SCHEMA,
    columns: columnsOf(type),
    rows: payloadRows
  }
}

/** payload 里是否有真填过的行（保存前用来决定「空表要不要发请求」） */
export function payloadHasContent(payload) {
  return Boolean(payload && Array.isArray(payload.rows) && payload.rows.length)
}

/* ============================ 后端 → 页面 ============================ */

/** 单元格数组 → 条目数组；兼容三种历史写法：字符串、{text}、{name,files} */
function fromCellItems(list) {
  const arr = Array.isArray(list) ? list : []
  const items = arr
    .map((it) => {
      if (typeof it === 'string') return makeItem(it)
      const text = typeof it?.name === 'string' ? it.name : typeof it?.text === 'string' ? it.text : ''
      const item = makeItem(text)
      if (Array.isArray(it?.files) && it.files.length) item.files = it.files
      if (it?.id) item.id = it.id
      return item
    })
    // 后端存的是「过滤后」的条目，这里再过滤一次是为了兜住手工改库 / 早期版本留下的空条目
    .filter((it) => it.text || (it.files && it.files.length))
  // 每格至少留一个空条目，否则整格只剩「新增」按钮，视觉上像坏了
  return items.length ? items : [makeItem()]
}

function fromApiRow(raw, type) {
  const cells = raw?.cells && typeof raw.cells === 'object' ? raw.cells : {}
  const row = { id: raw?.rowId || uid() }
  if (type === 'industry') {
    row.chain = typeof raw?.name === 'string' ? raw.name : ''
  } else {
    row.stage = STAGES.some((o) => o.value === raw?.stage) ? raw.stage : ''
    // 产业链名称：优先读 `names` 数组；老册子只有 `name`（「、」拼串）或干脆没有
    const names = Array.isArray(raw?.names)
      ? raw.names.map((t) => (typeof t === 'string' ? t.trim() : '')).filter(Boolean)
      : (typeof raw?.name === 'string' && raw.name.trim() ? raw.name.split('、').map((t) => t.trim()).filter(Boolean) : [])
    row.chains = names.length ? names.map((t) => makeItem(t)) : [makeItem()]
  }
  const cellKeys = CELL_KEYS[type]
  colsOf(type).forEach((col) => {
    row[col.key] = fromCellItems(cells[cellKeys[col.key]])
  })
  return row
}

/**
 * 后端 payloadJson → 页面行数组
 *
 * 解析失败 / 不是对象 / rows 不是数组时一律返回 null（调用方据此建空表），
 * 不抛错 —— 一行坏 JSON 不该让整页白屏。
 *
 * @param {string} payloadJson 后端原样存回来的字符串
 * @param {'industry'|'post'} type 表格类型
 * @returns {Array|null} 行数组；没有数据时为 null
 */
export function fromPayload(payloadJson, type) {
  if (typeof payloadJson !== 'string' || !payloadJson.trim()) return null
  let root = null
  try {
    root = JSON.parse(payloadJson)
  } catch (e) {
    return null
  }
  if (!root || typeof root !== 'object' || !Array.isArray(root.rows)) return null
  return root.rows.map((r) => fromApiRow(r, type))
}

/* ============================ 本机旧草稿 ============================ */

/**
 * 旧草稿的 localStorage 键
 *
 * 2026-11-01 上午这两页还是「纯本机草稿」（后端接口没出），内容存在这几个 key 里。
 * 接口上线后草稿不再写入，但**不能直接无视**：用户可能已经在那里录过一整张表，
 * 静默丢掉等于数据丢失。所以载入时若后端这张表还是空的（version=0），
 * 就把旧草稿读出来顶上，标明「待保存」，由用户点保存写回。
 */
const LEGACY_KEYS = {
  industry: 'mju:atlas:industry:v1',
  post: 'mju:atlas:post:v1'
}

/** 旧版单页双 tab 时期的大 key（只用来说明「更早的草稿不再迁移」，不做自动搬运） */
export const LEGACY_ALL_KEY = 'mju:atlas:draft:v1'

/**
 * 读取本机旧草稿
 *
 * @param {'industry'|'post'} type 表格类型
 * @returns {Array|null} 行数组（旧结构 `{id, chain|stage, companies:[{id,text}]}`）；没有则 null
 */
export function readLegacyDraft(type) {
  const key = LEGACY_KEYS[type]
  if (!key) return null
  let raw = null
  try {
    raw = window.localStorage.getItem(key)
  } catch (e) {
    return null // 隐私模式 / 存储被禁用：当作没有草稿
  }
  if (!raw) return null
  try {
    const data = JSON.parse(raw)
    return Array.isArray(data?.rows) && data.rows.length ? data.rows : null
  } catch (e) {
    return null
  }
}

/** 旧草稿已成功写入后端后清掉，避免下次又从本机顶上（后端口径才是唯一真相） */
export function dropLegacyDraft(type) {
  const key = LEGACY_KEYS[type]
  if (!key) return
  try {
    window.localStorage.removeItem(key)
  } catch (e) {
    /* ignore */
  }
}
