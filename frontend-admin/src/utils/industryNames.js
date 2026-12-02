/**
 * 产业链 / 环节**名称**兜底 —— 全仓唯一一份。
 *
 * ── 为什么需要它（2026-09-30 探针实测，同一批数据两个接口口径不一致）──
 * 聚合接口 `GET /sztb/fill/submission/detail/{id}` 返回的岗位图 / 产业图行里，
 * **链与环节的名称恒为 null**，只剩裸 id：
 *
 *   岗位图 posts[0]（主数据 fill_post_map: chain_id=6005, link_id=6206, edu_req=bachelor）
 *     ╭ submission/detail/914        ╭ postMap/list?submissionId=914
 *     │ chainId: 6005, chainName: null      chainName: "智能通信服务产业链"
 *     │ linkId : 6206, linkName : null      linkName : "运营服务"
 *     │ eduReq : bachelor                   eduReqLabel: "本科"
 *   产业图 industryMaps[0]
 *     │ chainName: "集成电路设计产业链"  ← 后端 SubmissionServiceImpl#fillChainLabels 只填了这一个
 *     │ linkName : null, growthLinkName: null, schoolPositionLabel: null
 *
 *  ⇒ 页面上就是「产业链 / 链上环节」两列空白（专家评分页、专业填报页都中过招）。
 *  ⚠ 注意和 `utils/voDictLabel.js` 的分工：那边管**字典值 → 中文**（学历需求 / 切入位置 /
 *    能力维度 / 企业角色）；这边管**主数据 id → 名称**（链 / 环节），两者不是一回事。
 *
 * ── 名称从哪来 ──
 *   ① 服务端已下发名称 → 优先（后端补齐回填后本工具自动失效）
 *   ② `industryMap/options/chain` + `options/link`（填报页选值用的同一份接口）
 *   ③ 调用方 `seed()` 灌进来的「已知链名」——例如聚合接口的 industryMaps 有 chainName。
 *      ★ 这条对专家端很关键：`review_expert` **未授** `sztb:industryMap:query`（实测
 *        sys_role_menu 无菜单 2307，与后端注释「四角色全有」不符）⇒ 生产上 ② 会 403，
 *        但按 BR-FILL-03「岗位的链只能选本册子已挂接的链」，③ 足以覆盖岗位图的链名。
 *
 * ── 用法 ──
 *   const { seed, ensure, chainNameOf, linkNameOf } = useIndustryNames()
 *   seed(industryMaps.value)                       // 先灌已知链名（可选但推荐）
 *   await ensure([...industryMaps.value, ...posts.value])
 *   模板：{{ chainNameOf(row) || (row.chainId != null ? '链 #' + row.chainId : '—') }}
 */

import { reactive, ref } from 'vue'
import { listChainOptions, listChainLinkOptions } from '@/api/sztb/fill/industryMap'

/** 从一行数据里尽力取「链名」（服务端字段名有 chainName / name 两种写法） */
function nameFromRow(row) {
  return (row && (row.chainName || row.name)) || ''
}

/**
 * 建一套「链 / 环节名称」缓存与解析器。
 * 每次调用返回独立缓存（页面级单例，别跨页面共享）。
 */
export function useIndustryNames() {
  /** chainId(str) → chainName */
  const chainNameCache = reactive({})
  /** chainId(str) → ChainLinkOptionVo[] */
  const linkCache = reactive({})
  /** 已尝试加载过环节的 chainId（避免重复请求） */
  const linkLoaded = reactive({})
  /** 环节选项接口不可用（未授权 / 网络失败）—— 调用方可据此把「补不到名」与「本来就没填」分开 */
  const linkUnavailable = ref(false)

  /** 灌入已知链名（服务端已下发名称的行；**只补空，不覆盖已缓存值**） */
  function seed(rows) {
    ;(rows || []).forEach((r) => {
      const id = r && r.chainId
      const name = nameFromRow(r)
      if (id != null && name && !chainNameCache[String(id)]) {
        chainNameCache[String(id)] = name
      }
    })
  }

  /**
   * 按行集合补齐链名与环节名。
   * ★ 全程静默降级：名称只是展示，取不到不该阻断主流程，更不该弹错。
   */
  async function ensure(rows) {
    const list = (rows || []).filter(Boolean)
    seed(list)

    const chainIds = new Set()
    list.forEach((r) => {
      if (r.chainId != null) chainIds.add(String(r.chainId))
    })
    if (!chainIds.size) return

    // ① 链名：一次性全量（含停用链之外的兜底；失败就靠 seed 的那份）
    try {
      const res = await listChainOptions(true)
      ;(res && res.data ? res.data : []).forEach((c) => {
        if (c && c.chainId != null && c.chainName) {
          chainNameCache[String(c.chainId)] = c.chainName
        }
      })
    } catch (e) {
      /* 名称兜底失败不阻断主流程 */
    }

    // ② 环节名：按链逐个取（条数不设上限，实际量级小）
    await Promise.all(
      [...chainIds].map(async (id) => {
        if (linkLoaded[id]) return
        linkLoaded[id] = true
        try {
          const res = await listChainLinkOptions(id, true)
          linkCache[id] = (res && res.data) || []
        } catch (e) {
          linkCache[id] = []
          linkUnavailable.value = true
        }
      })
    )
  }

  /** 产业链名：服务端优先 → 缓存兜底 → ''（由调用方决定回落什么） */
  function chainNameOf(row) {
    if (!row) return ''
    if (row.chainName) return row.chainName
    return row.chainId != null ? chainNameCache[String(row.chainId)] || '' : ''
  }

  /** 链上环节名：服务端优先 → 缓存兜底 → '' */
  function linkNameOf(row) {
    if (!row) return ''
    if (row.linkName) return row.linkName
    if (row.linkId == null) return ''
    const links = linkCache[String(row.chainId)] || []
    const hit = links.find((l) => String(l.linkId) === String(row.linkId))
    return hit ? hit.linkName : ''
  }

  return { seed, ensure, chainNameOf, linkNameOf, linkUnavailable }
}
