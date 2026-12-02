/**
 * 角色 → 顶部菜单矩阵
 *
 * 移植自 v2 MVP `web/src/utils/permissions.js` 的 `ROLE_MENU`，
 * 路径换成本项目的真实路由（见 `src/router/index.js` 的 constantRoutes）。
 *
 * 【为什么放在前端而不是全靠后端菜单】
 *   1. 顶部导航（settings.navType = 3）宽度有限，若依原生 TopNav 会把超出部分
 *      折叠成「更多菜单」下拉；本项目要的是**平铺 + 按角色裁剪**。
 *   2. 专业台账 / 专业画像 / 决策单 / 专业填报 / 我的评审任务 / 参数配置 / 审计日志
 *      这些页在 `sys_menu` 里没有对应行，只靠后端菜单它们不会出现。
 *
 * 【角色识别】
 *   若依登录接口返回的是 `roles: [roleKey, ...]`。后端种子角色 key 未知完全确定，
 *   故每个业务角色都给出多个候选别名，取第一个命中的。
 *
 * 【超管口径】
 *   若依内置 `admin` 默认按「系统管理员」口径只显示三项。若想让超管看到全部菜单，
 *   把下面的 `ADMIN_SEES_ALL` 改成 true 即可（不用动其它代码）。
 */

/** 超管（roles 含 'admin'）是否显示全部菜单。false = 与「系统管理员」同口径，只显示三项 */
export const ADMIN_SEES_ALL = false

export const ROLE_LABELS = {
  leader: '校领导',
  academic: '教务处',
  college: '学院管理员',
  major: '专业负责人',
  expert: '评审专家',
  sysadmin: '系统管理员'
}

export const ROLE_DESCRIPTIONS = {
  leader: '查看决策驾驶舱与三张清单',
  academic: '批次管理、评审、审定、清单锁定',
  college: '本院专业台账与初审',
  major: '查看本专业画像与决策单',
  expert: '评审任务、COI 申报、评分',
  sysadmin: '用户、角色、参数、审计'
}

/**
 * 角色 → 菜单项
 *
 * 两种形态：
 *   · **叶子项** `{ path, label, icon? }` —— `path` 是**真实路由**，点一下就跳转；
 *   · **分组项** `{ path, label, icon?, children: [...] }` —— 渲染成二级菜单（`el-sub-menu`），
 *     `path` 只作 `el-sub-menu` 的 index 与去重键，**不是可跳转路由**（点标题只展开下拉），
 *     真实路由全在 `children` 里。
 *
 * ★ 分组只用来省顶部菜单宽度（navType = 3 为**平铺 + 横向滚动**，项数多了会把
 *   靠右的入口挤出可视区），语义上同属一条链路的页面才归一组，别拿它当层级导航。
 * ★ 消费方（`TopBar` / `TopNav` / `admin/users` 角色卡）都按这两种形态处理：
 *   取激活态、取 chips 时都要下钻 `children`，别只读顶层 `path` / `label`。
 * @typedef {{ path: string, label: string, icon?: string, roles?: string[], children?: RoleMenuItem[] }} RoleMenuItem
 */
