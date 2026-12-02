
<template>
  <div v-if="show" class="dfa-wrap">
    <el-alert
      :type="type"
      show-icon
      :closable="false"
      :title="title"
      :description="description"
    />
    <div v-if="$slots.default" class="dfa-actions">
      <slot />
    </div>
  </div>
</template>

<script setup>
defineProps({
  show: { type: Boolean, default: false },
  type: { type: String, default: 'warning' },
  title: { type: String, default: '本页暂无数据' },
  description: {
    type: String,
    default: ''
  }
})
</script>

<style lang="scss" scoped>

.dfa-wrap {
  margin-bottom: 12px;
}

.dfa-actions {
  margin-top: 8px;
  display: flex;
  gap: 8px;
}
</style>
