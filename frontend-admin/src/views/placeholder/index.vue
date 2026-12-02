<template>
  <div class="placeholder-page">
    <div class="placeholder-card">
      <el-empty :description="`「${route.meta.title || '该模块'}」建设中`">
        <!-- ★ 2026-10-08：与 404 页同一口径 —— 落点按角色退到**他自己的落地页**，
             不再写死 /dashboard。原因：驾驶舱只属于校领导 / 教务处，
             专业负责人、学院管理员的菜单里没有它（详见 roleMenu#landingInfoForRole）。 -->
        <el-button type="primary" plain @click="goHome">返回{{ home.label }}</el-button>
      </el-empty>
    </div>
  </div>
</template>

<script setup>
// ⚠ store 与项目内 utils 必须显式导入（auto-import 只覆盖 vue / vue-router / pinia）。
import useUserStore from '@/store/modules/user'
import { landingInfoForRole } from '@/utils/roleMenu'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

/** 「返回」按钮的落点 + 文案：按当前角色退到他自己的落地页 */
const home = computed(() => landingInfoForRole(userStore.roles))

function goHome() {
  router.push(home.value.path)
}
</script>

<style lang="scss" scoped>
.placeholder-page {
  min-height: calc(100vh - 50px);
  padding: 16px 20px 24px;
  background: #f4f6fb;
  box-sizing: border-box;
}

.placeholder-card {
  background: #fff;
  border: 1px solid #eef1f7;
  border-radius: 10px;
  padding: 60px 20px;
}

html.dark .placeholder-page {
  background: #101014;
}

html.dark .placeholder-card {
  background: #1d1e1f;
  border-color: #303030;
}
</style>