export const ROLE_MENU = {
  leader: [
    { path: '/dashboard', label: '决策驾驶舱', icon: 'dashboard' },
    { path: '/output/lists', label: '三张清单', icon: 'list' }
  ],
  academic: [
    { path: '/dashboard', label: '决策驾驶舱', icon: 'dashboard' },
    {
      path: '/batchMain',
      label: '学年与批次',
      icon: 'date',
      children: [
        { path: '/batchMain/batch', label: '批次管理', icon: 'date' },
        { path: '/batchMain/schoolYear', label: '学年管理', icon: 'calendar' }
      ]
    },
    {
      path: '/snapshotList',
      label: '快照与审定',
      icon: 'camera',
      children: [
        { path: '/snapshotList/snapshot', label: '快照管理', icon: 'camera' },
        { path: '/snapshotList/verdict', label: '规则分与判定', icon: 'chart' }
      ]
    },
    { path: '/division/index', label: '划分结果审定', icon: 'tree' },
    {
      path: '/output',
      label: '清单管理',
      icon: 'list',
      children: [
        { path: '/output/lists/manage', label: '清单输出', icon: 'tickets' }
      ]
    },
    { path: '/expertList/expert', label: '专家库', icon: 'user' },
    { path: '/chain/chainLink', label: '产业链库', icon: 'tree-table' },
    { path: '/enterprise/sample', label: '样本企业库', icon: 'build' },
    {
      path: '/org',
      label: '组织与主数据',
      icon: 'tree',
      children: [
        { path: '/org/college', label: '学院管理', icon: 'tree' },
        { path: '/org/major', label: '专业档案', icon: 'form' },
        { path: '/chain/apply', label: '产业链新增申请', icon: 'tree-table' },
        { path: '/org/gbIndustry', label: '国标行业分类', icon: 'grid' },
        { path: '/org/course', label: '课程主数据', icon: 'reading' },
        { path: '/org/capPoint', label: '能力点主数据', icon: 'aim' },
        { path: '/org/indicator', label: '指标字典', icon: 'data-analysis' },
        { path: '/org/anchorScale', label: '锚点评级量表', icon: 'trend-charts' }
      ]
    },
    {
      path: '/production/imp',
      label: '数据导入与质量',
      icon: 'upload',
      children: [
        { path: '/production/imp/import', label: '数据导入', icon: 'upload' },
        { path: '/production/imp/ticket', label: '脏数据工单', icon: 'warning' },
        { path: '/production/imp/objection', label: '口径异议', icon: 'chat-dot-square' }
      ]
    }
  ],
  college: [
    { path: '/ledger', label: '专业台账', icon: 'form' },
    { path: '/approve/college/audit', label: '册子初审', icon: 'checkbox' },
    { path: '/division/index', label: '划分结果审定', icon: 'tree' },
    { path: '/chain/apply', label: '产业链新增申请', icon: 'tree-table' },
    { path: '/chain/chainLink', label: '产业链库', icon: 'tree-table' },
    { path: '/enterprise/sample', label: '样本企业库', icon: 'build' }
  ],
  major: [
    { path: '/chain/apply', label: '产业链申请', icon: 'tree-table' },
    { path: '/order', label: '决策单', icon: 'documentation' },
    { path: '/enterprise/sample', label: '样本企业库', icon: 'build' }
  ],
  expert: [
    { path: '/review/tasks', label: '我的评审任务', icon: 'checkbox' }
  ],
  sysadmin: [
    { path: '/system/users', label: '用户与角色', icon: 'people' },
    { path: '/system/user', label: '用户管理', icon: 'user' },
    { path: '/system/role', label: '角色管理', icon: 'peoples' },
    { path: '/support/param', label: '参数配置', icon: 'edit' },
    { path: '/support/audit', label: '审计日志', icon: 'monitor' }
  ]
}

const ROLE_ALIASES = {
  leader: ['school_leader', 'sztb_leader', 'leader', 'schoolleader', 'leader01'],
  academic: ['academic_office', 'academic', 'sztb_office', 'office', 'jwc', 'office01', 'jiaowu'],
  college: ['college_admin', 'dean', 'sztb_dean', 'college', 'dean_cs', 'collegeadmin', 'college01'],
  major: ['major_leader', 'sztb_prof', 'major', 'prof', 'major01'],
  expert: ['review_expert', 'sztb_expert', 'expert', 'reviewer', 'expert01'],
  sysadmin: ['eval_admin', 'sysadmin', 'system_admin', 'systemadmin', 'admin']
}

/** 把若依的 roles 数组解析成业务角色 id；识别不了返回 '' */
export function resolveMenuRole(roles) {
  const list = Array.isArray(roles) ? roles.filter(Boolean).map((r) => String(r).toLowerCase()) : []
  if (!list.length) return ''
  for (const [roleId, aliases] of Object.entries(ROLE_ALIASES)) {
    if (aliases.some((a) => list.includes(a))) return roleId
  }
  return ''
}

/**
 * 取该角色应显示的菜单
 * @param {string[]|string} roles 若依 roles（数组，或单个 roleKey）
 * @returns {RoleMenuItem[]}
 */
export function menuForRole(roles) {
  const list = Array.isArray(roles) ? roles : [roles]
  const roleId = resolveMenuRole(list)
  if (!roleId) return []
  if (roleId === 'sysadmin' && ADMIN_SEES_ALL && list.some((r) => String(r).toLowerCase() === 'admin')) {
    return allMenus()
  }
  return ROLE_MENU[roleId] || []
}

