<!--
  产业图谱填报（表格模式）

  表格：产业链 → 典型企业 → 核心岗位 → 典型工作任务 → 知识模块 → 技能模块 → 核心课程（7 列）
  ★ 与「岗位图谱填报」是两个**独立页面**（各自一条路由、各自一份数据），
    共用 AtlasHead / AtlasBoard 与 useAtlasBoard。
  ★★ 数据存后端 `fill_chart_sheet`（一册子一张表，JSON 整表覆盖 + 乐观锁），
    读写接口见 api/sztb/fill/chartSheet.js。进入页面前必须能定位到册子
    （URL `?submissionId=`，或 `?majorId=` 推最近一份），否则进空态引导。
-->
<template>
  <div class="app-container atlas-page" v-loading="loading">
    <AtlasHead
      title="产业图谱填报"
      :submissions="submissions"
      :submission-id="submissionId"
      :major-name="majorName"
      :batch-name="batchName"
      :status-label="statusLabel"
      :editable="editable"
      :readonly-reason="readonlyReason"
      :save-state="saveState"
      :save-state-text="saveStateText"
      :conflict="conflict"
      :has-submission="!noContext && !loadError"
      alt-label="岗位图谱填报"
      @switch="switchSubmission"
      @goto-alt="goAlt"
      @reload="reload"
    />

    <!-- 定位不到册子：不画空表，直接给出口 -->
    <div v-if="noContext" class="atlas-empty">
      <el-empty description="没有定位到要填报的册子">
        <p class="empty-tip">
          图谱内容按「批次 × 专业」的填报册子存放，所以进页面前要先确定是哪一份册子。
          可以从「专业画像 → 产业图」或「专业填报工作台」进入。
        </p>
        <el-button type="primary" @click="$router.push('/prof/my-major')">去专业填报工作台</el-button>
      </el-empty>
    </div>

    <el-alert v-else-if="loadError" type="error" :closable="false" show-icon class="atlas-alert">
      <template #title>加载失败：{{ loadError }}</template>
      <template #default>
        <el-button link type="primary" @click="reload">重试</el-button>
      </template>
    </el-alert>

    <template v-else>
      <!-- 图谱横幅（对齐甲方样例的标题条） -->
      <div class="atlas-banner">{{ majorName || '未填写专业名称' }}：专业和产业映射图</div>

      <AtlasBoard
        :cols="cols"
        :heads="heads"
        :rows="rows"
        :readonly="!editable"
        board-class="industry-board"
        foot-text="新增一条产业链"
        evidence-key="companies"
        @add-row="addRow"
        @remove-row="removeRow"
        @add-item="addItem"
        @remove-item="removeItem"
        @evidence="openEvidence"
      >
        <template #first="{ row, readonly }">
          <!-- ★ 用 autosize 的 textarea 而不是单行 input：首列只有 ~130px 宽，
               单行输入会把「集成电路设计与制造装备」这类长产业链名截在框外
               （2026-11-11 测试记录第 1 条）。textarea 自动换行，填的名字始终看得全；
               `@keydown.enter.prevent` 吃掉回车，避免在名称里塞进换行符。 -->
          <el-input
            v-model="row.chain"
            type="textarea"
            :autosize="{ minRows: 1, maxRows: 4 }"
            resize="none"
            size="small"
            class="chain-input"
            placeholder="产业链名称"
            :readonly="readonly"
            @keydown.enter.prevent
          />
        </template>

        <!-- 动作条跟着表格走：填到最后一格时按钮就在手边 -->
        <template #foot-actions>
          <span class="foot-state" :class="'st-' + saveState">{{ saveStateText }}</span>
          <!-- ★ 2026-11-11 测试记录第 2 条：清空与保存原来紧挨着、长得也一样（都是小实心按钮），
               极易点错。现在清空改成浅色的危险按钮并与保存拉开距离，误点后 15 秒内还能撤销。 -->
          <el-button
            v-if="canUndoClear"
            size="small"
            link
            type="primary"
            class="btn-undo"
            @click="undoClear"
          >
            撤销清空
          </el-button>
          <el-button size="small" plain type="danger" class="btn-clear" :disabled="!editable" @click="clearAll">
            清空
          </el-button>
          <el-button
            size="small"
            type="primary"
            :icon="Check"
            class="btn-save"
            :disabled="!editable"
            :loading="saveState === 'saving'"
            @click="saveNow"
          >
            保存
          </el-button>
        </template>
      </AtlasBoard>

      <p class="atlas-tail">
        提示：典型企业、核心岗位等一格可填多条；需要分组时，直接把分组名写在条目里即可
        （如 <code>核心零部件：控制器</code>、<code>（基础课程）机械设计基础</code>）。
        点企业后面的回形针可上传该企业的佐证文件（PDF / 图片 / Excel）。
      </p>
    </template>

    <!-- 企业佐证：点企业条目右侧回形针打开；附件随表格一起保存 -->
    <AtlasEvidenceDialog v-model="evOpen" :item="evItem" type="industry" :editable="editable" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Check } from '@element-plus/icons-vue'

import AtlasBoard from './atlas/AtlasBoard.vue'
import AtlasEvidenceDialog from './atlas/AtlasEvidenceDialog.vue'
import AtlasHead from './atlas/AtlasHead.vue'
import { atlasLocation } from './atlas/atlasRoute'
import { useAtlasBoard } from './atlas/useAtlasBoard'

const router = useRouter()

const {
  cols,
  heads,
  loading,
  loadError,
  noContext,
  editable,
  readonlyReason,
  conflict,
  submissionId,
  submission,
  submissions,
  majorName,
  batchName,
  statusLabel,
  rows,
  saveState,
  saveStateText,
  addRow,
  removeRow,
  addItem,
  removeItem,
  clearAll,
  canUndoClear,
  undoClear,
  saveNow,
  reload,
  switchSubmission
} = useAtlasBoard('industry')

/**
 * 企业佐证弹窗
 *
 * 只传条目对象本身：附件列表就在 `item.files` 上，弹窗里改完直接生效，
 * 页面 `rows` 的深层 watch 会把它标成「有改动，未保存」。
 */
const evOpen = ref(false)
const evItem = ref(null)

function openEvidence(row, colKey, item) {
  evItem.value = item
  evOpen.value = true
}

/**
 * 切到岗位图
 *
 * ★ 把当前册子一起带过去（`submissionId` + `majorId`）：
 *   岗位图若拿不到册子会自己按「该专业最近一份」重挑，多批次时经常挑错那一份。
 */
function goAlt() {
  router.push(atlasLocation('post', { submissionId: submissionId.value, majorId: submission.value?.majorId }))
}
</script>
