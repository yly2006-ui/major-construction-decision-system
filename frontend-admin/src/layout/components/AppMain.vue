<template>
  <section class="app-main">
    <router-view v-slot="{ Component, route }">
      <!-- ★ 2026-10-10：包一层 RouteErrorBoundary（放 <Transition> **外层** ——
           Transition+KeepAlive 必须直接相邻，Vue 才能扁平化根节点做 out-in 动画，
           中间插组件会出现 "renders non-element root node" 并把页面卡空）。
           页面组件挂载/渲染抛异常时给出页内兜底界面（重试/刷新/回首页），
           替代此前「旧页已卸载、新页挂不上 → 整页空白，刷新才恢复」的形态。
           :reset-key=route.fullPath → 换页/换参自动复位失败态。 -->
      <route-error-boundary :reset-key="route.fullPath">
        <!-- ★ 2026-11-18：去掉 <transition mode="out-in">（甲方测试记录第 3 条仍复现）。
             只要离场过渡因任何原因没有走完，out-in 就不会挂载新页 —— 表现正是
             「URL 已变、顶栏还在、正文空白、刷新才恢复」。业务页不需要这 220ms 动画，
             直接同步切换，从根上消除这一类空白；KeepAlive 缓存与错误边界不受影响。 -->
        <keep-alive :include="tagsViewStore.cachedViews">
          <component v-if="!route.meta.link" :is="Component" :key="route.path"/>
        </keep-alive>
      </route-error-boundary>
    </router-view>
    <iframe-toggle />
    <copyright />
  </section>
</template>

<script setup>
import copyright from "./Copyright/index"
import iframeToggle from "./IframeToggle/index"
import RouteErrorBoundary from '@/components/Mju/RouteErrorBoundary.vue'
import useTagsViewStore from '@/store/modules/tagsView'

const route = useRoute()
const router = useRouter()
const tagsViewStore = useTagsViewStore()

/**
 * ★ 2026-11-11：整页空白自愈（甲方测试记录第 3 条）
 *
 * 【已有什么】permission.js 的 router.onError 自愈只管「导航抛错」，
 *   RouteErrorBoundary 只管「页面组件抛异常」。而实际报障是：
 *   URL 已经切到目标页、控制台一条错都没有、正文却是一片空白，
 *   手动 F5 立刻正常 —— 这类「什么都没抛，就是没渲染」的情况上面两道兜底都接不住
 *   （典型成因：out-in 过渡的 transitionend 丢失、动态路由刚注册完组件还没就绪）。
 *
 * 【怎么做】路由停下 1.6 秒后回看一眼 `.app-main`：首个子元素不存在、
 *   高度不足 8px，或计算后的 opacity ≈ 0（过渡卡在 enter 起点），就判定为空白，
 *   自动整页刷新一次 —— 与用户手按 F5 等价，但不用他手动来。
 *   同一地址每个会话最多自愈 1 次：第二次仍空白说明是真 bug，刷新只会掩盖它，
 *   此时保留现场并打日志。
 */
const BLANK_RECOVER_KEY = 'mju:blank-recover-counts'
let blankTimer = 0

function viewIsBlank() {
  const main = document.querySelector('.app-main')
  if (!main) return false
  const child = main.firstElementChild
  if (!child) return true
  if (child.getBoundingClientRect().height < 8) return true
  const opacity = Number(window.getComputedStyle(child).opacity)
  return !Number.isNaN(opacity) && opacity < 0.05
}

function armBlankWatch(target) {
  window.clearTimeout(blankTimer)
  blankTimer = window.setTimeout(() => {
    if (router.currentRoute.value.fullPath !== target) return
    // 站内 iframe（meta.link）本来就不渲染页面组件，不算空白
    if (router.currentRoute.value.meta && router.currentRoute.value.meta.link) return
    if (!viewIsBlank()) return
    // 二次确认：慢网下懒加载 chunk 可能还在路上，别抢在页面挂载前刷新
    blankTimer = window.setTimeout(() => {
      if (router.currentRoute.value.fullPath !== target) return
      if (!viewIsBlank()) return
      recoverBlank(target)
    }, 1800)
  }, 1600)
}

