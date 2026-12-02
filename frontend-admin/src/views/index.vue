<template>
  <div class="index-redirect">
    <el-empty description="正在跳转到你的工作台…" />
  </div>
</template>

<script setup>
/**
 * 后端菜单「首页」的落点组件（sys_menu.component = 'index'）。
 *
 * 【为什么需要这个文件】
 *   `sys_menu` 里「首页」这条菜单的 `component='index'`，若依的 `loadView('index')`
 *   会去 `src/views/` 下找 `index.vue`。此前**该文件不存在** ⇒ 菜单下发的路由虽然
 *   注册成功，但组件为空 → 用户点「首页」只看到一片空白板（无报错、无提示）。
 *
 * 【本页做什么】
 *   本工程的角色落地页由 `utils/roleMenu.js#ROLE_LANDING` 决定（学院管理员 → 专业台账、
 *   教务处 → 批次管理等），登录/回首页的换落点逻辑在 `src/permission.js` 守卫里、且只对
 *   「经根路径 / 或来自 /login」的 `/dashboard` 生效。若用户（或旧书签、或后端菜单）
 *   直接走到 `/index`，那条分支不会命中 ⇒ 需要本页把角色送回他自己的落点。
 *
 * 【安全边界】
 *   · `landingPathForRole()` 识别不出角色时返回 `''`，此处回落工程默认首页 `/dashboard`；
 *   · `landing !== '/index'` 是防自跳转的死循环保护（正常配置下 landing 不会是 `/index`）。
 *   ⚠ 本页**无业务内容**，只做一次 replace，不要往里加功能。
 */
// ⚠ 本工程 auto-import（vite/plugins/auto-import.js）只覆盖 vue / vue-router / pinia
//   的 API，`useRouter` 可用但 store 与项目内 utils **必须显式导入**。
import useUserStore from '@/store/modules/user'
import { landingPathForRole } from '@/utils/roleMenu'

defineOptions({ name: 'Index' })

const router = useRouter()
const userStore = useUserStore()

const landing = landingPathForRole(userStore.roles) || '/dashboard'
if (landing !== '/index') {
  router.replace(landing)
}
</script>

<style lang="scss" scoped>
.index-redirect {
  min-height: calc(100vh - 50px);
  padding: 16px 20px 24px;
  background: #f4f6fb;
  box-sizing: border-box;
}

html.dark .index-redirect {
  background: #101014;
}
</style>