/**
 * ★★ 2026-10-07 新增：把**后端菜单**（`/getRouters` 下发）转成统一的菜单项形态
 *
 * 【为什么需要】
 *   本工程此前的菜单来源是 `ROLE_MENU` 硬编码矩阵 —— 增删菜单必须改前端代码 + 重新构建部署。
 *   本次改造方向是「**项目走动态路由，不要写死**」：菜单以**后端 `sys_menu` 为准**，
 *   改菜单 = 改库 + 授权角色，前端零改动。
 *
 * 【优先级（重要）】
 *   `resolveTopMenus()` 里：**后端菜单优先**，`ROLE_MENU` 仅在后端菜单缺项时兜底。
 *
 * 【为什么要拼路径】
 *   后端下发的一级菜单 path 是绝对的（如 `/production`），子菜单 path 是相对的（如 `org`），
 *   必须逐级拼成 `/production/org/chainApply` 才能跳转 —— 与 `SidebarItem` 的 resolvePath 同口径。
 *
 * 【★★★ 关键：必须压平成「两层」（2026-10-07 真机验收踩出来的坑）】
 *   后端菜单天然是**多层嵌套**的，实测校领导的 getRouters 结构是三层：
 *     `/production`(Layout) → `org`(ParentView) → `college`(叶子)
 *   而顶部菜单组件（TopBar / TopNav）的模板**只展开一层 `children`**
 *   （`el-sub-menu` → `el-menu-item`，没有第三层）。
 *   ⇒ 若直接把嵌套原样返回，会出现「**分组标题渲染出来了、点开却是空的**」——
 *     顶层 `数据生产` 分组在，但它的 children 是 `org`/`batch`/`imp`/`fill`（又是分组），
 *     这些中间层没有可渲染的叶子 → **菜单看起来全空、点不动**。
 *   ⇒ 所以：**按顶层 Layout 分组，把中间级（ParentView 等）递归压平，让每个分组下
 *     直接就是真实可跳转的叶子**。这正是改造前 `ROLE_MENU` 手工维护的形态。
 *
 * 【条目数上限】
 *   单个分组内叶子过多时**折叠成「更多」分组**（见 `MAX_GROUP_ITEMS`），
 *   否则下拉会超出视口、靠后的入口点不到。
 *
 * @param {Array} routes 后端菜单树（`permissionStore.topbarRouters`）
 * @param {string} [parentPath=''] 父级路径（递归用）
 * @returns {RoleMenuItem[]}
 */
export function fromBackendMenus(routes, parentPath = '') {
  const out = []
  ;(routes || []).forEach((route) => {
    if (!route || route.hidden === true) return
    const rawPath = route.path || ''

    // http(s):// 外链直接透传
    if (isHttpPath(rawPath)) {
      out.push({ path: rawPath, label: route.meta?.title || rawPath })
      return
    }

    const fullPath = joinPath(parentPath, rawPath)
    const kids = (route.children || []).filter((c) => c && c.hidden !== true)
    const label = route.meta?.title || route.name || rawPath

    // ★ 先把子树**压平到叶子**（递归穿透所有中间层）
    const leaves = flattenLeaves(kids, fullPath)

    if (!leaves.length) {
      // 自身就是叶子
      out.push({ path: fullPath, label })
    } else if (leaves.length === 1) {
      // 只有一个叶子 → 直接拍平，不再造一层下拉（顶部菜单要的是平铺入口）
      out.push(leaves[0])
    } else if (leaves.length <= MAX_GROUP_ITEMS) {
      // 多个叶子 → 保留为分组（下拉），孩子**已是叶子**
      out.push({ path: fullPath, label, children: leaves })
    } else {
      // ★ 叶子过多：按 MAX_GROUP_ITEMS 切片，**溢出部分折成「更多」子分组**
      //   （不能直接 slice 丢弃 —— 那会让靠后的页面在界面上凭空消失）
      const head = leaves.slice(0, MAX_GROUP_ITEMS - 1)
      const tail = leaves.slice(MAX_GROUP_ITEMS - 1)
      out.push({
        path: fullPath,
        label,
        children: [...head, { path: `${fullPath}__more`, label: '更多…', children: tail }]
      })
    }
  })
  return out
}

/** 单个分组下的软上限：超出部分折进「更多…」子分组（下拉太长会溢出视口） */
const MAX_GROUP_ITEMS = 20

