<!-- 四图一表 · 空状态（迁移自 mvp/web/src/components/EmptyState.vue） -->
<template>
  <div class="mju-empty-state">
    <el-icon :size="48" color="#9CA3AF"><DocumentRemove /></el-icon>
    <div class="empty-text">{{ text }}</div>
    <div v-if="sub" class="empty-sub">{{ sub }}</div>
    <!-- 可选操作区：空状态往往需要给一条出路（如「创建并进入填报」），
         不给 slot 时与原来完全一致，不影响既有调用方。 -->
    <div v-if="$slots.default" class="empty-action">
      <slot />
    </div>
  </div>
</template>

<script setup>
import { DocumentRemove } from '@element-plus/icons-vue'

defineProps({
  text: { type: String, default: '暂无数据' },
  sub: { type: String, default: '' }
})
</script>

<style lang="scss" scoped>
.mju-empty-state {
  padding: 40px 20px;
  text-align: center;
  color: var(--mju-text-secondary, #6b7280);
}

.empty-text {
  font-size: 14px;
  margin-top: 12px;
}

.empty-sub {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
  margin-top: 4px;
}

.empty-action {
  margin-top: 16px;
}
</style>
