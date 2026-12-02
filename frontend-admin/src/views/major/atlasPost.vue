<!--
  岗位图谱填报（表格模式）

  表格：产业链（上游/中游/下游）→ 典型企业 → 岗位链 → 典型项目 → 技术能力链 → 课程链（6 列）
  ★ 与「产业图谱填报」是两个**独立页面**（各自一条路由、各自一份数据），
    共用 AtlasHead / AtlasBoard 与 useAtlasBoard。
  ★★ 数据存后端 `fill_chart_sheet`（一册子一张表，JSON 整表覆盖 + 乐观锁），
    读写接口见 api/sztb/fill/chartSheet.js。进入页面前必须能定位到册子
    （URL `?submissionId=`，或 `?majorId=` 推最近一份），否则进空态引导。
-->
<template>
  <div class="app-container atlas-page" v-loading="loading">
    <AtlasHead
      title="岗位图谱填报"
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
      alt-label="前往能力表"
      @switch="switchSubmission"
      @goto-alt="goCapability"
      @reload="reload"
    />

    <!-- 定位不到册子：不画空表，直接给出口 -->
    <div v-if="noContext" class="atlas-empty">
      <el-empty description="没有定位到要填报的册子">
        <p class="empty-tip">
          图谱内容按「批次 × 专业」的填报册子存放，所以进页面前要先确定是哪一份册子。
          可以从「专业画像 → 岗位图」或「专业填报工作台」进入。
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
      <div class="atlas-banner">{{ majorName || '未填写专业名称' }}：岗位和技术能力映射图</div>

      <AtlasBoard
        :cols="cols"
        :heads="heads"
        :rows="rows"
        :readonly="!editable"
        :first-class-of="firstClassOf"
        board-class="post-board"
        foot-text="新增一个链段"
        :add-disabled="!canAddRow"
        :row-removable="false"
        evidence-key="companies"
        @add-row="addRow"
        @add-item="addItem"
        @remove-item="removeItem"
        @evidence="openEvidence"
      >
        <template #first="{ row, readonly }">
          <!-- 链段是固定的：行序 = 上 / 中 / 下游，既不能改也不能删（删了就等于少一段） -->
          <div class="first-stack">
            <span class="stage-fixed">{{ stageLabelOf(row.stage) }}</span>
            <!-- 产业链名称跟着链段一起填，且**一条链段可以挂多条**（上游：核心零部件 / 原材料） -->
            <div v-for="(it, ii) in row.chains" :key="it.id" class="chain-line">
              <el-input
                v-model="it.text"
                type="textarea"
                :autosize="{ minRows: 1, maxRows: 3 }"
                resize="none"
                size="small"
                class="chain-input"
                placeholder="产业链名称"
                :readonly="readonly"
                @keydown.enter.prevent
              />
              <el-button
                v-if="!readonly && row.chains.length > 1"
                link
                class="chain-del"
                :icon="Close"
                title="删除这条产业链"
                @click="removeChain(row, ii)"
              />
            </div>
            <el-button v-if="!readonly" link class="chain-add" :icon="Plus" @click="addChain(row)">
              新增
            </el-button>
          </div>
        </template>

        <!-- 动作条跟着表格走：填到最后一格时按钮就在手边 -->
        <template #foot-actions>
          <span class="foot-state" :class="'st-' + saveState">{{ saveStateText }}</span>
          <!-- ★ 2026-11-11 测试记录第 2 条：清空与保存原来是并排的两颗小按钮，容易点错。
               清空改浅色危险样式并拉开距离；误点后 15 秒内可撤销。 -->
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
    </template>

    <!-- 企业佐证：点企业条目右侧回形针打开；附件随表格一起保存 -->
    <AtlasEvidenceDialog v-model="evOpen" :item="evItem" type="post" :editable="editable" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Check, Close, Plus } from '@element-plus/icons-vue'

import AtlasBoard from './atlas/AtlasBoard.vue'
import AtlasEvidenceDialog from './atlas/AtlasEvidenceDialog.vue'
import AtlasHead from './atlas/AtlasHead.vue'
import { STAGES, makeItem } from './atlas/atlasSchema'
import { useAtlasBoard } from './atlas/useAtlasBoard'

const route = useRoute()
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
  canAddRow,
  saveState,
  saveStateText,
  addRow,
  addItem,
  removeItem,
  clearAll,
  canUndoClear,
  undoClear,
  saveNow,
  reload,
  switchSubmission
} = useAtlasBoard('post')

/** 首列按链段着色，与四图一表只读页保持一致 */
function firstClassOf(row) {
  return 'stage-' + (row.stage || 'none')
}

/** 链段固定显示中文（上游 / 中游 / 下游），不再做成下拉 */
function stageLabelOf(value) {
  return STAGES.find((o) => o.value === value)?.label || '—'
}

/** 一个链段下可以挂多条产业链（上游：核心零部件、原材料…） */
function addChain(row) {
  if (!Array.isArray(row.chains)) row.chains = []
  row.chains.push(makeItem())
}

/** 至少留一条空的，否则整格只剩「新增」，看着像坏了 */
function removeChain(row, index) {
  if (!Array.isArray(row.chains) || row.chains.length <= 1) return
  row.chains.splice(index, 1)
}

/** 企业佐证弹窗：附件挂在条目 `item.files` 上，改动由 rows 的深层 watch 标为未保存 */
const evOpen = ref(false)
const evItem = ref(null)

function openEvidence(row, colKey, item) {
  evItem.value = item
  evOpen.value = true
}

/**
 * 去「能力表」填报页（四图一表的下一步：产业图 → 岗位图 → 能力表 → 提交预检）
 *
 * ★ 入口从原来的「产业图谱填报」改成「前往能力表」（2026-11-05 甲方要求）：
 *   岗位图是这张表填完后的下一站，比回跳产业图更顺手。
 * ★ `majorId` 为空时**必须**走无参 Legacy 路由 —— 拼 `/profile//capability`
 *   会被 `:majorId` 判成空段而落 catch-all 404（同 post.vue#goCapability）。
 * ★ 顺手带上 `submissionId`：能力表页认这个参数（`route.query.submissionId`，
 *   见 capability.vue#init），不带的话它会按「服务端 current → 本学年批次号最大」
 *   自己重挑一份，多批次时很容易跳到不是当前正在填的那份。
 */
function goCapability() {
  // 册子详情拿不到时（校领导没有 sztb:submission:query，submission 会降级为 null）
  // 退到地址栏的 majorId —— 这是进来时唯一可靠的上下文，别因此掉到无参页
  const mid = submission.value?.majorId || Number(route.query.majorId) || ''
  const sid = submissionId.value
  const query = sid ? { submissionId: sid } : {}
  router.push(mid ? { path: `/profile/${mid}/capability`, query } : { path: '/profile/capability', query })
}
</script>
