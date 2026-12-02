import { createWebHashHistory, createRouter } from 'vue-router'
/* Layout */
import Layout from '@/layout'

/**
 * Note: 路由配置项
 *
 * hidden: true                     // 当设置 true 的时候该路由不会再侧边栏出现 如401，login等页面，或者如一些编辑页面/edit/1
 * alwaysShow: true                 // 当你一个路由下面的 children 声明的路由大于1个时，自动会变成嵌套的模式--如组件页面
 *                                  // 只有一个时，会将那个子路由当做根路由显示在侧边栏--如引导页面
 *                                  // 若你想不管路由下面的 children 声明的个数都显示你的根路由
 *                                  // 你可以设置 alwaysShow: true，这样它就会忽略之前定义的规则，一直显示根路由
 * redirect: noRedirect             // 当设置 noRedirect 的时候该路由在面包屑导航中不可被点击
 * name:'router-name'               // 设定路由的名字，一定要填写不然使用<keep-alive>时会出现各种问题
 * query: '{"id": 1, "name": "ry"}' // 访问路由的默认传递参数
 * roles: ['admin', 'common']       // 访问路由的角色权限
 * permissions: ['a:a:a', 'b:b:b']  // 访问路由的菜单权限
 * meta : {
    noCache: true                   // 如果设置为true，则不会被 <keep-alive> 缓存(默认 false)
    title: 'title'                  // 设置该路由在侧边栏和面包屑中展示的名字
    icon: 'svg-name'                // 设置该路由的图标，对应路径src/assets/icons/svg
    breadcrumb: false               // 如果设置为false，则不会在breadcrumb面包屑中显示
    activeMenu: '/system/user'      // 当路由设置了该属性，则会高亮相对应的侧边栏。
  }
 */

// 公共路由
export const constantRoutes = [
  {
    path: '/redirect',
    component: Layout,
    hidden: true,
    children: [
      {
        path: '/redirect/:path(.*)',
        component: () => import('@/views/redirect/index.vue')
      }
    ]
  },
  {
    path: '/login',
    component: () => import('@/views/login'),
    hidden: true
  },
  {
    path: '/register',
    component: () => import('@/views/register'),
    hidden: true
  },
  {
    path: "/:pathMatch(.*)*",
    component: () => import('@/views/error/404'),
    hidden: true
  },
  {
    path: '/401',
    component: () => import('@/views/error/401'),
    hidden: true
  },
  {
    path: '',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: '/dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        name: 'Dashboard',
        meta: { title: '决策驾驶舱', icon: 'dashboard', affix: true }
      }
    ]
  },
  {
    path: '/division',
    component: Layout,
    redirect: '/division/index',
    children: [
      {
        path: 'index',
        component: () => import('@/views/division/index.vue'),
        name: 'DivisionReview',
        meta: { title: '划分结果审定', permissions: ['sztb:verdict:list'] }
      }
    ]
  },
  // 图谱填报：产业图 / 岗位图是**两个独立页面**（2026-11-01 甲方确认，各自录入、各自保存）。
  // ★ 暂用**静态路由**，因为后端保存接口还没出、也还没在 sys_menu 里登记菜单。
  //   等后端接口 + 菜单到位后，这两条可以删掉，改由后端 sys_menu 的 component 驱动
  //   （页面文件本身不用动，加一条 COMPONENT_ALIAS 即可）。
  {
    path: '/atlas',
    component: Layout,
    redirect: '/atlas/industry',
    meta: { title: '图谱填报', icon: 'chart' },
    children: [
      {
        path: 'industry',
        component: () => import('@/views/major/atlasIndustry.vue'),
        name: 'MajorAtlasIndustry',
        meta: { title: '产业图谱填报', icon: 'chart' }
      },
      {
        path: 'post',
        component: () => import('@/views/major/atlasPost.vue'),
        name: 'MajorAtlasPost',
        meta: { title: '岗位图谱填报', icon: 'tree' }
      }
    ]
  },
  { path: '/lists/:pathMatch(.*)*', redirect: '/output/lists', hidden: true, meta: { title: '' } },
  {
    path: '/lock',
    component: () => import('@/views/lock'),
    hidden: true,
    meta: { title: '锁定屏幕' }
  },
  {
    path: '/user',
    component: Layout,
    hidden: true,
    redirect: 'noredirect',
    children: [
      {
        path: 'profile/:activeTab?',
        component: () => import('@/views/system/user/profile/index'),
        // ★ 2026-10-10：name 从 'Profile' 改为 'UserProfile'。
        //   后端 sys_menu 按 capitalize(menu.path) 派生路由 name，专业画像（path=profile）
        //   派生的也叫 'Profile' —— generateRoutes 把后端路由 addRoute 时会**按名静默移除**
        //   本条个人中心路由（每次登录控制台都有一条 [路由重名] 告警），后果有两个：
        //   ① 个人中心手敲/跳转落 404；② user.js 里「初始/过期密码 → 去改密」的
        //      push({ name:'Profile' }) 会**解析到后端那条**，把人带到专业画像页而不是改密页。
        //   改名后互不冲突；user.js 的两处跳转已同步改为 'UserProfile'。
        name: 'UserProfile',
        meta: { title: '个人中心', icon: 'user' }
      }
    ]
  }
]

