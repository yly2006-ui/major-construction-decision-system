import router from './router'
import { ElMessage } from 'element-plus'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { getToken } from '@/utils/auth'
import { isHttp, isPathMatch } from '@/utils/validate'
import { isRelogin } from '@/utils/request'
import useUserStore from '@/store/modules/user'
import useLockStore from '@/store/modules/lock'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'
import { landingPathForRole } from '@/utils/roleMenu'
import { resolveMyMajorId } from '@/utils/myMajor'

NProgress.configure({ showSpinner: false })

const whiteList = ['/login', '/register']

const isWhiteList = (path) => {
  return whiteList.some(pattern => isPathMatch(pattern, path))
}

function warnRouteNameConflicts(routes) {
  const existing = new Set(router.getRoutes().map((route) => route.name).filter(Boolean))
  const walk = (list) => {
    list.forEach((route) => {
      if (route.name && existing.has(route.name)) {
        console.warn(
          `[路由重名] 后端菜单「${route.meta?.title || route.path}」下发的 name="${route.name}" ` +
            `与既有路由重名，vue-router 会按名移除旧记录，该页面将落 404。` +
            `请给 src/router/index.js 里对应的静态路由换一个 name。`
        )
      }
      if (route.children?.length) walk(route.children)
    })
  }
  walk(routes)
}

import auth from '@/plugins/auth'

/**
 * ★ 2026-10-10：路由级错误自愈（对「站内跳转整页空白、刷新才恢复」的兜底）。
 *
 * 【现象（2026-10-09 前端同事录屏）】
 *   站内点「专业画像」→ URL 已变成 /#/profile/1，顶栏还在，正文整页空白；
 *   手动 F5 后同一地址正常渲染。本地用同版本 / 同账号 / 慢网均无法复现。
 *
 * 【机制（受控注入复现，100% 命中）】
 *   路由组件都是懒加载（`() => import(...)`）。只要新页组件在 setup/挂载阶段
 *   抛出**任何**异常，Vue 3.5 的 `locateNonHydratedAsyncRoot` 会紧接着抛
 *   `TypeError: Cannot read properties of null (reading 'component')`，
 *   vue-router 以 "uncaught error during route navigation" 上报 —— 此后 URL
 *   已变更而 `<router-view>` 永远渲染不出新页（旧页已卸载），只能手动刷新。
 *   触发源五花八门（dev 热更中的模块、某接口时序、组件内部对脏数据的解引用），
 *   但**表现与后果**一致：一次挂载异常 = 整页废掉。
 *
 *   另一类高发同症场景：发版 / Vite 依赖重优化后旧 chunk 404
 *   （"Failed to fetch dynamically imported module"），导航同样死在半路。
 *
 * 【处置】
 *   对这两类错误做**一次性整页自愈** —— 等价于用户手动 F5，但自动发生
 *   （reload 后全新挂载必然干净，同事的录屏里 F5 也正是这么恢复的）。
 *   按「目标路径」用 sessionStorage 计数防循环：每路径每会话最多自愈 2 次，
 *   超过说明是持续性错误（真 bug），不再刷新、原样抛给控制台排查。
 */
const ROUTE_RECOVER_KEY = 'mju:route-recover-counts'
const ROUTE_RECOVER_MAX = 2

