<!--
  导入失败行（A 线 模块 03 · T03-2 差异报告明细 · BR-DQ-02）
  数据源：/sztb/imp/errorRow/list（只读）
  说明：每条没通过校验的行及其命中规则、错误说明、原始内容。
        这些行**不在** imp_row_data 里 —— 这正是「校验失败行不出库」的含义，
        也是需求 3.10.3 验收标准「差异报告列明」的落点。
        ticket_id 为空表示该失败行还没派脏数据工单（BR-DQ-03）。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">导入失败行</h2>
      </div>
      <p class="mju-head-sub">
        差异报告明细 · 共 {{ total }} 行未通过校验 · 失败行不入库，需驳回原批次后重传
      </p>
    </div>

    <data-fallback-alert
      :show="degraded"
      title="失败行接口未返回数据"
    />

    <!-- 查询条 -->
    <el-form :model="query" inline class="page-card filter-card">
      <!-- ★ 2026-11-01：原「导入批次ID」精确输入框 → 批次下拉。
           9004 / 9005 / 9006 这种是 imp_batch 的内部自增主键，用户根本记不住
           （甲方原话：「不要显示导入批次的id要显示具体名字」）。下拉的值仍是 importId，
           传给后端的参数口径完全不变（ImpErrorRowQuery.importId 精确匹配）。 -->
      <el-form-item label="导入批次">
        <el-select
          v-model="query.importId"
          placeholder="全部"
          clearable
          filterable
          :loading="batchLoading"
          style="width: 380px"
        >
          <el-option
            v-for="b in batchOptions"
            :key="b.importId"
            :label="batchOptionLabel(b)"
            :value="b.importId"
          />
          <template #empty>
            <div class="batch-empty">暂无导入批次可选</div>
          </template>
        </el-select>
      </el-form-item>
      <el-form-item label="命中规则">
        <el-select v-model="query.ruleCode" placeholder="全部" clearable style="width: 170px">
          <el-option v-for="d in eval_dq_rule" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="源文件行号">
        <el-input-number
          v-model="query.sourceRowNo"
          :min="1"
          :controls="false"
          placeholder="精确"
          style="width: 120px"
        />
      </el-form-item>
      <el-form-item label="派单状态">
        <el-select v-model="query.ticketPendingFlag" placeholder="全部" clearable style="width: 150px">
          <el-option label="尚未派单" value="1" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 列表 -->
    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Warning /></el-icon></span>
        <span class="card-title">失败行明细</span>
        <div class="card-head-extra">
        </div>
      </div>

      <div class="toolbar">
        <el-button plain @click="load">刷新</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe style="width: 100%">
        <!-- ★ 2026-11-01：不再直接渲染 importId（9004/9005/9006 这种主键没人看得懂）。
             主行放源文件名，副行放「数据类型 + 上传时间」—— 同一份 xlsx 会被反复重传
             （库里的 9004/9005/9006 就是同一个「专业指标数据-2026.xlsx」），
             文件名本身区分不开，必须靠时间。importId 挪到悬停提示里备查。 -->
        <el-table-column label="序号" type="index" :index="seqIndex(query)" align="center" width="70" />
        <el-table-column label="导入批次" min-width="280">
          <template #default="{ row }">
            <div class="batch-cell" :title="batchTip(row.importId)">
              <span class="batch-file">{{ batchFile(row.importId) }}</span>
              <span v-if="batchMeta(row.importId)" class="batch-meta">{{ batchMeta(row.importId) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="源文件行号" width="110" align="center">
          <template #default="{ row }">{{ row.sourceRowNo ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="命中规则" width="160" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_dq_rule" :value="row.ruleCode" />
          </template>
        </el-table-column>
        <el-table-column label="错误说明" min-width="320" :show-overflow-tooltip="true">
          <template #default="{ row }">
            <span class="err-msg">{{ row.errorMsg || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="原始行内容" width="130" align="center">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="showRaw(row)">查看</el-button>
          </template>
        </el-table-column>
        <el-table-column label="脏数据工单" width="130" align="center">
          <template #default="{ row }">
            <span v-if="row.ticketId" class="ticket-id">#{{ row.ticketId }}</span>
            <el-tag v-else type="info" size="small">未派单</el-tag>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无失败行" />
        </template>
      </el-table>

      <pagination
        v-show="total > 0"
        v-model:page="query.pageNum"
        v-model:limit="query.pageSize"
        :total="total"
        @pagination="load"
      />
    </div>

    <!-- 原始行内容 -->
    <el-dialog v-model="rawVisible" title="原始行内容" width="680px" append-to-body>
      <el-descriptions :column="2" border size="small" style="margin-bottom: 12px">
        <el-descriptions-item label="源文件行号">
          {{ rawRow?.sourceRowNo ?? '—' }}
        </el-descriptions-item>
        <el-descriptions-item label="命中规则">
          <dict-tag :options="eval_dq_rule" :value="rawRow?.ruleCode" />
        </el-descriptions-item>
        <el-descriptions-item label="错误说明" :span="2">
          {{ rawRow?.errorMsg || '—' }}
        </el-descriptions-item>
      </el-descriptions>
      <pre class="raw-json">{{ rawText }}</pre>
      <template #footer>
        <el-button @click="rawVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ImpErrorRow">
import { computed, getCurrentInstance, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Warning } from '@element-plus/icons-vue'

import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useSztbDict } from '@/utils/sztbDict'
import { formatDateTime } from '@/utils/mju'
import { listImpErrorRow } from '@/api/sztb/imp/impErrorRow'
import { listImpBatch } from '@/api/sztb/imp/impBatch'

const route = useRoute()
const { proxy } = getCurrentInstance()

const dicts = useSztbDict('eval_dq_rule', 'eval_imp_data_type', 'eval_imp_status')
const eval_dq_rule = dicts.eval_dq_rule

const loading = ref(false)
const degraded = ref(false)
const rows = ref([])
const total = ref(0)

/* ---------- 导入批次名称映射（本页没名字段，只能靠清单自建） ---------- */
const batchLoading = ref(false)
const batchOptions = ref([])

const batchMap = computed(() => {
  const map = new Map()
  batchOptions.value.forEach((b) => {
    if (b && b.importId != null) map.set(String(b.importId), b)
  })
  return map
})

const query = reactive({
  importId: null,
  ruleCode: '',
  sourceRowNo: null,
  ticketPendingFlag: '',
  pageNum: 1,
  pageSize: 10
})

async function load() {
  loading.value = true
  try {
    const res = await listImpErrorRow(query)
    rows.value = res.rows || []
    total.value = res.total || 0
    degraded.value = false
  } catch (e) {
    rows.value = []
    total.value = 0
    degraded.value = true
  } finally {
    loading.value = false
  }
}

function handleQuery() {
  query.pageNum = 1
  load()
}

function resetQuery() {
  query.importId = null
  query.ruleCode = ''
  query.sourceRowNo = null
  query.ticketPendingFlag = ''
  handleQuery()
}

/** 支持从「数据导入」页带 importId 跳入（query 里是字符串，需转数值） */
function applyRouteQuery() {
  const importId = route.query.importId
  if (importId) {
    const n = Number(importId)
    if (!Number.isNaN(n)) query.importId = n
  }
}

/* ---------- 批次名：取数 + 展示 ---------- */

/**
 * 拉批次清单建 id → 批次 的映射。
 *
 * 【为什么要这一步】`ImpErrorRowVo` 只有 importId，后端不下发批次名（file_name /
 *   data_type / upload_time 都在 imp_batch 上）。也不能逐行调 `GET /imp/import/{id}`
 *   补名：那需要 `sztb:imp:query`（学院管理员/专业负责人未必有），还是 N+1 请求。
 *   所以一次性拉清单，本地建 Map。
 *
 * ★ `yearId: null` 必须**显式传**：`listImpBatch` 声明了 `yearScope: true`，不传会被
 *   请求拦截器注入「顶部学年切换器」当前学年 —— 失败行是跨学年的历史明细，一收窄就
 *   会出现「有失败行、却查不到批次名」。传 null 时 tansParams 不拼进 URL，后端
 *   `yearId != null` 条件不成立 = 全部学年。
 *
 * ⚠ 权限依赖 `sztb:imp:list`（能进本页的角色都持有）；取不到时**不阻断主表**，
 *   列里落到「批次信息未加载」，其余列照常可看可筛。
 */
async function loadBatches() {
  batchLoading.value = true
  try {
    const res = await listImpBatch({ yearId: null, pageNum: 1, pageSize: 500 })
    batchOptions.value = res.rows || []
  } catch (e) {
    batchOptions.value = []
  } finally {
    batchLoading.value = false
  }
}

/** 字典取值 → 中文。兼容「模板传参被自动解包成数组」与「脚本里传进 ref」两种形态 */
function dictLabel(refObj, code) {
  if (code == null || code === '') return '—'
  const list = Array.isArray(refObj) ? refObj : (refObj && refObj.value) || []
  const hit = list.find((d) => String(d.value) === String(code))
  return hit ? hit.label : String(code)
}

/** 只取「MM-DD HH:mm」：副行的时间只用来区分同源文件的多次上传，不需要秒 */
function shortTime(value) {
  const s = formatDateTime(value)
  return s && s !== '-' ? s.slice(5, 16) : '—'
}

function batchOf(importId) {
  if (importId == null) return null
  return batchMap.value.get(String(importId)) || null
}

/** 主行文案：源文件名（后端 imp_batch.file_name 从附件台账带出） */
function batchFile(importId) {
  const b = batchOf(importId)
  if (!b) return '批次信息未加载'
  return b.fileName || '未命名源文件'
}

/** 副行文案：数据类型 + 上传时间 */
function batchMeta(importId) {
  const b = batchOf(importId)
  if (!b) return ''
  return `${dictLabel(dicts.eval_imp_data_type, b.dataType)} · 上传 ${shortTime(b.uploadTime)}`
}

/** 悬停提示：把被藏起来的 importId 和批次状态一并给出，方便与后端日志对账 */
function batchTip(importId) {
  const b = batchOf(importId)
  if (!b) return ''
  return [
    `批次 #${importId}`,
    dictLabel(dicts.eval_imp_data_type, b.dataType),
    b.fileName || '未命名源文件',
    `上传 ${formatDateTime(b.uploadTime)}`,
    dictLabel(dicts.eval_imp_status, b.status)
  ].join(' · ')
}

/** 下拉项文案：与列表列同口径，另外带上文件名便于搜索（filterable 按 label 匹配） */
function batchOptionLabel(b) {
  if (!b) return ''
  return `${batchFile(b.importId)} · ${dictLabel(dicts.eval_imp_data_type, b.dataType)} · ${shortTime(b.uploadTime)}`
}

const rawVisible = ref(false)
const rawRow = ref(null)
const rawText = ref('')

function showRaw(row) {
  rawRow.value = row
  const json = row?.rawJson
  if (!json) {
    rawText.value = '（无原始内容）'
  } else {
    try {
      rawText.value = JSON.stringify(JSON.parse(json), null, 2)
    } catch (e) {
      rawText.value = json
    }
  }
  rawVisible.value = true
}

applyRouteQuery()
loadBatches()
load()
</script>

<style lang="scss" scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.toolbar-note {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
}

.err-msg {
  color: #b45309;
}

/* 导入批次列：主行文件名 + 副行（类型·时间）两段式 */
.batch-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
  line-height: 1.45;
}

.batch-file {
  color: var(--mju-text, #1f2937);
  font-size: 13px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.batch-meta {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
}

/* 批次下拉无候选时的占位 */
.batch-empty {
  padding: 8px 0;
  font-size: 12px;
  text-align: center;
  color: var(--mju-text-muted, #9ca3af);
}

.ticket-id {
  font-weight: 600;
  color: var(--mju-primary, #0a57f0);
}

.raw-json {
  margin: 0;
  padding: 12px;
  max-height: 420px;
  overflow: auto;
  background: #f7f9fc;
  border-radius: 8px;
  font-size: 12px;
  line-height: 1.7;
  color: #1f2937;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
