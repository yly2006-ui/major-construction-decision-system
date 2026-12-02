<template>
  <div v-if="!item.hidden">
    <template v-if="hasOneShowingChild(item.children, item) && (!onlyOneChild.children || onlyOneChild.noShowingChildren) && !item.alwaysShow">
      <app-link v-if="onlyOneChild.meta" :to="resolvePath(onlyOneChild.path, onlyOneChild.query)">
        <el-menu-item :index="resolvePath(onlyOneChild.path)" :class="{ 'submenu-title-noDropdown': !isNest }">
          <svg-icon v-if="onlyOneChild.meta.icon || (item.meta && item.meta.icon)" :icon-class="onlyOneChild.meta.icon || (item.meta && item.meta.icon)"/>
          <template #title><span class="menu-title" :title="hasTitle(onlyOneChild.meta.title)">{{ onlyOneChild.meta.title }}</span></template>
        </el-menu-item>
      </app-link>
    </template>

    <el-sub-menu v-else ref="subMenu" :index="resolvePath(item.path)" teleported>
      <template v-if="item.meta" #title>
        <svg-icon v-if="item.meta && item.meta.icon" :icon-class="item.meta && item.meta.icon" />
        <span class="menu-title" :title="hasTitle(item.meta.title)">{{ item.meta.title }}</span>
      </template>

      <sidebar-item
        v-for="(child, index) in item.children"
        :key="child.path + index"
        :is-nest="true"
        :item="child"
        :base-path="resolvePath(child.path)"
        class="nest-menu"
      />
    </el-sub-menu>
  </div>
</template>

<script setup>
import { isExternal } from '@/utils/validate'
import AppLink from './Link'
import { getNormalPath } from '@/utils/ruoyi'

const props = defineProps({
  // route object
  item: {
    type: Object,
    required: true
  },
  isNest: {
    type: Boolean,
    default: false
  },
  basePath: {
    type: String,
    default: ''
  }
})

const onlyOneChild = ref({})

function hasOneShowingChild(children = [], parent) {
  if (!children) {
    children = []
  }
  const showingChildren = children.filter(item => {
    if (item.hidden) {
      return false
    }
    onlyOneChild.value = item
    return true
  })

  // When there is only one child router, the child router is displayed by default
  if (showingChildren.length === 1) {
    return true
  }

  // Show parent if there are no child router to display
  if (showingChildren.length === 0) {
    onlyOneChild.value = { ...parent, path: '', noShowingChildren: true }
    return true
  }

  return false
}

function resolvePath(routePath, routeQuery) {
  if (isExternal(routePath)) {
    return routePath
  }
  if (isExternal(props.basePath)) {
    return props.basePath
  }
  const fullPath = getNormalPath(props.basePath + '/' + routePath)
  if (routeQuery) {
    let query
    try {
      query = JSON.parse(routeQuery)
    } catch (e) {
      console.warn(
        '[menu] sys_menu.query 不是合法 JSON，已忽略该路由参数（不影响菜单渲染）:',
        routeQuery,
        e
      )
      return fullPath
    }
    return { path: fullPath, query: query }
  }
  return fullPath
}

function hasTitle(title){
  // ★ 2026-10-08：补空值保护。
  //   原实现直接读 `title.length`，只要 `meta.title` 缺失（undefined/null）就抛
  //   `TypeError: Cannot read properties of undefined (reading 'length')` ——
  //   而这是**渲染期**异常，会让整条 route navigation 挂掉（控制台连锁报
  //   `[Vue warn] Unhandled error during execution of component update` +
  //    `[Vue Router warn] uncaught error during route navigation`），侧边栏渲染中断。
  //   触发场景：constantRoutes 里登记了「无 meta.title 的辅助路由」（如纯 redirect 桩）。
  //   注意 `''`、`0` 等 falsy 值也要挡掉，故用 `!title` 而非 `title == null`。
  if (!title || typeof title !== 'string') {
    return ""
  }
  if (title.length > 5) {
    return title
  } else {
    return ""
  }
}
</script>
