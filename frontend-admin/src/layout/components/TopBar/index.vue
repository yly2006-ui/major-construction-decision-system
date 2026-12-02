<!--
  顶部导航栏（navType = 3 · 纯顶部）

  ★ 为什么改这里：Navbar.vue 里 `navType == 3` 渲染的是 `<top-bar>`（不是 TopNav），
    而「更多菜单」折叠逻辑就在本文件 —— visibleNumber 默认 5，`slice(0,5)` 之后的
    菜单被塞进 el-sub-menu「更多菜单」。设计稿要的是**平铺 + 按角色裁剪**，故：
      · 菜单来源改为 src/utils/roleMenu.js 的 ROLE_MENU（角色 → 菜单矩阵）
      · 角色识别不了时回落后端菜单（sidebarRouters），并按需拼出真实路径
      · 去掉 visibleNumber / 更多菜单 折叠；宽度不够改为容器横向滚动

  ★ 与 TopNav/index.vue 的关系：本工程用 navType = 3，只走本文件；
    TopNav 仅在 navType = 2（混合）时生效，两边口径保持一致。
-->
<template>
  <el-menu
    class="topbar-menu"
    :ellipsis="false"
    :default-active="activeMenu"
    :active-text-color="theme"
    mode="horizontal"
    @select="handleSelect"
  >
    <!-- ★ 2026-10-07：改用递归组件 MenuNode —— 支持任意层级（后端菜单是多层嵌套，
         「更多…」折叠还会再造一层）。原先的手写「一层 sub-menu + 一层 item」
         在深层级下会渲染不出叶子（分组点开是空的），详见 MenuNode.vue 注释。 -->
    <menu-node v-for="item in menus" :key="item.path || item.label" :item="item" />
  </el-menu>
</template>

<script setup>
import { isHttp } from '@/utils/validate'
// ★ 2026-10-07：getNormalPath 随 fullPathOf 一并移除（路径拼接已移到 roleMenu.js#fromBackendMenus）
import useAppStore from '@/store/modules/app'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'
import useUserStore from '@/store/modules/user'
import MenuNode from './MenuNode.vue'
import { menuLeaves, resolveTopMenus } from '@/utils/roleMenu'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const settingsStore = useSettingsStore()
const permissionStore = usePermissionStore()
const userStore = useUserStore()

const theme = computed(() => settingsStore.theme)

// 菜单：★ 2026-10-07 改为**后端菜单优先、角色矩阵兜底**（走统一入口 resolveTopMenus）
//   · 后端 /getRouters 下发了菜单 → 直接用（改菜单只改 sys_menu，前端零改动）
//   · 后端没配 / 该角色无菜单     → 回落 ROLE_MENU 硬编码矩阵（防「空菜单」回归）
//   ⚠ 不要再在这里各自写 menuForRole()：两处口径会失配（TopNav 也走同一个入口）
//   ⚠ 路径拼接（/review + output + lists ⇒ /review/output/lists）已移到
//     roleMenu.js#fromBackendMenus，此处不再需要 fullPathOf（已删，勿加回）。
//   ⚠⚠ 「后端菜单未就绪」不能当「后端没配菜单」处理：getRouters 回来之前
//      topbarRouters 是 []，此时**不能回落到矩阵** —— 否则会出现「先渲染矩阵菜单、
//      后端数据到达后菜单整体换一批」的闪烁与顺序跳动（用户切换路由时会看到）。
//      故未就绪时保持空菜单（容器是横向 auto 布局，不会抖动），就绪后再一次性渲染。
//      判据用 `roles.length` 而不是 `topbarRouters.length`：roles 是 getInfo 先落地的，
//      它一到就说明 permission store 的 generateRoutes 正在进行中（同一 await 链）。
const menus = computed(() => {
  // 未就绪（roles 还没拿到，说明 getInfo/getRouters 链条仍在跑）→ 保持空，避免菜单闪烁
  if (!userStore.roles || userStore.roles.length === 0) return []
  return resolveTopMenus(permissionStore.topbarRouters, userStore.roles).items
})

/** 叶子路径（分组项自动下钻 children）——激活态匹配用，见下 */
const leafPaths = computed(() => menuLeaves(menus.value).map((m) => m.path))

// 激活项：meta.activeMenu 优先，其次精确命中，最后最长前缀命中
// （如 /profile/M-1/industry → /profile）
// ★ 匹配只看**叶子路径**（分组项下钻 children）——分组项的 path 不是可跳转路由，
//   若把它算进来，访问 /review/snapshot/gate 这类未登记页时会错高亮到分组上。
const activeMenu = computed(() => {
  const { meta, path } = route
  if (meta.activeMenu) return meta.activeMenu
  const leaves = leafPaths.value
  if (leaves.includes(path)) return path
  const hit = leaves
    .filter((p) => p && p !== '/' && path.startsWith(p + '/'))
    .sort((a, b) => b.length - a.length)[0]
  return hit || path
})

function handleSelect(key) {
  if (isHttp(key)) {
    // http(s):// 路径新窗口打开
    window.open(key, '_blank')
    return
  }
  router.push(key)
  // 纯顶部导航：目标都是单页，隐藏左侧联动菜单
  appStore.toggleSideBarHide(true)
}
</script>

<style lang="scss">
/* menu item */
.topbar-menu.el-menu--horizontal .el-submenu__title, .topbar-menu.el-menu--horizontal .el-menu-item {
  padding: 0 10px !important;
}

.topbar-menu.el-menu--horizontal > .el-menu-item {
  float: none;
  height: 50px !important;
  line-height: 50px !important;
  color: #303133 !important;
  padding: 0 5px !important;
  margin: 0 10px !important;
}

