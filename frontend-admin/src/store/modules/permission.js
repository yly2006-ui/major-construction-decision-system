import auth from '@/plugins/auth'
import router, { constantRoutes, dynamicRoutes } from '@/router'
import { getRouters } from '@/api/menu'
import Layout from '@/layout/index'
import ParentView from '@/components/ParentView'
import InnerLink from '@/layout/components/InnerLink'

// 匹配views里面所有的.vue文件
const modules = import.meta.glob('./../../views/**/*.vue')

const usePermissionStore = defineStore(
  'permission',
  {
    state: () => ({
      routes: [],
      addRoutes: [],
      defaultRoutes: [],
      topbarRouters: [],
      sidebarRouters: []
    }),
    actions: {
      setRoutes(routes) {
        this.addRoutes = routes
        this.routes = constantRoutes.concat(routes)
      },
      setDefaultRoutes(routes) {
        this.defaultRoutes = constantRoutes.concat(routes)
      },
      setTopbarRoutes(routes) {
        this.topbarRouters = routes
      },
      setSidebarRouters(routes) {
        this.sidebarRouters = routes
      },
      generateRoutes(roles) {
        return new Promise(resolve => {
          // 向后端请求路由数据
          getRouters().then(res => {
            const sdata = JSON.parse(JSON.stringify(res.data))
            const rdata = JSON.parse(JSON.stringify(res.data))
            const defaultData = JSON.parse(JSON.stringify(res.data))
            const sidebarRoutes = filterAsyncRouter(sdata)
            const rewriteRoutes = filterAsyncRouter(rdata, false, true)
            const defaultRoutes = filterAsyncRouter(defaultData)
            const asyncRoutes = filterDynamicRoutes(dynamicRoutes)
            asyncRoutes.forEach(route => { router.addRoute(route) })
            this.setRoutes(rewriteRoutes)
            this.setSidebarRouters(constantRoutes.concat(sidebarRoutes))
            this.setDefaultRoutes(sidebarRoutes)
            this.setTopbarRoutes(defaultRoutes)
            resolve(rewriteRoutes)
          })
        })
      }
    }
  })

/**
 * 旧填报页（2026-11-01 甲方要求隐藏，代码与数据保留）
 *
 * 这两条菜单由后端 sys_menu(2298/2299) 下发，但页面已被 `/atlas/industry|post` 取代。
 * 在这里摘掉菜单，比改共享库 sys_menu 更安全：刷新前端即生效，后端不动。
 */
const HIDDEN_LEGACY_COMPONENTS = ['fill/industry/index', 'fill/post/index']

// 遍历后台传来的路由字符串，转换为组件对象
function filterAsyncRouter(asyncRouterMap, lastRouter = false, type = false) {
  return asyncRouterMap.filter(route => {
    // 2026-11-01 甲方要求「旧填报方式隐藏、代码保留」：后端 sys_menu 里仍挂着
    // fill/industry/index、fill/post/index 两条旧菜单，这里在路由生成阶段直接摘掉，
    // 原页面文件与接口都不删，历史数据仍可通过新表格页/接口查看。
    if (HIDDEN_LEGACY_COMPONENTS.includes(route.component)) return false
    if (type && route.children) {
      route.children = filterChildren(route.children)
    }
    if (route.component) {
      // Layout ParentView 组件特殊处理
      if (route.component === 'Layout') {
        route.component = Layout
      } else if (route.component === 'ParentView') {
        route.component = ParentView
      } else if (route.component === 'InnerLink') {
        route.component = InnerLink
      } else {
        route.component = loadView(route.component)
      }
    }
    if (route.children != null && route.children && route.children.length) {
      route.children = filterAsyncRouter(route.children, route, type)
    } else {
      delete route['children']
      delete route['redirect']
    }
    return true
  })
}

function filterChildren(childrenMap, lastRouter = false) {
  var children = []
  childrenMap.forEach(el => {
    el.path = lastRouter ? lastRouter.path + '/' + el.path : el.path
    if (el.children && el.children.length && el.component === 'ParentView') {
      children = children.concat(filterChildren(el.children, el))
    } else {
      children.push(el)
    }
  })
  return children
}

// 动态路由遍历，验证是否具备权限
export function filterDynamicRoutes(routes) {
  const res = []
  routes.forEach(route => {
    if (route.permissions) {
      if (auth.hasPermiOr(route.permissions)) {
        res.push(route)
      }
    } else if (route.roles) {
      if (auth.hasRoleOr(route.roles)) {
        res.push(route)
      }
    }
  })
  return res
}