router.onError((error, to) => {
  const msg = String((error && error.message) || error || '')
  const recoverable =
    /Failed to fetch dynamically imported module|Importing a module script failed|Loading (CSS )?chunk .* failed/i.test(msg) ||
    /Cannot read properties of null \(reading 'component'\)/.test(msg) ||
    // ★ 2026-10-10 实测新增：vite 预构建缓存不一致 → 懒加载链路上的模块在
    //   **初始化阶段**就抛 `TypeError: xxx is not a function`（实例：
    //   个人中心 vue-cropper chunk 断裂报 `isFunction2 is not a function`），
    //   导航同样死在半路 —— 站内点了没反应 / 空白。模块级断裂的自愈机制相同。
    /\b\w+ is not a function$/.test(msg)
  if (!recoverable || !to || !to.fullPath) return

  let counts = {}
  try { counts = JSON.parse(sessionStorage.getItem(ROUTE_RECOVER_KEY) || '{}') } catch (e) { counts = {} }
  const key = to.fullPath
  if ((counts[key] || 0) >= ROUTE_RECOVER_MAX) {
    console.error(`[路由自愈] "${key}" 已自愈 ${counts[key]} 次仍失败，停止自动刷新，保留原始错误供排查：`, error)
    return
  }
  counts[key] = (counts[key] || 0) + 1
  try { sessionStorage.setItem(ROUTE_RECOVER_KEY, JSON.stringify(counts)) } catch (e) { /* 存不上就少一层保护，不阻断 */ }

  // hash 模式：整页直达目标地址（带 base 与 #），replace 不留历史项
  const base = import.meta.env.BASE_URL || '/'
  console.warn(`[路由自愈] 页面挂载异常（${msg}），第 ${counts[key]} 次自动刷新恢复 → ${key}`)
  window.location.replace(window.location.origin + base + '#' + key)
})


function checkStaticRouteGuard(to) {
  const matched = (to.matched || []).slice().reverse() // 从最内层往外找，先命中子路由的门禁
  for (const record of matched) {
    const meta = record.meta || {}
    // 兼容 `meta.permissions`（权限串）与 `meta.roles`（角色）两种声明，口径同若依
    if (Array.isArray(meta.permissions) && meta.permissions.length) {
      if (!auth.hasPermiOr(meta.permissions)) {
        return `/401`
      }
      return true
    }
    if (Array.isArray(meta.roles) && meta.roles.length) {
      if (!auth.hasRoleOr(meta.roles)) {
        return `/401`
      }
      return true
    }
  }
  return true
}