/**
 * 递归压平：穿透所有中间层，只返回**可达的真实叶子**（带完整路径与标题）。
 * 中间层的 title 作为叶子的补充说明（title 为空时用），避免「组织与主数据 › 学院管理」这种
 * 层级信息丢失 —— 但**不**为中间层生成可跳转项（它没有对应页面）。
 */
function flattenLeaves(routes, parentPath) {
  const out = []
  ;(routes || []).forEach((route) => {
    if (!route || route.hidden === true) return
    const rawPath = route.path || ''
    if (isHttpPath(rawPath)) {
      out.push({ path: rawPath, label: route.meta?.title || rawPath })
      return
    }
    const fullPath = joinPath(parentPath, rawPath)
    const kids = (route.children || []).filter((c) => c && c.hidden !== true)
    if (kids.length) {
      out.push(...flattenLeaves(kids, fullPath))
    } else {
      out.push({ path: fullPath, label: route.meta?.title || route.name || rawPath })
    }
  })
  return out
}

/** http(s):// 外链判定（不引入 utils/validate，避免循环依赖） */
function isHttpPath(path) {
  return typeof path === 'string' && /^https?:\/\//.test(path)
}

/** 拼接父子路径：父 '/review' + 子 'output' + 孙 'lists' ⇒ '/review/output/lists' */
function joinPath(parent, child) {
  if (!child) return parent || ''
  if (child.startsWith('/')) return child
  const base = (parent || '').replace(/\/+$/, '')
  return `${base}/${child}`
}

/**
 * ★★ 2026-10-07 新增：**顶层菜单的统一解析入口（后端优先、矩阵兜底）**
 *
 * 所有渲染顶部菜单的组件都应走这里，不要再各自 `menuForRole()` ——
 * 否则「后端优先」的口径会在多处失配（TopBar / TopNav 两边不一致）。
 *
 * 解析顺序：
 *   1. 后端菜单（`backendMenus`，即 `permissionStore.topbarRouters`）**能解析出项就用它**；
 *   2. 解析不出（后端未配菜单 / 该角色名下无菜单）→ 回落 `ROLE_MENU` 硬编码矩阵；
 *   3. 矩阵也识别不出角色 → 返回 `[]`（调用方自行处理空态）。
 *
 * ★ 「后端菜单是否可用」的判据是**非空**，而不是「数组存在」：`/getRouters` 对没有
 *   菜单授权的角色会返回 `[]`（或只有 Layout 空壳）—— 那种情况下必须回落到矩阵，
 *   否则该角色会看到**空菜单**（改造前不会，因为矩阵优先）。这是本次改造最大的回归风险点。
 *
 * ⚠⚠ 调用方须自行区分「后端菜单**还没加载**」与「后端**确实没配**菜单」：
 *   前者应**保持空**（等 getRouters 回来再渲染），不能回落矩阵 ——
 *   否则会出现「先渲染矩阵菜单、数据到达后整体换一批」的闪烁。
 *   判据：`userStore.roles.length === 0` ⇒ 未登录/未就绪；`> 0` ⇒ 已就绪。
 *
 * @param {Array} backendMenus 后端菜单树
 * @param {string[]|string} roles 若依 roles
 * @returns {{ items: RoleMenuItem[], source: 'backend'|'roleMenu'|'none' }}
 */
export function resolveTopMenus(backendMenus, roles) {
  const fromBackend = fromBackendMenus(backendMenus || [])
  if (fromBackend.length) {
    return { items: fromBackend, source: 'backend' }
  }
  const byRole = menuForRole(roles)
  if (byRole.length) {
    return { items: byRole, source: 'roleMenu' }
  }
  return { items: [], source: 'none' }
}

