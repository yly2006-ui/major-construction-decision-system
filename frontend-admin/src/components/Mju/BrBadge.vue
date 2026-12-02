<!-- 四图一表 · 业务规则标记（迁移自 mvp/web/src/components/BrBadge.vue）
     icon-only 用于卡片标题右侧：只留提示图标，鼠标悬浮显示规则编号与说明（设计稿样式）。 -->
<template>
  <el-tooltip :content="desc" placement="top">
    <span class="br-badge" :class="[size, { 'is-icon-only': iconOnly }]">
      <el-icon><InfoFilled /></el-icon>
      <template v-if="!iconOnly">{{ code }}</template>
    </span>
  </el-tooltip>
</template>

<script setup>
import { InfoFilled } from '@element-plus/icons-vue'
import { brDesc } from '@/utils/mju'

const props = defineProps({
  code: {
    type: String,
    required: true
  },
  size: {
    type: String,
    default: ''
  },
  iconOnly: {
    type: Boolean,
    default: false
  }
})

const desc = computed(() => brDesc(props.code))
</script>

<style lang="scss" scoped>
.br-badge {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  background: rgba(43, 91, 255, 0.08);
  color: #2b5bff;
  border: 1px solid rgba(43, 91, 255, 0.2);
  padding: 1px 8px;
  border-radius: 3px;
  font-size: 11px;
  cursor: help;
  font-weight: 400;
  white-space: nowrap;

  &.small {
    font-size: 10px;
    padding: 0 6px;
  }

  &.is-icon-only {
    width: 16px;
    height: 16px;
    padding: 0;
    border-radius: 50%;
    justify-content: center;
    font-size: 11px;
  }
}
</style>