function recoverBlank(target) {
  let counts = {}
  try { counts = JSON.parse(sessionStorage.getItem(BLANK_RECOVER_KEY) || '{}') } catch (e) { counts = {} }
  if ((counts[target] || 0) >= 1) {
    console.error(`[空白自愈] "${target}" 已自动刷新过一次仍为空白，停止重试，保留现场供排查`)
    return
  }
  counts[target] = (counts[target] || 0) + 1
  try { sessionStorage.setItem(BLANK_RECOVER_KEY, JSON.stringify(counts)) } catch (e) { /* 存不上就少一层保护 */ }
  console.warn(`[空白自愈] 路由已切到 "${target}" 但正文没有任何可见内容，自动刷新一次`)
  window.location.reload()
}

watch(() => route.fullPath, (to) => { if (to) armBlankWatch(to) }, { immediate: true })

onBeforeUnmount(() => window.clearTimeout(blankTimer))

onMounted(() => {
  addIframe()
})

watchEffect(() => {
  addIframe()
})

function addIframe() {
  if (route.meta.link) {
    useTagsViewStore().addIframeView(route)
  }
}
</script>

<style lang="scss" scoped>
.app-main {
  /* 50= navbar  50  */
  min-height: calc(100vh - 50px);
  width: 100%;
  position: relative;
  overflow: hidden;
  background: var(--mju-app-bg, #f8fafc);
}

.fixed-header + .app-main {
  overflow-y: auto;
  scrollbar-gutter: auto;
  height: calc(100vh - 50px);
  min-height: 0px;
}

.app-main:has(.copyright) {
  padding-bottom: 36px;
}

.fixed-header + .app-main {
  margin-top: 50px;
}

.hasTagsView {
  .app-main {
    /* 84 = navbar + tags-view = 50 + 34 */
    min-height: calc(100vh - 84px);
  }

  .fixed-header + .app-main {
    margin-top: 84px;
    height: calc(100vh - 84px);
    min-height: 0px;
  }
}

/* 移动端fixed-header优化 */
@media screen and (max-width: 991px) {
  .fixed-header + .app-main {
    padding-bottom: max(60px, calc(constant(safe-area-inset-bottom) + 40px));
    padding-bottom: max(60px, calc(env(safe-area-inset-bottom) + 40px));
    overscroll-behavior-y: none;
  }

  .hasTagsView .fixed-header + .app-main {
    padding-bottom: max(60px, calc(constant(safe-area-inset-bottom) + 40px));
    padding-bottom: max(60px, calc(env(safe-area-inset-bottom) + 40px));
    overscroll-behavior-y: none;
  }
}

@supports (-webkit-touch-callout: none) {
  @media screen and (max-width: 991px) {
    .fixed-header + .app-main {
      padding-bottom: max(17px, calc(constant(safe-area-inset-bottom) + 10px));
      padding-bottom: max(17px, calc(env(safe-area-inset-bottom) + 10px));
      height: calc(100svh - 50px);
      height: calc(100dvh - 50px);
    }

    .hasTagsView .fixed-header + .app-main {
      padding-bottom: max(17px, calc(constant(safe-area-inset-bottom) + 10px));
      padding-bottom: max(17px, calc(env(safe-area-inset-bottom) + 10px));
      height: calc(100svh - 84px);
      height: calc(100dvh - 84px);
    }
  }
}
</style>

<style lang="scss">
::-webkit-scrollbar {
  width: 6px;
  height: 6px;
}

::-webkit-scrollbar-track {
  background-color: #f1f1f1;
}

::-webkit-scrollbar-thumb {
  background-color: #c0c0c0;
  border-radius: 3px;
}
</style>