router.beforeEach(async (to, from) => {
  NProgress.start()
  if (getToken()) {
    to.meta.title && useSettingsStore().setTitle(to.meta.title)
    const isLock = useLockStore().isLock
    if (to.path === '/login') {
      NProgress.done()
      return { path: '/' }
    }
    if (isWhiteList(to.path)) {
      return true
    }
    if (isLock && to.path !== '/lock') {
      NProgress.done()
      return { path: '/lock' }
    }
    if (!isLock && to.path === '/lock') {
      NProgress.done()
      return { path: '/' }
    }
    if (useUserStore().roles.length === 0) {
      isRelogin.show = true
      try {
        // 拉取user_info信息
        await useUserStore().getInfo()
        isRelogin.show = false
        // 根据roles权限生成可访问的路由
        const accessRoutes = await usePermissionStore().generateRoutes()
        // 开发环境先做一次重名体检（重名会让静态页面被静默移除 → 404）
        if (import.meta.env.DEV) {
          warnRouteNameConflicts(accessRoutes)
        }
        accessRoutes.forEach(route => {
          if (!isHttp(route.path)) {
            router.addRoute(route)
          }
        })
        // 重新导航到目标路由，确保动态路由已注册
        return { ...to, replace: true }
      } catch (err) {
        await useUserStore().logOut()
        ElMessage.error(err)
        return { path: '/' }
      }
    }
    // 角色落地页：登录后、以及点 logo 回首页时，按角色换落点
    // （学院管理员 → 专业台账，而不是他菜单里没有入口的决策驾驶舱）。
    //
    // ★ 生效范围 = **回首页**，而不是「一切进 /dashboard 的导航」。
    //   判据 = `to.redirectedFrom.path === '/'`。只有经根路径 `/`
    //   （`path: ''` → `redirect: '/dashboard'`）过来时才会命中。三个入口都走这条路：
    //     ① 登录成功 `router.push({ path: redirect || '/' })`
    //     ② 点左上角 logo（`<router-link to="/">`）
    //     ③ TagsView 关掉全部标签后 `router.push('/')`
    //
    // ⚠⚠ 不能只判 `to.path === '/dashboard'`（2026-09-27 实测修正）：
    //   教务处这类「落地页 ≠ 驾驶舱、但菜单里仍有『决策驾驶舱』」的角色，
    //   点该菜单会被无条件弹回落地页 —— **菜单永远点不动**。
    // ⚠ 也不能顺手拦「用户直接敲 URL / 刷新 /dashboard」：那种情形
    //   没有来自 `/` 的重定向，应当放行（用户明确要进驾驶舱）。
    // ⚠⚠ 必须比到 `'/'` 本身，**不能只判「redirectedFrom 有值」**：
    //   本文件上面那记 `return { ...to, replace: true }`（roles 未就绪时补跑
    //   getInfo 用）会触发一次二次导航，vue-router 会把该次导航的
    //   `redirectedFrom` 置成**当前路径** —— 于是「刷新 /dashboard」会被
    //   误判成「回首页」而被弹走（实测 30 组里错 4 组）。
    // ⚠⚠ 末尾的 `landing !== to.path` 也不是冗余判断，**去掉会死循环**：
    //   校领导 landing 恰好就是 `/dashboard`，守卫返回 `{ path: '/dashboard' }`
    //   会触发二次导航，vue-router 抛 `Infinite redirect in navigation guard`。
    //
    // 四种判据在 5 角色 × 6 场景下的实测对照（`_check_landing3.mjs`）：
    //   A 只判 to.path                        FAIL 13/30（含 5 处死循环）
    //   B + redirectedFrom 有值               FAIL  9/30（含 5 处死循环）
    //   C + landing !== to.path               FAIL  4/30（刷新驾驶舱被误弹）
    //   D + redirectedFrom.path === '/'       FAIL  0/30  ← 本实现
    // ★ 本分支位于「roles 已就绪」之后，所以冷启动（登录 / 刷新）也能立即判定。
    //
    // ★ 2026-09-28 补 `backFromLogin` 判据（用户实测录屏暴露的场景）：
    //   「已登录 → 退出登录 → 换账号登录」时，若依 logOut 会带着退出前页面跳
    //   `/login?redirect=/dashboard`，登录成功后 login.vue 直接 `push('/dashboard')`
    //   —— 这是一次**直接导航**，没有经过根路径 `/`，`enteredFromRoot` 永远不成立
    //   → 于是凡「退出再登录」的角色全部落回 /dashboard，落地页失效。
    //   修法：再加一条「上一跳来自 /login」的判据。时序上安全：登录后首次导航
    //   /dashboard 会先走上面 roles 未就绪分支并被 `return { ...to, replace }`
    //   重放一次，重放期间 currentRoute 仍是 /login，故 from.path === '/login'
    //   在真正判定那次依然成立。
    //   ⚠ 不会误伤已有场景：点顶部「决策驾驶舱」菜单（from=业务页）、刷新
    //   /dashboard（from=/dashboard）、直接敲 URL（from=任意非 /login 页）都不命中。
    //   redirect 指向具体业务页（如退出前在 /lists/index）时 to.path !== '/dashboard'，
    //   照旧尊重原意图，不拦。
    // ★ 2026-10-07：静态路由门禁。
    //   位置很关键：必须在「roles 未就绪 → getInfo + generateRoutes」那一支**之后**，
    //   否则冷启动（刷新 / 直敲 URL）时 permissions 还是空数组，会把有权限的人也判成无权限、
    //   一律弹 /401（典型的「刷新就 403、从菜单点进去就正常」）。
    //   也放在 landing 重定向**之前**：被拦的页面不应先被改成落地页再判权限。
    const guard = checkStaticRouteGuard(to)
    if (guard !== true) {
      NProgress.done()
      return guard
    }

    // ★ 2026-11-11：「专业画像」等无参页面先解析出本专业，再带着 ID 进页。
    //   背景：`/profile` 是后端菜单下发的无参路由（menu 2333），页面挂载后由
    //   portrait.vue 的 ensureMajorId() 调 router.replace('/profile/4') 改写地址 ——
    //   这等于**先渲染一次再整页重挂一次**，两次挂载之间夹着 out-in 过渡，
    //   任何一步卡住（过渡事件丢失、chunk 抖动）就是「URL 变了、正文空白、刷新才恢复」
    //   （2026-11-11 甲方测试记录第 3 条）。
    //   移到守卫里做：有专业就一次性落到带参地址，只挂载一次，页面内那段 replace 只留作兜底。
    //   ⚠ 只对 `/profile` 这一个入口生效，且只在「能解析出本专业」时才改写；
    //     解析不出（教务处 / 校领导 / 学院管理员）照旧进无参页显示空态，不臆造专业。
    if (to.path === '/profile' && !to.query.majorId) {
      try {
        // 兜底超时：接口抖动时最多让用户等 2.5 秒，之后照旧进无参页（页内还有一次 ensureMajorId）
        const mine = await Promise.race([
          resolveMyMajorId(),
          new Promise((resolve) => setTimeout(() => resolve(undefined), 2500))
        ])
        if (mine != null && router.hasRoute('MajorPortraitById')) {
          return { path: `/profile/${mine}`, query: to.query, replace: true }
        }
      } catch (e) {
        /* 解析失败不拦路：交给页面内的 ensureMajorId 兜底 */
      }
    }
    const landing = landingPathForRole(useUserStore().roles)
    const enteredFromRoot = Boolean(to.redirectedFrom) && to.redirectedFrom.path === '/'
    const backFromLogin = from.path === '/login'
    if (landing && to.path === '/dashboard' && (enteredFromRoot || backFromLogin) && landing !== to.path) {
      NProgress.done()
      return { path: landing, replace: true }
    }
    return true
  } else {
    // 没有token
    if (isWhiteList(to.path)) {
      // 在免登录白名单，直接进入
      return true
    }
    NProgress.done()
    // ★★ 登录后要回哪个页面：必须取「被路由重定向前」的**原始意图**，不能直接抄 `to.fullPath`。
    //
    //   访客打开 `http://localhost/` 时，根路由 `{ path: '', redirect: '/dashboard' }`
    //   会在守卫执行**之前**就把 `/` 变成 `/dashboard` —— 于是 `to.fullPath === '/dashboard'`。
    //   照抄进 redirect 的后果：登录成功后 `login.vue` 执行的是一次**直接**
    //   `router.push({ path: '/dashboard' })`，`to.redirectedFrom` 为空
    //   → 上面落地页守卫判据里的 `enteredFromRoot` 永远不成立
    //   → **所有角色一登录都落在决策驾驶舱**（用户 2026-09-27 报的就是这个）。
    //   实测（`_check_landing_login.mjs`，4 角色 × 4 入口 = 16 组）：major/office/college 打开 `/`
    //   全部落 `/dashboard`，FAIL 3/16；校领导因落地页本身就是驾驶舱而「看起来正常」。
    //
    //   改取 `to.redirectedFrom.fullPath` 即可还原成 `/`，登录后重新走一遍
    //   「经根路径进 /dashboard」的路径，守卫才认得出来（改后 FIX 版 FAIL 0/16）。
    //   ★ 用 `redirectedFrom.fullPath` 而不是 `.path`：保留原 query。
    //   ⚠ 这里**不做 encodeURIComponent** —— RuoYi 的 `login.vue` 把 redirect 当**路径**用
    //     （`router.push({ path: redirect.value })`），编码后的 `%3F` 会被当成路径字符；
    //     它另有 otherQueryParams 机制搬运非 redirect 的 query，保持原样最稳。
    const intent = (to.redirectedFrom && to.redirectedFrom.fullPath) || to.fullPath
    return `/login?redirect=${intent}` // 否则全部重定向到登录页
  }
})

router.afterEach(() => {
  NProgress.done()
})
