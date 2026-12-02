/**
 * 提交预检清单的展示过滤
 *
 * ★ 背景：2026-11-01 起产业图 / 岗位图改用**表格填报**（`fill_chart_sheet`），
 *   与老的 `fill_industry_map` / `fill_post_map` 完全脱钩。后端 `FillCheckEngine#relax`
 *   已经把这两张图相关的 BLOCK 降为 WARN，并在文案尾巴上加
 *   「（该图已改用表格填报，本轮暂不阻断）」。
 *
 * ★ 为什么前端还要再滤一道：这句尾巴是给**开发排查**看的，不是给专业负责人看的。
 *   表格里明明填了数据，预检清单却还挂着「至少挂接 2 条产业链，当前只挂了 0 条」——
 *   老表的计数对表格用户毫无意义，只会让人以为自己填错了。所以这类
 *   「已让位」的提醒不再展示。
 *
 * ★ 只滤**降级后的 WARN**：
 *   · 真 BLOCK（表格也没填、或参数关掉了让位）照常显示 —— 那是真的提交不了，
 *     藏起来会变成「点提交被拒但页面上找不到原因」；
 *   · 其他提醒（能力表低档位等）原样保留。
 *
 * ★ 匹配用「文案标记」而不是 code 前缀：code 前缀会连带命中同一前缀下的真阻断
 *   （如参数关闭时的 `industry.chain.count` BLOCK），那是必须看的。
 *   后端若改了这句文案，这里的过滤自然失效（退化为照常显示），不会误藏内容。
 */

/** 后端让位标记：`FillCheckEngine#relax` 拼在 message 末尾的那句 */
const SHEET_RELAX_MARK = '该图已改用表格填报'

/**
 * 是否属于「图已改表格填报，本轮暂不阻断」的降级提醒
 *
 * @param {object} item 预检条目 `{ code, level, message, target }`
 * @returns {boolean}
 */
export function isSheetRelaxedHint(item) {
  if (!item) return false
  // 真阻断永不过滤（severity 是页面 map 出来的展示字段，level 是服务端原字段）
  if (item.level === 'BLOCK' || item.severity === 'block') return false
  return String(item.message || '').includes(SHEET_RELAX_MARK)
}

/**
 * 过滤掉「已让位」的降级提醒，其余原序返回
 *
 * @param {Array} items 预检条目数组（blocks / warns 均可）
 * @returns {Array}
 */
export function visibleCheckItems(items) {
  return (Array.isArray(items) ? items : []).filter(
    (it) => it && typeof it === 'object' && !isSheetRelaxedHint(it)
  )
}