/**
 * 角色 → **落地页**（登录后 / 回首页时的默认落点）
 *
 * 口径来自「角色 → 落地页」设计表（2026-09-27，五个演示账号一一对应）。
 * ⚠ 2026-10-05 订正：教务处的 roleKey 列原写作 `academic_office`（101），该角色已物理删除，
 *   现库真实 key 是 `academic`（107）。本表的**行键是业务角色 id**（`academic`），
 *   所以这次订正只动注释、不动 `ROLE_LANDING`：落地页映射本身与 roleKey 无关。
 *
 * | 角色       | roleKey（现库）    | 演示账号  | 落地页          |
 * |-----------|------------------|----------|----------------|
 * | 校领导     | school_leader    | leader01 | /dashboard     |
 * | 教务处     | academic         | office01 | /batchMain/batch |
 * | 学院管理员 | college_admin    | college01| /ledger        |
 * | 专业负责人 | major_leader     | major01  | /prof/my-major |
 * | 评审专家   | review_expert    | expert01 | /review/tasks  |
 * | 系统管理员 | eval_admin       | admin(超管兼) | /system/users |
 *
 * ★ 2026-10-08 订正：系统管理员落地页 `/admin/users` → **`/system/users`**。
 *   原 `/admin/users` 是**前端自造**的路径（后端 sys_menu 里没有），只在
 *   `router/index.js` 的 dynamicRoutes 里手登记、且门禁是 `roles:['admin']`
 *   —— 而 105 系统管理员的 roleKey 是 `eval_admin`（不是 `admin`）⇒ **自己被挡在门外**，
 *   只有超管能进。这与「落地页给系统管理员用」的初衷相悖。
 *   现改走**后端菜单驱动**：`/system/users` 由 `/getRouters` 下发（依赖后端在
 *   sys_menu 的「系统管理」(menu_id=1) 下补一行 path='users'、component='admin/users/index'
 *   并授权给 105），本表只登记路径。
 *   ⚠ 若后端那行尚未补，本路径不会被下发 ⇒ 系统管理员登录仍会落 404。两者必须成对。
 * ★ 2026-09-28 补登记 `sysadmin`：此前漏登记导致 ①总览页系统管理员卡片
 *   「默认入口」回落显示 /dashboard（该角色菜单里根本没有驾驶舱，前端同事实测指出）；
 *   ②eval_admin / 超管登录后也会落进菜单里不存在的 /dashboard。
 *   设计表口径：系统管理员默认入口 = 用户与角色总览页。
 * ★ 未登记的角色落工程默认首页 `/dashboard`（决策驾驶舱）。
 * ★ 登记在此的路径应当是该角色 `ROLE_MENU` 里的**第一项** —— 落地页必须是
 *   他自己的功能入口，否则会出现「登录后进到一个菜单里找不到的页面」。
 * ★ 增删角色只改这张表，`permission.js` 的守卫逻辑不用动。
 * ★ `leader` 显式登记为 `/dashboard`（等于默认值）是**故意的**：让这张表与设计表逐行对齐，
 *   便于核对。守卫里有 `landing !== to.path` 判断，不会因此产生自跳转死循环。
 */
export const ROLE_LANDING = {
  leader: '/dashboard',
  // ★ 2026-10-08：`/batch/index` → **`/batchMain/batch`**。
  //   批次管理已转后端动态路由，实测路径的父级是「学年与批次」`batchMain`；
  //   原静态 /batch/index 已删除，写旧值会让教务处登录后直接落 404。
  academic: '/batchMain/batch',
  college: '/ledger',
  major: '/prof/my-major',
  expert: '/review/tasks',
  // ★ 2026-10-08：`/admin/users` → **`/system/users`**（改由后端菜单下发，见上方注释）。
  sysadmin: '/system/users'
}

/**
 * 取该角色的落地页；未登记（或角色识别不出）返回 `''`，调用方回落到默认首页
 * @param {string[]|string} roles 若依 roles（数组，或单个 roleKey）
 * @returns {string} 路由路径；`''` 表示用默认首页
 */
export function landingPathForRole(roles) {
  const roleId = resolveMenuRole(Array.isArray(roles) ? roles : [roles])
  return (roleId && ROLE_LANDING[roleId]) || ''
}

/** 工程默认首页（识别不出角色时的落点） */
export const DEFAULT_LANDING_PATH = '/dashboard'

/**
 * 落地页路径 → 页面名（兜底页「返回 XXX」按钮的文案来源）。
 * ⚠ 与 `ROLE_LANDING` 的取值**一一对应**，增删落地页时两张表一起改；
 *   漏登记不会报错，只会在按钮上回落成「首页」。
 */
const LANDING_LABELS = {
  '/dashboard': '决策驾驶舱',
  '/batchMain/batch': '批次管理',
  '/ledger': '专业台账',
  '/prof/my-major': '专业填报',
  '/review/tasks': '我的评审任务',
  '/system/users': '用户与角色'
}

