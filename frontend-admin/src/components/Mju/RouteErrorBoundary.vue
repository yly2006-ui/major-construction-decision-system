<template>
  <template v-if="!failed">
    <slot />
  </template>
  <div v-else class="app-container reb-wrap">
    <el-result icon="error" title="这一页没能渲染出来" :sub-title="subTitle">
      <template #extra>
        <el-button type="primary" @click="retry">重试本页</el-button>
        <el-button @click="reloadAll">整页刷新</el-button>
        <el-button @click="goHome">回首页</el-button>
      </template>
    </el-result>
  </div>
</template>

<script setup name="RouteErrorBoundary">
/**
 * ★ 2026-10-10：页面级错误边界（挂载/渲染异常兜底）。
 *
 * 【为什么需要】
 *   路由页都是懒加载组件。页面组件在 setup/挂载阶段抛出任何异常时，旧页已随
 *   out-in 过渡卸载、新页挂载失败，`<router-view>` 里什么都不剩 —— 表现为
 *   「URL 变了、顶栏还在、正文整页空白，刷新才恢复」（2026-10-09 前端同事
 *   录屏报障，机制已受控注入复现，详见 src/permission.js 顶部注释）。
 *
 * 【挂载位置（重要）】
 *   在 AppMain 里位于 `<Transition>` **外层**：Transition+KeepAlive 必须
 *   直接相邻，Vue 才能对它们做根节点扁平化与 out-in 特殊处理，中间隔一层
 *   组件会触发 "renders non-element root node" 并把页面卡成空白。
 *
 * 【复位】
 *   AppMain 传入 `:reset-key="route.fullPath"`：换页/换参自动清掉失败态，
 *   新页面照常渲染；失败态只在「出错的那一次视图树」里生效。
 *
 * 【为什么不在边界里自动重试】
 *   挂载异常若由持续性问题引起，自动重试会打成死循环；把「重试」交给用户
 *   一次点击，同时整页刷新/回首页留作手动逃生口。
 */
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

const props = defineProps({
  /** 变化即复位失败态（AppMain 传 route.fullPath） */
  resetKey: { type: [String, Number], default: '' }
})

const failed = ref(false)
const errMsg = ref('')

watch(() => props.resetKey, () => {
  if (failed.value) {
    failed.value = false
    errMsg.value = ''
  }
})

const subTitle = computed(() =>
  `多为瞬时异常，点「重试本页」即可恢复（错误信息：${errMsg.value || '未知'}）。` +
  `若每次都复现，请截图本提示并联系前端排查。`
)

// return false：错误在此终结，不再冒泡到 app.config.errorHandler（避免双重提示）
onErrorCaptured((err, _instance, info) => {
  errMsg.value = String((err && err.message) || err || '未知错误')
  console.error(`[页面兜底] ${info}:`, err)
  failed.value = true
  return false
})

/** 卸载并重挂当前路由（若依 TagsView「刷新」同款机制） */
function retry() {
  const target = route.fullPath
  failed.value = false
  router.replace({ path: '/redirect' + target })
}

function reloadAll() {
  window.location.reload()
}

function goHome() {
  failed.value = false
  router.replace('/')
}
</script>

<style lang="scss" scoped>
.reb-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 320px;
}
</style>
