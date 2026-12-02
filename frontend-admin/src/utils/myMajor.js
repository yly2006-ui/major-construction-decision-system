/**
 * 「我的专业」解析（专业负责人视角）
 *
 * 【为什么需要它】
 *   专业负责人的菜单里有 `/profile`（专业画像）这类**无参路由** —— 点菜单进来时
 *   页面拿不到 majorId，只能显示「未指定专业」，但系统其实是知道他的专业的：
 *   绑定关系在 `sys_user_ext.major_id`，服务层（FillPermissionSupport）已据此
 *   对册子做了行级收窄。这里做的是**把系统已知的绑定专业读回来**，
 *   供无参页面回填 / 回退，绝不臆造专业ID。
 *
 * 【角色门禁 —— 只对专业负责人生效】
 *   「我的专业」这层语义只对专业负责人成立。教务处 / 校领导 / 学院管理员调
 *   `listSubmission` 时**没有行级收窄**，返回的是多个专业的册子，照第一条认领
 *   会把别人的专业当成「我的专业」—— 张冠李戴比空态更糟。故先用
 *   `resolveMenuRole(roles) === 'major'` 挡一道；其余角色要看画像请带参进入。
 *
 * 【两条取数路，按「权限是否本就在专业负责人授权集内」排序】
 *   ① `listSubmission` —— 服务层按 `sys_user_ext.major_id` 行级收窄，
 *      返回的任一条册子都带着本人专业的 majorId；权限 `sztb:submission:list`
 *      本就在他的授权集内，最稳，不需要新增权限。
 *   ② `listUserRoleBindings` —— 一份册子都还没有的新账号兜底
 *      （majorId 直接挂在绑定行上）。⚠ 权限 `sztb:userRoleOverview:query`
 *      **不在**专业负责人授权集内，当前 dev 关掉了方法级鉴权
 *      （`sztb.security.permission-enabled: false`）才调得通；
 *      一旦打开方法级鉴权它必然 403 → 这里静默降级，绝不让它阻断页面。
 *
 * 【缓存】
 *   画像总览与五张子页会反复回到这个入口，没必要每跳一次就打一遍台账接口。
 *   结果按「用户 + TTL」缓存；换账号自动失效；并发调用合并成一次请求。
 *
 * @returns {Promise<number|null>} 专业ID；两条路都不通时返回 null
 */

import { listSubmission } from '@/api/sztb/fill/submission'
import { listUserRoleBindings } from '@/api/sztb/support/userRole'
import { resolveMenuRole } from '@/utils/roleMenu'
import useUserStore from '@/store/modules/user'

/** 缓存有效期：60s 足够覆盖「画像 ↔ 子页」来回跳转，又不会长期挡住管理员改绑 */
const TTL_MS = 60 * 1000

/** @type {{ uid: number|string|null, at: number, value: number|null|undefined, promise: Promise|null }} */
let cache = { uid: null, at: 0, value: undefined, promise: null }

/** 清空缓存（登出 / 换账号 / 明确知道绑定关系变了时调用） */
export function clearMyMajorIdCache() {
  cache = { uid: null, at: 0, value: undefined, promise: null }
}

/** 走两条路真查一次 */
async function fetchMyMajorId() {
  try {
    const res = await listSubmission({ pageNum: 1, pageSize: 50 })
    // ★ 2026-10-09：优先认服务端标出的「当前该填的那一份」（`SubmissionVo#current`）。
    //   本函数只为读出**本人专业ID**，按行级收窄后各行 majorId 本就相同，
    //   但跟服务端的判定口径保持一致，避免两处对「哪一份算数」再各自解释一遍。
    const rows = res.rows || []
    const hit = rows.find((r) => r.current && r.majorId != null) || rows.find((r) => r.majorId != null)
    if (hit) return hit.majorId
  } catch (e) {
    /* 落到 ② */
  }
  try {
    const res = await listUserRoleBindings()
    const uid = useUserStore().id
    const hit = (res.data || []).find(
      (b) => b.majorId != null && String(b.userId) === String(uid)
    )
    if (hit) return hit.majorId
  } catch (e) {
    /* 两条路都不通 → null */
  }
  return null
}

/**
 * 解析「当前账号绑定的专业ID」
 *
 * @returns {Promise<number|null>} 专业ID；解析不出返回 null（调用方按「未指定专业」处理）
 */
export async function resolveMyMajorId() {
  const userStore = useUserStore()

  // ★ 「我的专业」只对专业负责人成立。
  //   教务处 / 校领导 / 学院管理员调 `listSubmission` 时**没有行级收窄**，返回的是
  //   多个专业的册子；照第一条认领会把别人的专业当成「我的专业」——张冠李戴比空态更糟。
  //   这些角色要看画像，请从「专业台账」点「查看画像 →」（带参进入 `/profile/:majorId`）。
  if (resolveMenuRole(userStore.roles) !== 'major') return null

  const uid = userStore.id
  // store 尚未就绪时不缓存，避免把「读不到用户」当成一次有效结果固化下来
  if (uid == null) return fetchMyMajorId()

  const now = Date.now()
  if (cache.uid === uid) {
    if (cache.value !== undefined && now - cache.at < TTL_MS) return cache.value
    if (cache.promise) return cache.promise
  }

  const promise = fetchMyMajorId()
  cache = { uid, at: now, value: undefined, promise }
  const value = await promise
  cache = { uid, at: Date.now(), value, promise: null }
  return value
}