/**
 * ★ 2026-10-08 新增：**角色 → 兜底页该往哪儿退**（路径 + 页面名）。
 *
 * 【解决什么问题】
 *   404 页与「建设中」占位页原先把「返回」按钮**写死成 `/dashboard` + 『返回决策驾驶舱』**。
 *   但 `/dashboard` 在本工程是**校领导 / 教务处**的功能页 —— 专业负责人、学院管理员的
 *   顶栏菜单里**根本没有「决策驾驶舱」这一项**，也没有 `sztb:dashboard:query` 权限。
 *
 * 【口径】
 *   落点一律 = 该角色的**落地页**（`ROLE_LANDING`，与「登录后落哪」同一个数据源），
 *   文案跟着变成对应页面名 ⇒ 专业负责人退到「专业填报」、学院管理员退到「专业台账」、
 *   教务处退到「批次管理」、校领导才退到「决策驾驶舱」。
 *   ⚠ 只给**兜底页**用；正常业务跳转直接写目标路径，不要绕这里。
 *
 * @param {string[]|string} roles 若依 roles
 * @returns {{ path: string, label: string }}
 */
export function landingInfoForRole(roles) {
  const path = landingPathForRole(roles) || DEFAULT_LANDING_PATH
  return { path, label: LANDING_LABELS[path] || '首页' }
}

/**
 * ★ 2026-10-08 新增：**本角色在「双闸门」审定里负责哪一层**
 *
 *   · college_admin（学院管理员）→ `'college'` 学院初审（第一层）
 *   · academic     （教务处）    → `'office'`  教务处审定（第二层）
 *   · 其它（超管 / 系统管理员 / 未识别角色）→ `''` **不限制**（两级都可选，兜底口径）
 *
 * 【为什么必须收窄、且必须同源】
 *   后端 `submitGateAudit` **只校验闸门顺序、不校验「角色 ↔ 闸门」**：college 层要
 *   draft/college_audit 状态、office 层要 office_audit 状态。只要持有同一枚
 *   `sztb:verdict:gateAudit`，两个角色**都能把对方的层提交掉**（互相越权）。
 *   ⇒ 前端这套「角色 ↔ 闸门」约束是**唯一落点**，绝不能为了「顺手」放开。
 *
 * 【为什么要抽成公共函数】
 *   双闸门有**两个入口页**，都必须套用同一套收窄口径，否则会出现
 *   「A 页锁死了、B 页两级全开」的缺口（2026-10-08 实测 `/gate` 页正是如此：
 *   `gateOptions` 两级全开、`handleAudit` 还把默认闸门硬编码成 `'college'`
 *   —— 教务处处长进来默认落在「学院初审」，等于收窄失效）：
 *     · `views/division/index.vue`    —— 划分结果审定（静态路由 /division/index）
 *     · `views/snapshot/gate/index.vue` —— 双闸门审核（后端动态路由 /gate）
 *   ⚠ 两页都要 `gateLayerForRole(userStore.roles)`，别各自再写一份 if-else。
 *
 * @param {string[]|string} roles 若依 roles（roleKey 数组，或单个 key）
 * @returns {'college'|'office'|''} 唯一可提交的闸门；`''` = 不限制
 */
export function gateLayerForRole(roles) {
  const roleId = resolveMenuRole(Array.isArray(roles) ? roles : [roles])
  if (roleId === 'college') return 'college'
  if (roleId === 'academic') return 'office'
  return ''
}

/**
 * 只读（监督）角色名单 —— 增删角色只改这一行。
 * 判据是 `resolveMenuRole()` 解析出的**业务角色 id**（不是 roleKey），
 * 故别名表（`ROLE_ALIASES.leader`）里任何候选命中都算。
 */
export const READONLY_ROLES = ['leader']

