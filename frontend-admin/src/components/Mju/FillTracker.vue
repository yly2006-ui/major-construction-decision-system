<!--
  四图一表 · 填报进度条（版式移植自 v2 MVP `components/ProgressTracker.vue`）

  横向 4 节点进度条：节点 = 圆点（已完成画对勾，未完成为序号）+ 名称，
  节点之间是连接线（双方都完成=实线蓝、前一个完成=虚线蓝、否则灰）。

  【与 v2 的差异 —— 刻意的】
    1. v2 底部那行「本次 Nmin · 累计 Mmin」依赖前端会话计时（`store.sessionElapsed()`），
       本项目没有会话计时这一层：填报耗时由服务端 `submission.elapsedMinutes` 下发。
       所以本组件不画那行，时长由调用页按服务端字段自行展示 —— 不臆造计时。
    2. v2 自己按 `store.filling.progress` 推断节点，本组件**只渲染调用方给的数据**。
       节点集合与完成态一律来自服务端 `submission/detail` 的 `progress.steps`（实测 4 步：
       industry / post / capability / review），组件不做业务推断，避免前后端两套口径。

  【用法】
    <fill-tracker :steps="progressSteps" current="industry" @go="onTrackerGo" />
    steps: [{ key, title, done }]，key 命中 STEP_KEYS 的节点才可点击跳转。
-->
<template>
  <div class="fill-tracker">
    <div class="steps-bar">
      <template v-for="(s, idx) in steps" :key="s.key">
        <div class="step-node" :class="stateCls(s, idx)" @click="onClick(s)">
          <div class="step-dot">
            <svg v-if="s.done" class="dot-check" viewBox="0 0 16 16" fill="none">
              <path
                d="M3 8.5l3.5 3.5L13 5"
                stroke="currentColor"
                stroke-width="2.2"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
            </svg>
            <span v-else class="dot-num">{{ idx + 1 }}</span>
          </div>
          <div class="step-label">{{ labelOf(s) }}</div>
        </div>
        <div v-if="idx < steps.length - 1" class="step-line" :class="lineCls(idx)">
          <div class="line-core"></div>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

/** 有独立页面的节点（其余 key 是动作不是页面，点了不跳，避免落 404） */
const NAV_STEPS = ['industry', 'post', 'capability', 'review']

const props = defineProps({
  /** 服务端下发的步骤：[{ key, title, done }] */
  steps: { type: Array, default: () => [] },
  /** 当前所处的节点 key；不在列表里（如工作台页）则不高亮任何节点 */
  current: { type: String, default: '' }
})

const emit = defineEmits(['go'])

const activeIndex = computed(() => props.steps.findIndex((s) => s.key === props.current))

function labelOf(s) {
  return s.title || s.label || s.key
}

function stateCls(s, idx) {
  if (s.done) return 'is-done'
  if (idx === activeIndex.value) return 'is-active'
  return 'is-wait'
}

function lineCls(idx) {
  const cur = props.steps[idx]
  const next = props.steps[idx + 1]
  if (cur?.done && next?.done) return 'line-done'
  if (cur?.done) return 'line-transition'
  return 'line-wait'
}

function onClick(s) {
  if (!NAV_STEPS.includes(s.key)) return
  if (s.key === props.current) return
  emit('go', s.key)
}
</script>

<style lang="scss" scoped>
.fill-tracker {
  padding: 6px 0 2px;
}

.steps-bar {
  display: flex;
  align-items: center;
  padding: 8px 0 4px;
}

.step-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
  cursor: pointer;
  transition: transform 0.2s;

  &:hover {
    transform: scale(1.04);
  }
}

.step-line {
  flex: 1;
  height: 2px;
  margin: 0 4px;
  display: flex;
  align-items: center;

  .line-core {
    width: 100%;
    height: 2px;
    border-radius: 1px;
    transition: all 0.3s;
  }

  &.line-done .line-core {
    background: var(--mju-primary);
  }

  &.line-transition .line-core {
    background: transparent;
    height: 0;
    border-top: 2px dashed var(--mju-primary);
  }

  &.line-wait .line-core {
    background: #e5e6eb;
  }
}

.step-dot {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.3s;
  flex-shrink: 0;
}

.dot-check {
  width: 14px;
  height: 14px;
  color: #fff;
}

.dot-num {
  font-size: 13px;
  font-weight: 600;
  line-height: 1;
}

.step-node.is-wait .step-dot {
  background: #fff;
  border: 2px solid #d5d6db;
}

.step-node.is-wait .dot-num,
.step-node.is-wait .step-label {
  color: #86909c;
}

.step-node.is-active .step-dot {
  background: var(--mju-primary);
  border: 2px solid var(--mju-primary);
  box-shadow: 0 0 0 6px rgba(120, 135, 160, 0.08), 0 2px 8px rgba(10, 87, 240, 0.3);
}

.step-node.is-active .dot-num {
  color: #fff;
}

.step-node.is-active .step-label {
  color: var(--mju-primary);
  font-weight: 600;
}

.step-node.is-done .step-dot {
  background: var(--mju-primary);
  border: 2px solid var(--mju-primary);
}

.step-node.is-done .step-label {
  color: var(--mju-text-primary);
}

.step-label {
  font-size: 13px;
  font-weight: 500;
  color: var(--mju-text-primary);
  white-space: nowrap;
  transition: all 0.3s;
}
</style>
