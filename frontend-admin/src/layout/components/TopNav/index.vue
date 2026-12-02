<!--
  顶部导航（navType = 3 · 纯顶部）
  按「角色 → 菜单」矩阵渲染（src/utils/roleMenu.js），不再折叠成「更多菜单」。

  · 角色可识别  → 用矩阵里的菜单（平铺、顺序固定、只显示该角色的项）
  · 角色识别不了 → 回落到后端菜单（topbarRouters），行为与改造前一致
  · 宽度不够    → 容器横向滚动，而不是折叠下拉
-->
<template>
  <el-menu
    :default-active="activeMenu"
    mode="horizontal"
    @select="handleSelect"
    :ellipsis="false"
  >
    <!-- ★ 2026-10-07：与 TopBar 统一改用递归组件，支持任意层级 -->
    <menu-node v-for="item in menus" :key="item.path || item.label" :item="item" />
  </el-menu>
</template>

<script setup>
import { isHttp } from '@/utils/validate'
import useAppStore from '@/store/modules/app'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'
import useUserStore from '@/store/modules/user'
import MenuNode from '../TopBar/MenuNode.vue'
import { menuLeaves, resolveTopMenus } from '@/utils/roleMenu'

const appStore = useAppStore()
const settingsStore = useSettingsStore()
const permissionStore = usePermissionStore()
const userStore = useUserStore()
const route = useRoute()
const router = useRouter()

// 主题颜色
const theme = computed(() => settingsStore.theme)

// 菜单：★ 2026-10-07 改为**后端菜单优先、角色矩阵兜底**（与 TopBar 走同一入口）
//   · 后端 /getRouters 下发了菜单 → 直接用；没配 → 回落 ROLE_MENU 矩阵
//   · 未就绪（roles 为空）→ 保持空，避免菜单闪烁
const menus = computed(() => {
  if (!userStore.roles || userStore.roles.length === 0) return []
  return resolveTopMenus(permissionStore.topbarRouters, userStore.roles).items
})

/** 叶子路径（分组项自动下钻 children）——分组项的 path 不是可跳转路由，不能参与匹配 */
const leafPaths = computed(() => menuLeaves(menus.value).map((m) => m.path))

// 默认激活的菜单：优先精确命中，其次最长前缀命中（如 /profile/M-1/industry → /profile）
const activeMenu = computed(() => {
  const path = route.path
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
  // 角色菜单全部是单页目标，直接跳转并隐藏左侧联动菜单
  router.push(key)
  appStore.toggleSideBarHide(true)
}
</script>

<style lang="scss">
.topmenu-container.el-menu--horizontal {
  height: 50px !important;
  border-bottom: none;
  /* ★ 2026-10-08：与 TopBar 口径一致 —— 菜单段自己横向滚动，
     Logo / 学年 / 右侧用户区不跟着滚。滚动条样式见 Navbar.vue《.topbar-container》。 */
  display: flex;
  flex-wrap: nowrap;
  overflow-x: auto;
  overflow-y: hidden;
}

.topmenu-container.el-menu--horizontal > .el-menu-item {
  float: none;
  flex: 0 0 auto;
  height: 50px !important;
  line-height: 50px !important;
  color: #303133 !important;
  padding: 0 6px !important;
  margin: 0 8px !important;
  font-size: 14px;
}

.topmenu-container.el-menu--horizontal > .el-menu-item.is-active {
  border-bottom: 2px solid #{'var(--theme)'} !important;
  color: #{'var(--theme)'} !important;
  font-weight: 600;
}

/* 二级菜单（分组项）：与一级项同高同距，标题样式对齐（激活态沿用一级的下划线主题色） */
.topmenu-container.el-menu--horizontal > .el-sub-menu {
  float: none;
  flex: 0 0 auto;
  height: 50px !important;
  line-height: 50px !important;
}

.topmenu-container.el-menu--horizontal > .el-sub-menu .el-sub-menu__title {
  height: 50px !important;
  line-height: 50px !important;
  color: #303133 !important;
  padding: 0 6px !important;
  margin: 0 8px !important;
  font-size: 14px;
}

.topmenu-container.el-menu--horizontal > .el-sub-menu.is-active .el-sub-menu__title {
  border-bottom: 2px solid #{'var(--theme)'} !important;
  color: #{'var(--theme)'} !important;
  font-weight: 600;
}

/* 隐藏分组项的下拉箭头（与 TopBar 口径一致）——EP 的箭头是 el-icon.el-sub-menu__icon-arrow，
   不是自定义 .svg-icon，故「隐藏 svg 图标」那条规则够不到它。隐藏后 hover 展开不受影响。 */
.topmenu-container.el-menu--horizontal > .el-sub-menu > .el-sub-menu__title .el-sub-menu__icon-arrow {
  display: none !important;
}

/* 背景色隐藏 */
.topmenu-container.el-menu--horizontal > .el-menu-item:not(.is-disabled):focus,
.topmenu-container.el-menu--horizontal > .el-menu-item:not(.is-disabled):hover {
  background-color: #ffffff;
}
</style>