// 动态路由，基于用户权限动态去加载
export const dynamicRoutes = [

  {
    path: '/system',
    component: Layout,
    roles: ['admin'],
    // ★ 2026-11-18：父级必须带 name —— 重新登录会再次 addRoute 这些动态路由，
    //   无名父级不会被按名替换，会留下一条「只有 Layout、没有子页面」的旧记录；
    //   命中它时 <router-view> 无组件可用 → 整页空白（专业画像 /profile/:id 即此坑）。
    name: 'RootSystem',
    children: [
      {
        path: 'user',
        component: () => import('@/views/system/user/index.vue'),
        name: 'SystemUser',
        meta: { title: '用户管理', icon: 'user' }
      },
      {
        path: 'role',
        component: () => import('@/views/system/role/index.vue'),
        name: 'SystemRole',
        meta: { title: '角色管理', icon: 'peoples' }
      }
    ]
  },
  {
    path: '/system/user-auth',
    component: Layout,
    hidden: true,
    name: 'RootSystemUserAuth',
    permissions: ['system:user:edit'],
    children: [
      {
        path: 'role/:userId(\\d+)',
        component: () => import('@/views/system/user/authRole'),
        name: 'AuthRole',
        meta: { title: '分配角色', activeMenu: '/system/user' }
      }
    ]
  },
  {
    path: '/system/role-auth',
    component: Layout,
    hidden: true,
    name: 'RootSystemRoleAuth',
    permissions: ['system:role:edit'],
    children: [
      {
        path: 'user/:roleId(\\d+)',
        component: () => import('@/views/system/role/authUser'),
        name: 'AuthUser',
        meta: { title: '分配用户', activeMenu: '/system/role' }
      }
    ]
  },
  {
    path: '/system/dict-data',
    component: Layout,
    hidden: true,
    name: 'RootSystemDictData',
    permissions: ['system:dict:list'],
    children: [
      {
        path: 'index/:dictId(\\d+)',
        component: () => import('@/views/system/dict/data'),
        name: 'Data',
        meta: { title: '字典数据', activeMenu: '/system/dict' }
      }
    ]
  },
  {
    path: '/monitor/job-log',
    component: Layout,
    hidden: true,
    name: 'RootMonitorJobLog',
    permissions: ['monitor:job:list'],
    children: [
      {
        path: 'index/:jobId(\\d+)',
        component: () => import('@/views/monitor/job/log'),
        name: 'JobLog',
        meta: { title: '调度日志', activeMenu: '/monitor/job' }
      }
    ]
  },
  {
    path: '/tool/gen-edit',
    component: Layout,
    hidden: true,
    name: 'RootToolGenEdit',
    permissions: ['tool:gen:edit'],
    children: [
      {
        path: 'index/:tableId(\\d+)',
        component: () => import('@/views/tool/gen/editTable'),
        name: 'GenEdit',
        meta: { title: '修改生成配置', activeMenu: '/tool/gen' }
      }
    ]
  },

  {
    // 带参分支（专业ID）：`/profile/1`、`/profile/1/industry` …
    path: '/profile/:majorId(\\d+)',
    component: Layout,
    name: 'RootProfileById',
    permissions: ['sztb:major:list'],
    children: [
      {
        path: '',
        component: () => import('@/views/major/portrait.vue'),
        name: 'MajorPortraitById',
        meta: { title: '专业画像', activeMenu: '/profile' }
      },
      {
        path: 'enrollment',
        component: () => import('@/views/major/enrollment.vue'),
        name: 'MajorEnrollment',
        meta: { title: '招生图', activeMenu: '/profile' }
      },
      {
        path: 'employment',
        component: () => import('@/views/major/employment.vue'),
        name: 'MajorEmployment',
        meta: { title: '就业图', activeMenu: '/profile' }
      },
      {
        path: 'capability',
        component: () => import('@/views/major/capability.vue'),
        name: 'MajorCapability',
        meta: { title: '能力表', activeMenu: '/profile' }
      },
      // 填报流程第 4 步（服务端 SubmissionProgressVo.steps 的 `review` 键指向这里）
      {
        path: 'review',
        component: () => import('@/views/major/review.vue'),
        name: 'MajorFillReview',
        meta: { title: '提交预检', activeMenu: '/profile' }
      },
      // 四图一表（填报完成后的只读映射图版式，GET /sztb/fill/submission/chart/{id}）
      {
        path: 'charts',
        component: () => import('@/views/major/charts.vue'),
        name: 'MajorCharts',
        meta: { title: '四图一表', activeMenu: '/profile' }
      }
    ]
  },
  // 无参兜底分支（Legacy）：未绑定专业的角色由 portrait.vue 回落至此，避免报 404
  {
    path: '/profile/enrollment',
    component: Layout,
    name: 'RootProfileEnrollment',
    permissions: ['sztb:major:list'],
    children: [
      {
        path: '',
        component: () => import('@/views/major/enrollment.vue'),
        name: 'MajorEnrollmentLegacy',
        meta: { title: '招生图', activeMenu: '/profile' }
      }
    ]
  },
  {
    path: '/profile/employment',
    component: Layout,
    name: 'RootProfileEmployment',
    permissions: ['sztb:major:list'],
    children: [
      {
        path: '',
        component: () => import('@/views/major/employment.vue'),
        name: 'MajorEmploymentLegacy',
        meta: { title: '就业图', activeMenu: '/profile' }
      }
    ]
  },
  {
    path: '/profile/capability',
    component: Layout,
    name: 'RootProfileCapability',
    permissions: ['sztb:major:list'],
    children: [
      {
        path: '',
        component: () => import('@/views/major/capability.vue'),
        name: 'MajorCapabilityLegacy',
        meta: { title: '能力表', activeMenu: '/profile' }
      }
    ]
  },
  {
    path: '/profile/charts',
    component: Layout,
    name: 'RootProfileCharts',
    permissions: ['sztb:major:list'],
    children: [
      {
        path: '',
        component: () => import('@/views/major/charts.vue'),
        name: 'MajorChartsLegacy',
        meta: { title: '四图一表', activeMenu: '/profile' }
      }
    ]
  },
  {
    path: '/profile/review',
    component: Layout,
    name: 'RootProfileReview',
    permissions: ['sztb:major:list'],
    children: [
      {
        path: '',
        component: () => import('@/views/major/review.vue'),
        name: 'MajorFillReviewLegacy',
        meta: { title: '提交预检', activeMenu: '/profile' }
      }
    ]
  },

  {
    path: '/batch',
    component: Layout,
    hidden: true,
    name: 'RootBatch',
    permissions: ['sztb:review:progress', 'sztb:batch:list'],
    children: [
      {
        path: 'review-progress/:id',
        component: () => import('@/views/batch/reviewProgress.vue'),
        name: 'BatchReviewProgress',
        meta: { title: '批次评审进度', activeMenu: '/batchMain/batch' }
      }
    ]
  },
  {
    path: '/review',
    component: Layout,
    hidden: true,
    name: 'RootReview',
    permissions: ['sztb:assign:list'],
    children: [
      {
        path: 'tasks/:assignId/coi',
        component: () => import('@/views/review/coi.vue'),
        name: 'ReviewCoi',
        meta: { title: 'COI 自报', activeMenu: '/review/tasks' }
      },
      {
        // 批量申报：一次录多个专业的 COI，入口在「我的评审任务」页头
        path: 'coi/batch',
        component: () => import('@/views/review/coiBatch.vue'),
        name: 'ReviewCoiBatch',
        meta: { title: 'COI 批量申报', activeMenu: '/review/tasks' }
      },
      {
        path: 'tasks/:assignId/score',
        component: () => import('@/views/review/score.vue'),
        name: 'ReviewScore',
        meta: { title: '评分', activeMenu: '/review/tasks' }
      }
    ]
  }
]


