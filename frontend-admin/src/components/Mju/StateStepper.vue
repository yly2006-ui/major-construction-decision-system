<!-- 四图一表 · 批次阶段步进器（迁移自 mvp/web/src/components/StateStepper.vue） -->
<template>
  <div class="state-stepper">
    <div
      v-for="(s, i) in normalizedStages"
      :key="s.key"
      class="step"
      :class="{ active: i === activeIndex, done: i < activeIndex }"
    >
      <div class="dot">{{ i + 1 }}</div>
      <div class="info">
        <div class="title">{{ s.title }}</div>
        <div v-if="s.desc" class="desc">{{ s.desc }}</div>
      </div>
      <div v-if="i < normalizedStages.length - 1" class="line" :class="{ done: i < activeIndex }"></div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { BATCH_STAGES } from '@/utils/mju'

const props = defineProps({
  // 兼容两种传参：字符串数组 ['preparing', ...] 或对象数组 [{ key, title, desc }]
  stages: { type: Array, default: () => BATCH_STAGES },
  current: { type: String, default: '' },
  stage: { type: String, default: '' }
})

const normalizedStages = computed(() =>
  (props.stages || []).map((s) => {
    if (typeof s === 'string') {
      const meta = BATCH_STAGES.find((b) => b.key === s)
      return { key: s, title: meta ? meta.title : s, desc: meta ? meta.desc : '' }
    }
    return { key: s.key, title: s.title || s.key, desc: s.desc || '' }
  })
)

const activeIndex = computed(() => {
  const target = props.current || props.stage
  const i = normalizedStages.value.findIndex((s) => s.key === target)
  return i === -1 ? 0 : i
})
</script>

<style lang="scss" scoped>
.state-stepper {
  display: flex;
  align-items: flex-start;
  padding: 12px 0;
  overflow-x: auto;
}

.step {
  display: flex;
  align-items: center;
  position: relative;
  flex-shrink: 0;

  .dot {
    width: 28px;
    height: 28px;
    border-radius: 50%;
    background: #e5e7eb;
    color: #6b7280;
    display: flex;
    align-items: center;
    justify-content: center;
    font-weight: 600;
    font-size: 13px;
    transition: all 0.3s;
    flex-shrink: 0;
  }

  .info {
    margin-left: 8px;

    .title {
      font-size: 13px;
      font-weight: 500;
      color: var(--mju-text-primary, #1f2937);
      white-space: nowrap;
    }

    .desc {
      font-size: 11px;
      color: var(--mju-text-secondary, #6b7280);
      white-space: nowrap;
    }
  }

  .line {
    width: 60px;
    height: 2px;
    background: #e5e7eb;
    margin: 0 12px;
    margin-top: 14px;
    align-self: flex-start;
    flex-shrink: 0;

    &.done {
      background: var(--mju-primary, #2b5bff);
    }
  }

  &.active .dot {
    background: var(--mju-primary, #2b5bff);
    color: #fff;
    box-shadow: 0 0 0 4px rgba(43, 91, 255, 0.2);
  }

  &.active .info .title {
    color: var(--mju-primary, #2b5bff);
    font-weight: 600;
  }

  &.done .dot {
    background: var(--mju-primary, #2b5bff);
    color: #fff;
  }
}
</style>
