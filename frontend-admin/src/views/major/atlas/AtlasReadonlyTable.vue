<!--
  只读图谱表格（专家评审 / 四图浏览共用）

  数据来源：后端 chartSheets 块里的 payloadJson（与填报端同一份结构），
  用 atlasPayload.fromPayload 还原成行，再交给 AtlasBoard 的只读模式渲染。
  ★ 不复制一套表格布局：填报端、专家端、浏览端共用同一个 AtlasBoard，
    列宽、表头、单元格换行规则才不会三处漂移。
-->
<template>
  <div class="atlas-readonly">
    <AtlasBoard
      v-if="rows.length"
      :cols="cols"
      :heads="heads"
      :rows="rows"
      :first-class-of="firstClassOf"
      :row-class-of="rowClassOf"
      :board-class="boardClass"
      :evidence-key="'companies'"
      readonly
      @evidence="openEvidence"
    >
      <template #first="{ row }">
        <div class="ro-stack">
          <span class="ro-first">{{ firstText(row) }}</span>
          <span v-for="(txt, i) in chainTexts(row)" :key="i" class="ro-chain">{{ txt }}</span>
        </div>
      </template>
    </AtlasBoard>
    <EmptyState v-else :text="emptyText" :sub="emptySub" />

    <AtlasEvidenceDialog
      v-model="evidenceOpen"
      :item="evidenceItem"
      :type="type"
      :editable="false"
    />
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import AtlasBoard from './AtlasBoard.vue'
import AtlasEvidenceDialog from './AtlasEvidenceDialog.vue'
import EmptyState from '@/components/Mju/EmptyState.vue'
import { fromPayload } from './atlasPayload'
import { STAGES, colsOf, headsOf, padPostStages } from './atlasSchema'

const props = defineProps({
  /** industry / post */
  type: { type: String, required: true },
  /** 后端 chartSheets[type].payloadJson */
  payloadJson: { type: String, default: '' },
  emptyText: { type: String, default: '暂无填报内容' },
  emptySub: { type: String, default: '' }
})

/**
 * 只读行
 *
 * ★ 岗位图必须补到「上游 / 中游 / 下游」三段（2026-11-08 甲方反馈「中游下游整行消失」）：
 *   保存时空行**不入 payload**（见 atlasPayload#toPayload 的长注释：空行会让后端
 *   把这张图误判成已填完），所以只填了上游的册子，只读端就只能读到一行 ——
 *   看起来像另外两段被删了。填报端一直走 padPostStages，只读端漏了这一步。
 *   补齐只发生在展示层，不写库、不影响 row_count。
 */
const rows = computed(() => {
  const list = fromPayload(props.payloadJson, props.type) || []
  return props.type === 'post' ? padPostStages(list) : list
})
const cols = computed(() => colsOf(props.type))
const heads = computed(() => headsOf(props.type))
const boardClass = computed(() => (props.type === 'industry' ? 'industry-board' : 'post-board'))

const evidenceOpen = ref(false)
const evidenceItem = ref(null)

/** 岗位图首列按链段着色，产业图不染色 */
function firstClassOf(row) {
  if (props.type !== 'post') return ''
  const stage = STAGES.some((o) => o.value === row?.stage) ? row.stage : ''
  return stage ? `stage-${stage}` : 'stage-none'
}

/** 行级链段 class：第二列（典型企业）要跟着链段同一套底色 */
function rowClassOf(row) {
  if (props.type !== 'post') return ''
  const stage = STAGES.some((o) => o.value === row?.stage) ? row.stage : ''
  return stage ? `row-stage-${stage}` : 'row-stage-none'
}

function firstText(row) {
  if (props.type === 'industry') return row?.chain || '—'
  const stage = STAGES.find((o) => o.value === row?.stage)
  return stage ? stage.label : '未配置分段'
}

/**
 * 岗位图首列第二行起：一个链段可以挂多条产业链（甲方样例里是「上游 · 核心零部件 / 上游 · 设备」这种）。
 * 空白的条目直接跳过，避免回显出一行占位；
 * 兼容老的单值 `chain` 字符串（历史册子的 payload 里只有它）。
 */
function chainTexts(row) {
  if (props.type !== 'post') return []
  const list = Array.isArray(row?.chains) ? row.chains : []
  const texts = list.map((it) => (typeof it === 'string' ? it : it?.text) || '')
  if (!texts.length && row?.chain) texts.push(row.chain)
  return texts.map((t) => String(t).trim()).filter(Boolean)
}

function openEvidence(row, colKey, item) {
  evidenceItem.value = item
  evidenceOpen.value = true
}
</script>

<style scoped>
/* 首列两行：链段 / 产业链名，纵向排 */
.ro-stack {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  min-width: 0;
}

.ro-first {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  word-break: break-all;
}

/* 岗位图首列第二行：产业链名称（样例里「上游 · 核心零部件」的那个名字） */
.ro-chain {
  font-size: 12px;
  font-weight: 500;
  color: #4a5a6a;
  word-break: break-all;
}
</style>
