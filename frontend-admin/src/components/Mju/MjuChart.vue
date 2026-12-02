<!-- 四图一表 · ECharts 容器（迁移自 mvp/web/src/components/Echarts.vue） -->
<template>
  <div ref="el" class="echarts-wrap" :style="{ height }"></div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import * as echarts from 'echarts'

const props = defineProps({
  option: { type: Object, default: null },
  height: { type: String, default: '320px' }
})

const el = ref(null)
let chart = null
let ro = null
let raf = 0

function render() {
  if (!el.value || !props.option) return
  if (!chart) chart = echarts.init(el.value)
  chart.setOption(props.option, true)
}

function resize() {
  if (chart) chart.resize()
}

/**
 * 容器尺寸变化就重算 —— 只监听 window.resize 是不够的：
 * 侧边栏折叠、页签切换、以及**打印时版面宽度从 1404px 变成纸宽**，
 * 都不会触发 window.resize。画布维持旧宽度，右侧年份就被纸边裁掉，
 * 打印出来只剩前半段折线（2026-11-08 甲方反馈「图表回显不完整」）。
 */
function observeSize() {
  if (typeof ResizeObserver === 'undefined' || !el.value) return
  ro = new ResizeObserver(() => {
    cancelAnimationFrame(raf)
    raf = requestAnimationFrame(resize)
  })
  ro.observe(el.value)
}

onMounted(() => {
  render()
  window.addEventListener('resize', resize)
  observeSize()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  cancelAnimationFrame(raf)
  if (ro) {
    ro.disconnect()
    ro = null
  }
  if (chart) {
    chart.dispose()
    chart = null
  }
})

watch(
  () => props.option,
  () => nextTick(render),
  { deep: true }
)

defineExpose({ resize })
</script>

<style scoped>
.echarts-wrap {
  width: 100%;
}

/* 打印兜底：JS 在打印排版期间不执行，画布会保持屏幕宽度（如 1404px），
   而 A4 横向可打印区只有约 1040px ⇒ 右侧几列年份被裁掉。
   这里把画布按纸宽等比缩放，宁可略小一点，也不能缺一半。 */
@media print {
  .echarts-wrap {
    width: 100% !important;
  }

  .echarts-wrap :deep(div),
  .echarts-wrap :deep(canvas) {
    width: 100% !important;
    height: auto !important;
  }
}
</style>