const router = createRouter({
  history: createWebHashHistory('/'),
  routes: constantRoutes,
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    }
    return { top: 0 }
  },
})

/**
 * 自检：hash 模式最怕「base 与路由不匹配」导致的全站白页（打开任何地址都是 404 页、且看不出原因）。
 * 这里在路由就绪后做一次体检，命中就打印一条能直接定位的告警。纯诊断，不改变任何行为。
 *
 * ⚠ 判据用 path 而不是 name：兜底路由 `/:pathMatch(.*)*` 在 constantRoutes 里**没有设 name**
 *   （见文件开头），用 `name === 'NotFound'` 会永远为假、自检形同虚设。
 */
router.isReady().catch(() => {}).finally(() => {
  try {
    const cur = router.currentRoute.value
    const is404 = (cur.matched || []).some((m) => m.path === '/:pathMatch(.*)*')
    const hashEmpty = !location.hash || location.hash === '#' || location.hash === '#/'
    if (is404 && hashEmpty) {
      console.error(
        '[router] hash 路由自检：hash 为空却命中了 404 兜底路由，' +
          '大概率是 vite base 与 createWebHashHistory 的 base 不一致。' +
          ` 当前 BASE_URL=${import.meta.env.BASE_URL}，location=${location.href}`
      )
    }
  } catch (e) {
    /* 自检失败不影响业务 */
  }
})

function migrateLegacyPath() {
  const { pathname, hash, search } = window.location
  if (hash && hash !== '#' && hash !== '#/') return // 已是 hash 地址，无需迁移

  const base = import.meta.env.BASE_URL || '/' // 例如 '/mju-major-admin/'
  let rest = pathname
  if (base !== '/' && rest.startsWith(base)) {
    rest = rest.slice(base.length)
  } else if (base !== '/' && base.endsWith('/') && rest === base.slice(0, -1)) {
    rest = '' // 访问 '/mju-major-admin'（无尾斜杠）也归零
  }
  rest = rest.replace(/^\/+/, '').replace(/\/+$/, '')
  if (!rest) return // 正常入口：交给路由守卫按角色跳落地页
  if (rest.includes('.')) return // 像静态资源（x.js / x.png）—— 不碰，交服务器处理

  const target = `#/${rest}${search || ''}`
  console.info('[router] 检测到 history 形态的旧地址，已迁移到 hash：', pathname, '→', target)
  window.location.replace(`${base}#/${rest}${search || ''}`)
}

migrateLegacyPath()

export default router