/**
 * ★ 2026-10-07：**component 别名表** —— 后端 `sys_menu.component` 与实际前端文件不同名时的映射。
 *
 * 【为什么需要】
 *   后端菜单表里登记的组件路径，是**后端同事按业务划分**写的；前端因为历史原因（v2 MVP 时期
 *   的页面命名）把同一批页面放到了别的目录/别的文件名下。两边都对，但对不上：
 *   后端下发 `org/chainLink/index`，前端只有 `industry/index.vue`。
 *   此前这种情况会**静默落进「建设中」占位页**（见下方兜底），用户看到的是空白板 +
 *   「该模块建设中」，进而误判成「这个功能没开发」—— 实际上页面早就做好了。
 *
 * 【为什么在前端做映射，而不是改后端】
 *   ⛔ 本项目铁律：**后端仓库一行都不动**（后端同事负责）。而且这些 component 值已被
 *   生产库引用，改库要动 sys_menu、影响面比前端映射大得多。别名表是纯前端、零副作用的解法。
 *
 * 【映射口径：一个前端文件可以服务多个后端菜单】
 *   `industry/index.vue` 自身就同时调 `/sztb/org/chain`（产业链库）与 `/sztb/org/chainLink`
 *   （产业链环节），所以后端那两条菜单都指向它；`samples/index.vue` 同理
 *   （`/sztb/org/enterprise` + `/sztb/org/entChain`）。
 *
 * 【新增条目的判据】
 *   仅当「后端 component 有值，但 `src/views/<component>.vue` 不存在」且
 *   「存在一个**职责等价**的前端文件」时才加。纯缺页（如耗时报告 `fill/timeCost`，
 *   仓库里既没页面也没 api）**不要**往这里塞 —— 那种就该显示「建设中」。
 */
const COMPONENT_ALIAS = {
  // —— 产业链：后端按「库 / 环节」拆两条菜单，前端是一个页（页内两个 tab/区域）——
  'org/chain/index': 'industry/index',
  'org/chainLink/index': 'industry/index',
  // —— 样本企业：后端按「企业 / 挂链」拆两条菜单，前端是一个页 ——
  'org/enterprise/index': 'samples/index',
  'org/entChain/index': 'samples/index',
  // —— 评审进度：后端在 sztb 目录下，前端放在 batch 下 ——
  'sztb/batch/progress': 'batch/reviewProgress',
  // —— 评审批次：后端 batch/batch/index，前端是 batch/index（同名但少一层）——
  'batch/batch/index': 'batch/index',
  // —— 填报（四图一表）：后端把「工作台 / 册子台账」拆两条，前端合并为「专业填报」一页 ——
  'fill/workbench/index': 'prof/my-major',
  'fill/submission/index': 'prof/my-major',
  // —— 能力表子页：后端在 fill 下，前端在 major 下（画像的只读子页）——
  // 产业图/岗位图的旧菜单已在 HIDDEN_LEGACY_COMPONENTS 里摘掉，不再做别名映射。
  'fill/ability/index': 'major/capability',
  // ★ 2026-10-08 已移除：`'college/audit/inde': 'college/audit/index'`（脏数据兜底）。
  //   该兜底是为后端 component 少打一个 x（`college/audit/inde`）临时加的。
  //   后端已修正为 `college/audit/index`（menu_id=2342，本日已真机复核），
  //   且前端静态 `/college/audit` 块同步删除 —— 现在这条菜单由后端**独立驱动**，
  //   loadView 直接命中，兜底不再被需要。
  //   ⚠ 若日后再见「建设中」占位页，优先查 sys_menu.component 拼写，别急着加别名。
}

export const loadView = (view) => {
  const target = COMPONENT_ALIAS[view] || view
  let res
  for (const path in modules) {
    const dir = path.split('views/')[1].split('.vue')[0]
    if (dir === target) {
      res = () => modules[path]()
    }
  }
  // ★ 2026-10-05 兜底：找不到对应文件时不再返回 undefined（那样菜单虽注册成功，
  //   但组件为空 → 整页静默白屏，控制台只有一条不显眼的缺组件告警）。
  //   改为落到「建设中」占位页，白屏变成可见、可解释的提示。
  //   起因：sys_menu 里存在多条 component 指向仓库中不存在的页面（菜单/组件漂移），
  //   用户点进去只看到空白板，无从判断是「没权限」还是「没做」。
  //   ⚠ 兜底只影响「文件确实缺失」的情形，正常页面命中时行为完全不变。
  //   ⚠ 占位页是仓库里既有的死代码（此前无人引用），此处正式启用。
  if (!res && target !== view) {
    // 别名表指错了（映射到的文件不存在）—— 这种是**别名表自身的错**，要吵出来，
    // 否则会以「建设中」的面目再次被误判成「没开发」。
    console.error(`[loadView] 别名表把 "${view}" 指向 "${target}"，但该文件不存在，请修正 COMPONENT_ALIAS`)
  }
  return res || (() => import('@/views/placeholder/index.vue'))
}

export default usePermissionStore
