import { listSubmission } from '@/api/sztb/fill/submission'

/**
 * 「学院初审通过」口径的册子状态。
 *
 * ★ 冻结快照不改 status（`EvalSnapshotServiceImpl.freeze()` 只 `update snapshot_id`），
 *   所以一本册子定格后仍留在 locked —— 判「是否已定格」只能看 snapshotId 或快照记录表，
 *   不能看册子状态，否则定格完的行会「看不出已定格」，用户会反复点。
 *   `snapshot` 是存量遗留形态（现流程不再写它），一并取上以防漏。
 */
export const PASSED_STATUS = ['locked', 'snapshot']

/**
 * 「学院初审已通过」册子取数（教务处 / 学院管理员视角）
 *
 * 口径 = 册子状态 ∈ `PASSED_STATUS`
 *
 * ★ 为什么按 status 分两次查，而不是「拉全量再前端过滤」（2026-09-30 改）：
 *   1. 后端 `SubmissionQuery.status` 是**单值等值**过滤 ——
 *      实测 `?status=locked,snapshot`（逗号多值）返回 **0 条**，不能一次查两态；
 *   2. 更要紧的是**截断**：教务处一个学年下绝大多数册子还是 draft / college_audit，
 *      拉全量时它们先占满单页上限，真正要看的「初审通过」反而可能一条都进不来
 *      （旧实现即 `listSubmission({pageNum:1,pageSize:500})` + 前端筛，册子一多就静默漏数）。
 *      按状态精确查，过滤在服务端完成，不受无关数据挤压。
 *
 * ★ A 线平铺信封：取 `res.rows` / `res.total`；且 `pageNum` / `pageSize` **双必填**
 *   （漏 pageNum → 后端 `500 页码不能为空`）。
 * ★ 两个状态**互斥**（一本册子只有一个 status），无需去重；这里仍按 submissionId 兜一次，
 *   防止后端未来把 snapshot 改成「locked + 已冻结」的叠加语义。
 *
 * @param {number} [pageSize=500] 单个状态的单页上限
 * @returns {Promise<{rows: Array, total: number, truncated: boolean, failed: string[]}>}
 *   rows       已通过初审的册子（两态合并）
 *   total      两态在服务端的命中总数（用于判断是否被单页上限截断）
 *   truncated  是否被截断（命中数 > 实际取回数）
 *   failed     取数失败的 status 列表（空数组 = 全部成功）
 */
export async function fetchPassedSubmissions(pageSize = 500) {
  const settled = await Promise.allSettled(
    PASSED_STATUS.map((status) => listSubmission({ pageNum: 1, pageSize, status }))
  )

  const rows = []
  const seen = new Set()
  const failed = []
  let total = 0

  settled.forEach((res, i) => {
    if (res.status !== 'fulfilled') {
      failed.push(PASSED_STATUS[i])
      return
    }
    const list = res.value?.rows || []
    total += Number(res.value?.total ?? list.length) || 0
    list.forEach((row) => {
      const key = String(row?.submissionId ?? '')
      if (key && seen.has(key)) return
      if (key) seen.add(key)
      rows.push(row)
    })
  })

  return { rows, total, truncated: total > rows.length, failed }
}
