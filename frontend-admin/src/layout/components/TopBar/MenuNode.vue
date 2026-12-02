<!--
  顶部菜单 · 递归渲染节点（2026-10-07 新增）

  ★ 为什么需要独立组件：
    TopBar / TopNav 的模板原先只展开**一层** children（`el-sub-menu` → `el-menu-item`）。
    而「后端菜单优先」改造后，菜单项来自 `/getRouters` —— 后端结构天然是多层的
    （Layout → ParentView → 叶子），即便 `roleMenu.js#fromBackendMenus` 已经压平到两层，
    「更多…」这类折叠仍会再造一层。手写多层模板既啰嗦又会在层级变化时失效。
    故改为**自引用递归组件**：任意深度都能正确渲染成嵌套的 `el-sub-menu` / `el-menu-item`。

  ★ 用法（在 el-menu 内）：
      <menu-node v-for="item in menus" :key="item.path" :item="item" />

  ★ 自引用靠 `name: 'MenuNode'`（Vue 3 SFC 显式 name 后可递归引用自身）。
-->
<template>
  <el-sub-menu v-if="hasChildren" :index="item.path || item.label">
    <template #title>
      <span class="menu-title">{{ item.label }}</span>
    </template>
    <menu-node v-for="child in item.children" :key="child.path || child.label" :item="child" />
  </el-sub-menu>
  <el-menu-item v-else :index="item.path">
    <span class="menu-title">{{ item.label }}</span>
  </el-menu-item>
</template>

<script>
export default {
  name: 'MenuNode',
  props: {
    item: { type: Object, required: true }
  },
  computed: {
    hasChildren() {
      return Array.isArray(this.item.children) && this.item.children.length > 0
    }
  }
}
</script>