/**
 * ★ 2026-10-08 新增：**只读（监督）角色** —— 目前只有校领导。
 *
 * 【角色定义】校领导只「查看决策驾驶舱 / 三张清单 / 审定结果、监督 SLA」，
 *   **不参与任何业务维护**：批次新增、批次修改、阶段迁移、主数据增删改一律不给。
 *
 * 【为什么前端必须兜这一道（实测根因）】
 *   1. 后端 `sys_role_menu` 给 100 校领导授权的**全是只读权限**（实测
 *      `output/perm-test/role-perms-live.txt`：只有 `sztb:batch:list/query`、
 *      `sztb:chain:list`、`sztb:enterprise:list` …，无任何 `add/edit/remove/stage`）
 *      —— 后端授权口径本身是对的。
 *   2. 但**前端早期页面漏挂了 `v-hasPermi`**（批次管理 / 产业链库 / 样本企业库三页），
 *      于是「有没有权限」在前端根本不参与渲染 ⇒ 校领导照样看到「+ 新建批次 / 修改 /
 *      推进阶段」等按钮，点下去还能提交成功（2026-10-08 报障截图里是 leader01 账号
 *      点「修改」后弹出「修改成功」）。
 *   3. 双保险：
 *      · 一保险 = 补 `v-hasPermi`（按权限串，正统做法，对管理角色零影响）；
 *      · 二保险 = 本函数（按角色，防「某天权限表被误改成给校领导授了写权限」）。
 *
 * ⚠ 这是 UI 层收口，**不是安全边界**。真正的兜底仍是后端 `@PreAuthorize`；
 *   若要彻底隔离，需按角色收紧 `sys_menu` 授权与接口鉴权（后端侧事项，本仓不改）。
 *
 * @param {string[]|string} roles 若依 roles（roleKey 数组，或单个 key）
 * @returns {boolean} true = 只读（监督）角色，所有写操作按钮都该隐藏
 */
export function isReadOnlyRole(roles) {
  return READONLY_ROLES.includes(resolveMenuRole(Array.isArray(roles) ? roles : [roles]))
}

/**
 * 展开成**叶子项**（真正可跳转的项）——分组项下钻到 `children`。
 *
 * 顶部菜单的激活态匹配、角色卡的「可访问页面」chips 都只认真实路由，
 * 一律从这里取，别直接遍历顶层（分组项的 `path` 不可跳转、`label` 也不是页面名）。
 * @param {RoleMenuItem[]} items
 * @returns {RoleMenuItem[]}
 */
export function menuLeaves(items) {
  return (items || []).flatMap((m) => {
    if (!m) return []
    return Array.isArray(m.children) && m.children.length ? menuLeaves(m.children) : [m]
  })
}

/** 全部菜单（去重、按固定顺序）—— 超管「看全部」模式用 */
export function allMenus() {
  const order = ['leader', 'academic', 'college', 'major', 'expert', 'sysadmin']
  const seen = new Set()
  const out = []
  for (const roleId of order) {
    for (const item of ROLE_MENU[roleId] || []) {
      // 分组项：组内叶子去重后**整组保留**（否则会把同一个分组拆成两个同名组）；全被显示过则跳过
      if (Array.isArray(item.children) && item.children.length) {
        const kids = item.children.filter((c) => !seen.has(c.path))
        kids.forEach((c) => seen.add(c.path))
        if (kids.length) out.push({ ...item, children: kids })
        continue
      }
      if (seen.has(item.path)) continue
      seen.add(item.path)
      out.push(item)
    }
  }
  return out
}

/** 当前角色名（用于页头/调试） */
export function roleLabel(roles) {
  const roleId = resolveMenuRole(Array.isArray(roles) ? roles : [roles])
  return ROLE_LABELS[roleId] || ''
}

/**
 * 用于界面展示的角色名（导航栏右上角、驾驶舱页头副标题）。
 *
 * 若依登录态下发的 `roles` 是 roleKey 数组（如 `["school_leader"]`），
 * 直接渲染会变成 `["school_leader"]` 这样的原始 JSON，所以要翻成中文。
 *
 * 规则：
 *   1. 优先用 `roleLabel()` 的中文映射（school_leader → 校领导）；
 *   2. 映射表未覆盖的 roleKey **回落原样显示**（比留空更有信息量，也便于发现未登记的角色）；
 *   3. 过滤若依占位 roleKey `ROLE_DEFAULT`（它表示「无角色」，显示出来没意义）；
 *   4. 一个可用角色都没有时返回 `''`，**调用方据此隐藏该片段，不要臆造默认角色名**。
 *
 * ★ 与角色菜单矩阵同源（都走 `ROLE_ALIASES`），保证「显示的角色」与「看到的菜单」一致。
 */
export function displayRoleLabel(roles) {
  const list = (Array.isArray(roles) ? roles : [roles]).filter((r) => r && r !== 'ROLE_DEFAULT')
  if (!list.length) return ''
  return roleLabel(list) || list.join(' / ')
}
