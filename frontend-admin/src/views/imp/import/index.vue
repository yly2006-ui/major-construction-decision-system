<!--
  数据导入（A 线 模块 03 · T03-1/T03-2/T03-3 · BR-DQ-01/BR-DQ-02）
  数据源：/sztb/imp/import（list / detail / POST 上传解析 / confirm / reject）、
          /sztb/imp/errorRow（差异报告明细）、/sztb/file/upload（源文件，bizType=import_src）
  说明：四步流程「上传 → 校验 → 差异确认 → 定格入库」。后端把「上传」与「校验」
        实现在同一个接口（服务端同步跑完解析 + 六类校验），故对外只有三个动作：
        上传解析、确认入库、驳回。
        没有删除接口 —— 已入库批次的行是模块 04 招生图/就业图的数据源，作废走驳回
        （BR-SYS-04 数据重导需二级审批）。
-->
<template>
  <div class="app-container">
    <!-- 页头 -->
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">数据导入</h2>
      </div>
      <p class="mju-head-sub">
        四步流程：上传 → 校验 → 差异确认 → 定格入库 · 共 {{ total }} 个导入批次
      </p>
    </div>

    <!-- 查询条 -->
    <el-form :model="query" inline class="page-card filter-card">
      <!-- 学年筛选：默认跟随顶部学年切换器（即「当前学年」口径）；
           选「全部学年」= 只放开本页的学年限制，不影响顶部切换器 -->
      <el-form-item label="学年">
        <el-select v-model="query.yearId" placeholder="全部学年" style="width: 180px" @change="handleYearChange">
          <el-option label="全部学年" :value="null" />
          <el-option v-for="y in yearOptions" :key="y.yearId" :label="yearOptionLabel(y)" :value="y.yearId" />
        </el-select>
      </el-form-item>
      <el-form-item label="数据类型">
        <el-select v-model="query.dataType" placeholder="全部" clearable style="width: 140px">
          <!-- 仅开放 enroll / employ 两类，见 importDataTypeOptions 说明 -->
          <el-option v-for="d in importDataTypeOptions" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.status" placeholder="全部" clearable style="width: 150px">
          <el-option v-for="d in eval_imp_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="源文件名">
        <el-input v-model="query.fileName" placeholder="模糊匹配" clearable style="width: 190px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 列表 -->
    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon>
            <UploadFilled />
          </el-icon></span>
        <span class="card-title">导入批次</span>
        <div class="card-head-extra">
        </div>
      </div>

      <!-- 操作条 -->
      <div class="toolbar">
        <el-button v-hasPermi="['sztb:imp:add']" type="primary" @click="openUpload">
          + 上传并解析
        </el-button>
        <el-button plain @click="load">刷新</el-button>
      </div>

      <el-table v-loading="loading" :data="rows" border stripe style="width: 100%">
        <el-table-column label="序号" type="index" :index="seqIndex(query)" align="center" width="70" />
        <el-table-column label="学年" width="130" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ yearName(row.yearId) }}</template>
        </el-table-column>
        <el-table-column label="评审批次" min-width="200" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ batchName(row.batchId) }}</template>
        </el-table-column>
        <el-table-column label="数据类型" width="120" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_imp_data_type" :value="row.dataType" />
          </template>
        </el-table-column>
        <el-table-column label="源文件名" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.fileName || '—' }}</template>
        </el-table-column>
        <el-table-column label="模板版本" width="100" align="center">
          <template #default="{ row }">{{ row.templateVer || '—' }}</template>
        </el-table-column>
        <el-table-column label="总 / 通过 / 失败" width="150" align="center">
          <template #default="{ row }">
            <span class="num-total">{{ row.totalRows ?? 0 }}</span>
            <span class="num-sep">/</span>
            <span class="num-ok">{{ row.okRows ?? 0 }}</span>
            <span class="num-sep">/</span>
            <span :class="row.failRows > 0 ? 'num-fail' : 'num-sep'">{{ row.failRows ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="130" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_imp_status" :value="row.status" />
          </template>
        </el-table-column>
        <el-table-column label="流程进度" width="170">
          <template #default="{ row }">
            <span class="step-text">
              {{ row.step ?? 1 }}/{{ IMPORT_STEPS.length }} ·
              {{ stepLabel(row.step) }}
            </span>
            <el-progress :percentage="stepPercent(row.step)" :stroke-width="6" :show-text="false"
              style="margin-top: 4px" />
          </template>
        </el-table-column>
        <el-table-column label="上传时间" width="120">
          <template #default="{ row }">{{ formatDateTime(row.uploadTime) }}</template>
        </el-table-column>
        <el-table-column label="确认入库时间" width="120">
          <template #default="{ row }">{{ formatDateTime(row.storeTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDiff(row)">
              差异报告
            </el-button>
            <el-button v-if="row.status === 'diff_confirm'" v-hasPermi="['sztb:imp:confirm']" link type="success"
              size="small" @click="handleConfirm(row)">
              确认入库
            </el-button>
            <el-button v-if="row.status !== 'stored' && row.status !== 'rejected'" v-hasPermi="['sztb:imp:reject']" link
              type="danger" size="small" @click="openReject(row)">
              驳回
            </el-button>
            <el-button v-if="row.failRows > 0" link type="warning" size="small" @click="goErrorRow(row)">
              失败行 {{ row.failRows }}
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无导入批次" />
        </template>
      </el-table>

      <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total"
        @pagination="load" />
    </div>

    <!-- 上传并解析 -->
    <el-dialog v-model="uploadVisible" title="上传并解析" width="640px" append-to-body>
      <el-form ref="uploadFormRef" :model="form" :rules="formRules" label-width="120px">
        <el-form-item label="学年" prop="yearId">
          <el-select v-model="form.yearId" placeholder="请选择学年" style="width: 100%">
            <el-option v-for="y in yearOptions" :key="y.yearId"
              :label="`${y.yearName || y.yearCode}${y.isCurrent === '1' ? '（当前）' : ''}`" :value="y.yearId" />
          </el-select>
        </el-form-item>
        <el-form-item label="数据类型" prop="dataType">
          <el-select v-model="form.dataType" placeholder="请选择数据类型" style="width: 100%">
            <!-- 仅开放 enroll / employ 两类，见 importDataTypeOptions 说明 -->
            <el-option v-for="d in importDataTypeOptions" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="评审批次">
          <el-select v-model="form.batchId" placeholder="选填" clearable style="width: 100%">
            <el-option v-for="b in batchOptionsForForm" :key="b.batchId"
              :label="`${b.batchName || b.batchCode}${b.stage ? '（' + stageTitle(b.stage) + '）' : ''}`"
              :value="b.batchId" />
          </el-select>
        </el-form-item>
        <el-form-item label="模板版本">
          <el-input v-model="form.templateVer" placeholder="选填，如 v1" />
        </el-form-item>
        <el-form-item label="源文件" required>
          <el-upload v-model:file-list="fileList" :auto-upload="false" :limit="1" accept=".xlsx,.xls"
            :on-exceed="handleExceed">
            <el-button plain>选择 Excel 文件</el-button>
          </el-upload>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="导入模板">
          <el-dropdown @command="downloadTemplate">
            <el-button plain>
              下载模板<el-icon class="el-icon--right"><ArrowDown /></el-icon>
            </el-button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item v-for="t in IMPORT_TEMPLATES" :key="t.file" :command="t.file">
                  {{ t.label }}
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitUpload">
          上传并解析
        </el-button>
      </template>
    </el-dialog>

    <!-- 差异报告 -->
    <el-dialog v-model="diffVisible" title="差异报告" width="960px" append-to-body>
      <div v-if="diffRow" class="diff-head">
        <el-descriptions :column="3" border size="small">
          <el-descriptions-item label="批次ID">{{ diffRow.importId }}</el-descriptions-item>
          <el-descriptions-item label="数据类型">
            <dict-tag :options="eval_imp_data_type" :value="diffRow.dataType" />
          </el-descriptions-item>
          <el-descriptions-item label="状态">
            <dict-tag :options="eval_imp_status" :value="diffRow.status" />
          </el-descriptions-item>
          <el-descriptions-item label="学年">{{ yearName(diffRow.yearId) }}</el-descriptions-item>
          <el-descriptions-item label="源文件" :span="2">
            {{ diffRow.fileName || '—' }}
          </el-descriptions-item>
          <el-descriptions-item label="上传时间">
            {{ formatDateTime(diffRow.uploadTime) }}
          </el-descriptions-item>
          <el-descriptions-item label="确认入库时间">
            {{ formatDateTime(diffRow.storeTime) }}
          </el-descriptions-item>
          <el-descriptions-item label="模板版本">
            {{ diffRow.templateVer || '—' }}
          </el-descriptions-item>
        </el-descriptions>

        <h4 class="section-title">四步流程</h4>
        <el-steps :active="diffStepActive" finish-status="success" align-center>
          <el-step v-for="s in IMPORT_STEPS" :key="s.title" :title="s.title" :description="s.desc" />
        </el-steps>

        <h4 class="section-title">校验统计</h4>
        <div v-if="diffReport" class="stat-row">
          <div class="stat-box">
            <div class="stat-num">{{ diffReport.totalRows ?? diffRow.totalRows }}</div>
            <div class="stat-label">总行数</div>
          </div>
          <div class="stat-box ok">
            <div class="stat-num">{{ diffReport.okRows ?? diffRow.okRows }}</div>
            <div class="stat-label">通过</div>
          </div>
          <div class="stat-box" :class="{ fail: (diffReport.failRows ?? diffRow.failRows) > 0 }">
            <div class="stat-num">{{ diffReport.failRows ?? diffRow.failRows }}</div>
            <div class="stat-label">失败</div>
          </div>
          <div class="stat-box">
            <div class="stat-num">{{ diffReport.distinctMajorCount ?? '—' }}</div>
            <div class="stat-label">涉及专业</div>
          </div>
          <div class="stat-box">
            <div class="stat-num">{{ diffReport.distinctIndicatorCount ?? '—' }}</div>
            <div class="stat-label">涉及指标</div>
          </div>
        </div>
        <el-alert v-else type="warning" :closable="false" show-icon title="差异报告摘要为空"
          description="diff_json 未生成或格式异常，请查看下方失败行明细。" style="margin-bottom: 12px" />

        <template v-if="ruleHitList.length">
          <h4 class="section-title">命中规则分布</h4>
          <el-table :data="ruleHitList" border size="small">
            <el-table-column label="命中规则" width="220">
              <template #default="{ row }">
                <dict-tag :options="eval_dq_rule" :value="row.ruleCode" />
              </template>
            </el-table-column>
            <el-table-column label="命中行数" width="120" align="center">
              <template #default="{ row }">{{ row.count }}</template>
            </el-table-column>
            <el-table-column label="说明" min-width="260">
              <template #default="{ row }">{{ ruleDesc(row.ruleCode) }}</template>
            </el-table-column>
          </el-table>
        </template>

        <template v-if="sampleErrors.length">
          <h4 class="section-title">样例错误</h4>
          <ul class="sample-list">
            <li v-for="(e, i) in sampleErrors" :key="i">{{ e }}</li>
          </ul>
        </template>

        <h4 class="section-title">失败行明细（校验失败行不入库）</h4>
        <el-table v-loading="errLoading" :data="errRows" border size="small" max-height="320">
          <el-table-column label="源文件行号" width="110" align="center">
            <template #default="{ row }">{{ row.sourceRowNo }}</template>
          </el-table-column>
          <el-table-column label="命中规则" width="150" align="center">
            <template #default="{ row }">
              <dict-tag :options="eval_dq_rule" :value="row.ruleCode" />
            </template>
          </el-table-column>
          <el-table-column label="错误说明" min-width="280" :show-overflow-tooltip="true">
            <template #default="{ row }">{{ row.errorMsg || '—' }}</template>
          </el-table-column>
          <el-table-column label="原始行内容" min-width="200">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="showRaw(row)">查看</el-button>
            </template>
          </el-table-column>
          <el-table-column label="工单" width="100" align="center">
            <template #default="{ row }">{{ row.ticketId ?? '未派单' }}</template>
          </el-table-column>
          <template #empty>
            <el-empty description="本批次没有失败行" />
          </template>
        </el-table>
        <pagination v-show="errTotal > 0" v-model:page="errQuery.pageNum" v-model:limit="errQuery.pageSize"
          :total="errTotal" @pagination="loadErrorRows" />
      </div>
      <template #footer>
        <el-button v-if="diffRow && diffRow.status !== 'stored' && diffRow.status !== 'rejected'"
          v-hasPermi="['sztb:imp:reject']" type="danger" plain @click="openReject(diffRow)">
          驳回
        </el-button>
        <el-button @click="diffVisible = false">关闭</el-button>
        <el-button v-if="diffRow && diffRow.status === 'diff_confirm'" v-hasPermi="['sztb:imp:confirm']" type="primary"
          :loading="confirming" @click="handleConfirm(diffRow)">
          确认入库
        </el-button>
      </template>
    </el-dialog>

    <!-- 驳回 -->
    <el-dialog v-model="rejectVisible" title="驳回导入批次" width="560px" append-to-body>
      <el-form ref="rejectFormRef" :model="rejectForm" :rules="rejectRules" label-width="100px">
        <el-form-item label="批次ID">
          <span class="stage-batch">{{ rejectTarget?.importId }}</span>
        </el-form-item>
        <el-form-item label="源文件">
          <span>{{ rejectTarget?.fileName || '—' }}</span>
        </el-form-item>
        <el-form-item label="驳回理由" prop="reason">
          <el-input v-model="rejectForm.reason" type="textarea" :rows="4" maxlength="500" show-word-limit
            placeholder="如：专业编码错误过多，请核对后重新导出模板" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="submitReject">确定驳回</el-button>
      </template>
    </el-dialog>

    <!-- 原始行内容 -->
    <el-dialog v-model="rawVisible" title="原始行内容" width="680px" append-to-body>
      <pre class="raw-json">{{ rawText }}</pre>
      <template #footer>
        <el-button @click="rawVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ImpImport">
import { computed, getCurrentInstance, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowDown, UploadFilled } from '@element-plus/icons-vue'

import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useSztbDict } from '@/utils/sztbDict'
import { formatDateTime, stageLabel as batchStageLabel } from '@/utils/mju'
import {
  listImpBatch,
  getImpBatch,
  uploadImpBatch,
  confirmImpBatch,
  rejectImpBatch
} from '@/api/sztb/imp/impBatch'
import { listImpErrorRow } from '@/api/sztb/imp/impErrorRow'
import { uploadBizFile } from '@/api/sztb/support/bizFile'
import { listBatch } from '@/api/sztb/batch/batch'
import useYearStore from '@/store/modules/year'

const router = useRouter()
const yearStore = useYearStore()
const { proxy } = getCurrentInstance()

const dicts = useSztbDict('eval_imp_data_type', 'eval_imp_status', 'eval_dq_rule')
const eval_imp_data_type = dicts.eval_imp_data_type
const eval_imp_status = dicts.eval_imp_status
const eval_dq_rule = dicts.eval_dq_rule

/**
 * 本页「数据导入」只开放两类数据类型：招生数据(enroll) / 就业数据(employ)。
 *
 * 后端字典 eval_imp_data_type 共 8 类（另有第三方评价 / 人事基础 / 课程 /
 * 师资 / 实训设备 / 经费），但那 6 类不走「上传源文件」这个入口 —— 模块 04 的
 * 招生图、就业图数据源就是这两个批次，其余类型由其它通道提供。
 * 故查询条与上传弹窗的下拉都只列这两项。
 *
 * ★ 列表展示仍用**全量**字典（dict-tag），历史批次若存在其它类型仍能渲染出
 *   中文标签，不会退化成裸 code。
 * ★ 放开范围只改这一处常量即可。
 */
const IMPORT_DATA_TYPES = ['enroll', 'employ']
const importDataTypeOptions = computed(() =>
  eval_imp_data_type.value.filter((d) => IMPORT_DATA_TYPES.includes(d.value))
)

/** 四步流程（与后端 imp_batch.step 1~4 对齐） */
const IMPORT_STEPS = [
  { title: '上传', desc: '源文件登记' },
  { title: '校验', desc: '六类规则' },
  { title: '差异确认', desc: '教务处核对' },
  { title: '定格入库', desc: '进入指标明细' }
]

/** 六类校验规则的业务含义（后端 DqRuleCodes） */
const RULE_DESC = {
  format: '数值/年份格式不合法',
  required: '必填列或必填值为空',
  enum: '专业编码或指标编码不在档案中',
  range: '数值超出合理区间',
  cross_table: '跨表一致性超出容差（如招生与学籍对不上）',
  duplicate: '同一专业+指标+年份+维度重复',
  timeliness: '数据年份早于学年起始年，时效不合格'
}

function ruleDesc(code) {
  return RULE_DESC[code] || '—'
}

const loading = ref(false)
const degraded = ref(false)
const rows = ref([])
const total = ref(0)

const query = reactive({
  yearId: null,
  dataType: '',
  status: '',
  fileName: '',
  pageNum: 1,
  pageSize: 10
})

/** 学年下拉：直接用学年 store（后端 /sztb/batch/schoolYear/option 全量下发），
 *  本页不再自己拉 listSchoolYear —— 顶部切换器与本页筛选共用同一份数据 */
const yearOptions = computed(() => yearStore.options)
/** 评审批次下拉（同时用于 batchId → 批次名映射；全量拉一次，见 loadBatchOptions） */
const batchOptions = ref([])

/** 学年下拉项文案：学年名（如「2026-2027 学年」）+ 当前标记 */
function yearOptionLabel(y) {
  return `${y.yearName || y.yearCode}${y.isCurrent ? '（当前）' : ''}`
}

/** 该学年在「上传并解析」里可选的批次：只列当前学年的（表名字段走全量映射） */
const batchOptionsForForm = computed(() => {
  const y = yearStore.yearId
  if (y == null) return batchOptions.value
  return batchOptions.value.filter((b) => b.yearId === y)
})

function yearName(yearId) {
  return yearStore.nameOf(yearId)
}

function batchName(batchId) {
  if (batchId == null) return '未指定'
  const hit = batchOptions.value.find((b) => b.batchId === batchId)
  return hit ? hit.batchName || hit.batchCode : String(batchId)
}

function stageTitle(stage) {
  return batchStageLabel(stage)
}

function stepLabel(step) {
  const i = Math.min(Math.max((step || 1) - 1, 0), IMPORT_STEPS.length - 1)
  return IMPORT_STEPS[i].title
}

function stepPercent(step) {
  return Math.round(((step || 1) / IMPORT_STEPS.length) * 100)
}

/** A 线 TableDataInfo 平铺信封：取 res.rows / res.total */
async function load() {
  loading.value = true
  try {
    const res = await listImpBatch(query)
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

/**
 * 评审批次下拉
 *
 * 显式传 `yearId: null`（=全部学年）：这份列表同时充当 batchId → 批次名 的映射字典，
 * 若跟着顶部学年收敛，表里非本学年的批次就会退化成裸 ID。
 * 下拉里「能选哪些」由 batchOptionsForForm 按当前学年过滤。
 */
async function loadBatchOptions() {
  try {
    const res = await listBatch({ yearId: null, pageNum: 1, pageSize: 200 })
    batchOptions.value = res.rows || []
  } catch (e) {
    batchOptions.value = []
  }
}

function handleQuery() {
  query.pageNum = 1
  load()
}

/** 本页学年筛选变化：选了具体学年就一并同步顶部切换器，保证全站口径一致 */
function handleYearChange(val) {
  if (val != null) yearStore.switchYear(val)
  handleQuery()
}

function resetQuery() {
  // 重置 = 回到默认口径「跟随顶部切换器」（而不是放开成全部学年）
  query.yearId = yearStore.yearId
  query.dataType = ''
  query.status = ''
  query.fileName = ''
  handleQuery()
}

/* ---------- 上传并解析 ---------- */

const uploadVisible = ref(false)
const submitting = ref(false)
const uploadFormRef = ref()
const fileList = ref([])

const defaultForm = () => ({
  yearId: null,
  dataType: '',
  batchId: null,
  templateVer: '',
  remark: ''
})
const form = reactive(defaultForm())

const formRules = {
  yearId: [{ required: true, message: '请选择学年', trigger: 'change' }],
  dataType: [{ required: true, message: '请选择数据类型', trigger: 'change' }]
}

/**
 * 导入模板下载
 *
 * 文件放在 `public/templates/`（vite 原样拷到 dist 根，dev 下也可直接访问），
 * 线上 base = '/mju-major-admin/'，所以 URL 必须走 `import.meta.env.BASE_URL` 拼，
 * 写死 '/templates/…' 部署到子路径就会 404。
 *
 * 用 fetch + Blob 而不是直接给 <a href> 挂个下载地址，有两个好处：
 *   ① 模板文件漏部署（404）时能捕获并提示，不会静默失败；
 *   ② `download` 可以给中文名 —— 直接连 .xlsx 下载下来会是 ASCII 文件名，用户不好认。
 */
const IMPORT_TEMPLATES = [
  { file: 'import-template-blank.xlsx', label: '空白模板', downloadName: '导入模板-空白.xlsx' },
  { file: 'import-template-enroll.xlsx', label: '示例 · 招生图', downloadName: '导入模板-示例-招生图.xlsx' },
  { file: 'import-template-employ.xlsx', label: '示例 · 就业图', downloadName: '导入模板-示例-就业图.xlsx' }
]

async function downloadTemplate(file) {
  const tpl = IMPORT_TEMPLATES.find((t) => t.file === file)
  if (!tpl) return
  const url = `${import.meta.env.BASE_URL}templates/${tpl.file}`
  try {
    const res = await fetch(url)
    if (!res.ok) throw new Error(String(res.status))
    const blob = await res.blob()
    const objectUrl = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = objectUrl
    a.download = tpl.downloadName
    document.body.appendChild(a)
    a.click()
    document.body.removeChild(a)
    URL.revokeObjectURL(objectUrl)
  } catch (e) {
    proxy.$modal.msgError('模板下载失败，请确认服务端已包含 public/templates 目录')
  }
}

function openUpload() {
  Object.assign(form, defaultForm())
  fileList.value = []
  // 默认选中当前学年（= 顶部切换器选中的学年）
  if (yearStore.yearId) form.yearId = yearStore.yearId
  uploadVisible.value = true
  if (!batchOptions.value.length) loadBatchOptions()
}

function handleExceed() {
  proxy.$modal.msgWarning('只允许上传一个源文件，请先移除已选文件')
}

async function submitUpload() {
  const ok = await uploadFormRef.value?.validate().catch(() => false)
  if (!ok) return
  const file = fileList.value[0]?.raw
  if (!file) {
    proxy.$modal.msgWarning('请选择源文件')
    return
  }
  submitting.value = true
  try {
    // 第 1 步：源文件先入附件台账，拿 fileId（bizType=import_src）
    const upRes = await uploadBizFile(file, 'import_src')
    const fileId = upRes?.data?.fileId
    if (!fileId) {
      proxy.$modal.msgError('源文件上传未返回 fileId，请重试')
      return
    }
    // 第 2 步：解析 + 六类校验 + 生成差异报告
    const res = await uploadImpBatch({
      batchId: form.batchId || null,
      yearId: form.yearId,
      dataType: form.dataType,
      fileId: fileId,
      templateVer: form.templateVer || null,
      remark: form.remark || null
    })
    uploadVisible.value = false
    proxy.$modal.msgSuccess(res?.msg || '上传解析成功，请确认差异报告')
    load()
    // 直接打开差异报告，省一次点击
    const vo = res?.data
    if (vo) {
      openDiff(vo)
    }
  } finally {
    submitting.value = false
  }
}

/* ---------- 差异报告 ---------- */

const diffVisible = ref(false)
const diffRow = ref(null)
const confirming = ref(false)

/** diff_json 解析结果（后端序列化的是 ImpDiffReportVo） */
const diffReport = computed(() => {
  const json = diffRow.value?.diffJson
  if (!json) return null
  try {
    return JSON.parse(json)
  } catch (e) {
    return null
  }
})

const diffStepActive = computed(() => {
  const step = diffRow.value?.step || 1
  // stored → 四步全绿；其余按 step 定位当前步（el-steps 的 active 从 0 起）
  return diffRow.value?.status === 'stored' ? IMPORT_STEPS.length : step - 1
})

/** 命中规则分布（ruleHitCount 是 Map<ruleCode, 命中行数>） */
const ruleHitList = computed(() => {
  const map = diffReport.value?.ruleHitCount
  if (!map || typeof map !== 'object') return []
  return Object.keys(map).map((k) => ({ ruleCode: k, count: map[k] }))
})

const sampleErrors = computed(() => diffReport.value?.sampleErrors || [])

const errLoading = ref(false)
const errRows = ref([])
const errTotal = ref(0)
const errQuery = reactive({ importId: null, pageNum: 1, pageSize: 10 })

async function loadErrorRows() {
  if (!errQuery.importId) return
  errLoading.value = true
  try {
    const res = await listImpErrorRow(errQuery)
    errRows.value = res.rows || []
    errTotal.value = res.total || 0
  } catch (e) {
    errRows.value = []
    errTotal.value = 0
  } finally {
    errLoading.value = false
  }
}

function openDiff(row) {
  diffRow.value = row
  errQuery.importId = row.importId
  errQuery.pageNum = 1
  diffVisible.value = true
  loadErrorRows()
  // 列表只有摘要，补一次详情保证 diffJson 最新（后端详情接口同样是只读）
  loadDetail(row.importId)
}

async function loadDetail(importId) {
  try {
    const res = await getImpBatch(importId)
    if (res?.data) diffRow.value = { ...diffRow.value, ...res.data }
  } catch (e) {
    /* 详情取不到时沿用列表行数据，页面不阻断 */
  }
}

async function handleConfirm(row) {
  const ok = await proxy.$modal
    .confirm(
      `确认将批次 #${row.importId}（通过 ${row.okRows ?? 0} 行 / 失败 ${row.failRows ?? 0} 行）定格入库？\n` +
      '入库后其数据成为「既有数据」，后续导入的同键数据会被拒绝，且本批次不能再驳回。'
    )
    .catch(() => false)
  if (!ok) return
  confirming.value = true
  try {
    await confirmImpBatch(row.importId)
    proxy.$modal.msgSuccess('已确认入库')
    diffVisible.value = false
    load()
  } finally {
    confirming.value = false
  }
}

function goErrorRow(row) {
  // 动态路由：父 production + 子 imp + 孙 errorRow → /production/imp/errorRow
  router.push({ path: '/production/imp/errorRow', query: { importId: row.importId } })
}

/* ---------- 驳回 ---------- */

const rejectVisible = ref(false)
const rejecting = ref(false)
const rejectTarget = ref(null)
const rejectFormRef = ref()
const rejectForm = reactive({ reason: '' })
const rejectRules = {
  reason: [{ required: true, message: '请填写驳回理由', trigger: 'blur' }]
}

function openReject(row) {
  rejectTarget.value = row
  rejectForm.reason = ''
  rejectVisible.value = true
}

async function submitReject() {
  const ok = await rejectFormRef.value?.validate().catch(() => false)
  if (!ok) return
  rejecting.value = true
  try {
    await rejectImpBatch(rejectTarget.value.importId, { reason: rejectForm.reason })
    proxy.$modal.msgSuccess('已驳回，该批次数据作废，可重新上传')
    rejectVisible.value = false
    diffVisible.value = false
    load()
  } finally {
    rejecting.value = false
  }
}

/* ---------- 原始行内容 ---------- */

const rawVisible = ref(false)
const rawText = ref('')

function showRaw(row) {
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

// 学年列表先就位，再把本页筛选初始化成「顶部切换器的学年」。
// 切换学年时本页会被 /redirect 重挂，因此每次挂载都会重新对齐一次。
yearStore.ensureLoaded().then(() => {
  query.yearId = yearStore.yearId
  load()
})
loadBatchOptions()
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

/* 模板下载按钮右侧的说明文字 */
.tpl-tip {
  margin-left: 12px;
  font-size: 12px;
  line-height: 1.5;
  color: var(--mju-text-muted, #9ca3af);
}

.num-total {
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
}

.num-ok {
  color: #16a34a;
  font-weight: 600;
}

.num-fail {
  color: #dc2626;
  font-weight: 600;
}

.num-sep {
  color: var(--mju-text-muted, #9ca3af);
  margin: 0 4px;
}

.step-text {
  font-size: 12px;
  color: var(--mju-text-secondary, #6b7280);
}

.upload-tip {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
  line-height: 1.6;
}

.section-title {
  margin: 20px 0 12px;
  font-size: 15px;
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
}

.stat-row {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.stat-box {
  flex: 1;
  min-width: 120px;
  padding: 14px 16px;
  border-radius: 10px;
  background: linear-gradient(180deg, #fafcff 0%, #fefeff 100%);
  border: 1px solid rgba(202, 214, 238, 0.55);
  text-align: center;

  .stat-num {
    font-size: 22px;
    font-weight: 700;
    color: var(--mju-text-primary, #1f2937);
  }

  .stat-label {
    font-size: 12px;
    color: var(--mju-text-secondary, #6b7280);
    margin-top: 4px;
  }

  &.ok .stat-num {
    color: #16a34a;
  }

  &.fail .stat-num {
    color: #dc2626;
  }
}

.sample-list {
  margin: 0;
  padding-left: 20px;
  font-size: 13px;
  line-height: 1.9;
  color: #b45309;
}

.stage-batch {
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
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
