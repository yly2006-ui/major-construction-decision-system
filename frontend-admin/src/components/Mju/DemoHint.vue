<!-- 四图一表 · 演示提示条（迁移自 mvp/web/src/components/DemoHint.vue） -->
<template>
  <div class="demo-hint">
    <span v-if="br" class="br-code">{{ br }}</span>
    <span class="hint-text">{{ text || desc }}</span>
    <span v-if="sample" class="sample-tag">样例 {{ sample }}</span>
  </div>
</template>

<script setup>
defineProps({
  br: { type: String, default: '' },
  text: { type: String, default: '' },
  desc: { type: String, default: '' },
  sample: { type: String, default: '' }
})
</script>

<style lang="scss" scoped>
.demo-hint {
  background: linear-gradient(90deg, #fff7e6 0%, #fff1d6 100%);
  border-left: 3px solid #f59e0b;
  padding: 8px 14px;
  margin-bottom: 16px;
  font-size: 13px;
  color: #92400e;
  border-radius: 4px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.br-code {
  font-weight: 600;
  color: #b45309;
  background: rgba(180, 83, 9, 0.1);
  padding: 1px 8px;
  border-radius: 3px;
  font-size: 11px;
  white-space: nowrap;
}

.hint-text {
  flex: 1;
}

.sample-tag {
  background: #dc2626;
  color: #fff;
  padding: 1px 8px;
  border-radius: 3px;
  font-size: 11px;
  font-weight: 600;
  white-space: nowrap;
}
</style>