.el-sub-menu.is-active .svg-icon, .el-menu-item.is-active .svg-icon + span, .el-sub-menu.is-active .svg-icon + span, .el-sub-menu.is-active .el-sub-menu__title span {
  color: v-bind(theme);
}

/* sub-menu item */
.topbar-menu.el-menu--horizontal > .el-sub-menu .el-sub-menu__title {
  float: none;
  line-height: 50px !important;
  color: #303133 !important;
  margin: 0 15px -3px!important;
}

/* menu__title el-menu-item */
.topbar-menu.el-menu--horizontal .el-sub-menu__title, .topbar-menu.el-menu--horizontal .el-menu-item {
  height: 60px;
}

/* ===== 还原四图一表设计稿：纯文字菜单 + 胶囊激活态 ===== */
.topbar-menu.el-menu--horizontal {
  border-bottom: none !important;
  height: 50px !important;
}

/* 容器不折叠成「更多菜单」，宽度不够时横向滚动。
   ★ 2026-10-08：滚动职责**归本元素自己** —— Logo / 学年 / 右侧用户区都是它的
     兄弟节点、在 .navbar 另一侧，不参与滚动（用户要求「只从系统管理开始滚」）。
     滚动条的具体样式（6px 细条、浮层式不占高）写在 Navbar.vue 的
     `.topbar-container` 里，两处同元素、需保持口径一致。
   ★ 这里只声明 overflow-x，**不要**再加 `&::-webkit-scrollbar { display:none }` ——
     那正是改动前「能滚但看不到滚动条」的成因。 */
.topbar-menu.el-menu--horizontal.topbar-container {
  display: flex;
  flex-wrap: nowrap;
  overflow-x: auto;
  overflow-y: hidden;
}

.topbar-menu.el-menu--horizontal > .el-menu-item {
  float: none;
  flex: 0 0 auto;
  height: 32px !important;
  line-height: 32px !important;
  margin: 9px 4px !important;
  padding: 0 12px !important;
  border-radius: 4px;
  border-bottom: none !important;
  color: #1f2937 !important;
  font-size: 14px;
  transition: background-color 0.2s, color 0.2s;
}

.topbar-menu.el-menu--horizontal > .el-menu-item.is-active {
  background-color: rgba(43, 91, 255, 0.12) !important;
  color: #2b5bff !important;
  font-weight: 500;
  border-bottom: none !important;
}

.topbar-menu.el-menu--horizontal > .el-menu-item:not(.is-active):hover,
.topbar-menu.el-menu--horizontal > .el-menu-item:not(.is-disabled):focus {
  background-color: rgba(43, 91, 255, 0.08) !important;
  color: #2b5bff !important;
}

/* 隐藏菜单内的 svg 图标，还原纯文字菜单 */
.topbar-menu .svg-icon {
  display: none !important;
}

/* 二级菜单（分组项）——与一级项同高同距同字号，视觉上是「一个可展开的菜单项」。
   ★ 箭头已隐藏（见下），外观与一级项完全一致；hover 与点击标题仍可展开下拉。
   ★ 下拉面板由 EP teleport 到 body（el-menu--popup），不受本容器 overflow-x 裁剪。
   ★★ 必须 `flex: 0 0 auto`（= flex-shrink:0，对齐上面的 .el-menu-item）：容器是 flex+nowrap，
      分组项若可收缩，窄视口（实测 1366）会被压窄 → 标签**文字截断**（「快照与审定」显示成「快…」、
      「组织与主数据」显示成「组」）。更坑的是此时 `scrollWidth === clientWidth`、肉眼之外一切正常，
      **DOM 断言会误报「0 溢出」**——真实的宽度不足被伪装成"刚好放下"。宁可让它溢出（可横向滚动），
      也不要被压扁：溢出至少有滚动条可救，截断是直接不可读。 */
.topbar-menu.el-menu--horizontal > .el-sub-menu {
  float: none;
  flex: 0 0 auto;
  height: 32px !important;
  line-height: 32px !important;
  margin: 9px 4px !important;
}

.topbar-menu.el-menu--horizontal > .el-sub-menu .el-sub-menu__title {
  float: none;
  height: 32px !important;
  line-height: 32px !important;
  margin: 0 !important;
  padding: 0 12px !important;
  border-radius: 4px;
  border-bottom: none !important;
  color: #1f2937 !important;
  font-size: 14px;
}

.topbar-menu.el-menu--horizontal > .el-sub-menu.is-active .el-sub-menu__title {
  background-color: rgba(43, 91, 255, 0.12) !important;
  color: #2b5bff !important;
}

/* 隐藏分组项的下拉箭头 —— 还原「纯文字菜单」观感，分组与一级项外观完全一致。
   ★ EP 在 horizontal 模式下把箭头渲染成 `<i class="el-icon el-sub-menu__icon-arrow">`，
     箭头字体图标 12px + `margin-left: 8px`，每个分组约省 20px（下同：宽度也要一起量）。
   ★ 注意别用 `.svg-icon` 那条规则去够它——那条只管自定义 svg-icon 组件，EP 箭头是 el-icon，够不到。
   ★ 隐藏后展开能力不受影响：EP horizontal 是 **hover 展开** 且 `@select` 仍绑在子项上，
     标题本身不可点击跳转（path 不是真实路由），所以无需点击箭头。 */
.topbar-menu.el-menu--horizontal > .el-sub-menu > .el-sub-menu__title .el-sub-menu__icon-arrow {
  display: none !important;
}
</style>
