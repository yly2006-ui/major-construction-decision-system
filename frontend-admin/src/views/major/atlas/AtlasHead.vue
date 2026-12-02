<!--
  图谱填报页头（产业图 / 岗位图共用）

  两张图的页头完全同构：标题 + 动作 + 一行元信息（批次 / 专业 / 保存状态）。
  抽成组件是为了两个页面不各写一份 —— 之前两份是复制粘贴的，改一处必漏一处。

  ★ 不再放面包屑（2026-11-02 甲方要求去掉）：左侧菜单已能看清位置，
    多一行「专业台账 / 产业图谱填报」只是把标题往下压。

  ★ 「清空 / 保存」不在这里：它们被移到**表格底部**（AtlasBoard 的 `#foot-actions` 插槽），
    填到最后一个格子时不用再滚回顶部。
  ★ 「载入示例」已下线（2026-11-02 甲方要求去掉）：示例数据是演示用的，
    真实填报页里放一个「一键灌样例」容易被误点覆盖已填内容。
  ★ 「专业名称」不再是输入框：它由册子决定（`eval_submission` 的 major），
    填了也不落库，做成可编辑只会让人以为改了能存。
  ★ 批次下拉只在**能列出多个册子**时出现；只有一份时直接显示批次名，少一个多余的控件。
-->
<template>
  <div class="mju-page-head">
    <div class="mju-head-row">
      <h2 class="mju-head-title">{{ title }}</h2>
      <div class="head-actions">
        <!-- 下一步入口：产业图 → 岗位图（连续动作），岗位图 → 能力表（填完这条链的下一站）。
             缺这个入口就只能回工作台绕一圈 -->
        <el-button v-if="altLabel" size="small" link type="primary" @click="emit('goto-alt')">
          {{ altLabel }} →
        </el-button>
      </div>
    </div>

    <p class="mju-head-sub">{{ subtitle }}</p>
  </div>

  <!-- 只读原因：一句到底，不让人猜「为什么不能填」 -->
  <el-alert
    v-if="hasSubmission && !editable && readonlyReason"
    type="warning"
    :closable="false"
    show-icon
    class="atlas-alert"
  >
    <template #title>{{ readonlyReason }}</template>
    <template v-if="conflict" #default>
      <el-button link type="primary" @click="emit('reload')">立即重新加载</el-button>
    </template>
  </el-alert>

  <!-- 批次 / 专业 / 保存状态 -->
  <div v-if="hasSubmission" class="atlas-meta">
    <div class="meta-item">
      <span class="meta-label">填报批次</span>
      <el-select
        v-if="submissions.length > 1"
        :model-value="submissionId"
        size="small"
        class="batch-select"
        placeholder="选择批次"
        @change="emit('switch', $event)"
      >
        <el-option
          v-for="s in submissions"
          :key="s.submissionId"
          :label="optionLabel(s)"
          :value="s.submissionId"
        />
      </el-select>
      <span v-else class="meta-text">{{ batchName || (submissionId ? '册子 #' + submissionId : '—') }}</span>
    </div>

    <div class="meta-item">
      <span class="meta-label">专业名称</span>
      <span class="meta-text">{{ majorName || '—' }}</span>
    </div>

    <div class="meta-item" v-if="statusLabel">
      <span class="meta-label">册子状态</span>
      <el-tag size="small" :type="editable ? 'success' : 'info'">{{ statusLabel }}</el-tag>
    </div>

    <div class="meta-status" :class="'st-' + saveState">
      <span class="dot"></span>{{ saveStateText }}
    </div>
  </div>
</template>

<script setup>
defineProps({
  /** 页面标题 */
  title: { type: String, required: true },
  /** 标题下方一行说明 */
  subtitle: { type: String, default: '' },
  /** 可选册子列表（多份时出下拉） */
  submissions: { type: Array, default: () => [] },
  /** 当前册子ID */
  submissionId: { type: Number, default: null },
  /** 专业名称（来自册子，只读） */
  majorName: { type: String, default: '' },
  /** 批次名称 */
  batchName: { type: String, default: '' },
  /** 册子状态中文 */
  statusLabel: { type: String, default: '' },
  /** 是否可编辑（无保存权限 / 册子已锁定 / 版本冲突时为 false） */
  editable: { type: Boolean, default: false },
  /** 不可编辑的原因文案 */
  readonlyReason: { type: String, default: '' },
  /** 保存状态：idle | dirty | saving | saved | error | conflict */
  saveState: { type: String, default: 'idle' },
  /** 保存状态文案 */
  saveStateText: { type: String, default: '' },
  /** 是否发生版本冲突 */
  conflict: { type: Boolean, default: false },
  /** 是否已定位到册子（没有则不显示元信息行） */
  hasSubmission: { type: Boolean, default: false },
  /** 下一步入口文案（产业图给「岗位图谱填报」，岗位图给「前往能力表」）；留空则不显示该按钮 */
  altLabel: { type: String, default: '' }
})

const emit = defineEmits(['switch', 'reload', 'goto-alt'])

/** 下拉项文案与页面其它地方保持同一口径（批次 · 学年（状态）） */
function optionLabel(s) {
  const name = s.batchName || (s.batchId ? `批次 #${s.batchId}` : `册子 #${s.submissionId}`)
  const year = s.yearName ? ` · ${s.yearName}` : ''
  const label = s.statusLabel || STATUS_LABEL[s.status] || ''
  return label ? `${name}${year}（${label}）` : `${name}${year}`
}

/** 服务端没给 statusLabel 时的兜底（字典 eval_submission_status） */
const STATUS_LABEL = {
  draft: '草稿',
  submitted: '已提交',
  college_audit: '学院审核中',
  rejected: '已驳回',
  locked: '已锁定',
  snapshot: '已快照'
}
</script>
