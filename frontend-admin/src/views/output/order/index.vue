<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">决策单</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="决策单编号" prop="orderCode">
        <el-input v-model="queryParams.orderCode" placeholder="请输入决策单编号" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="批次" prop="batchId">
        <el-select
          v-model="queryParams.batchId"
          placeholder="请选择批次"
          clearable
          filterable
          :loading="batchOptionsLoading"
          style="width: 200px"
        >
          <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <!-- 学年：默认跟随顶部切换器；选「全部学年」可看跨学年全量（原为裸 ID 输入框） -->
      <el-form-item label="学年" prop="yearId">
        <el-select v-model="queryParams.yearId" placeholder="全部学年" style="width: 160px" @change="handleYearChange">
          <el-option label="全部学年" :value="null" />
          <el-option v-for="y in yearOptions" :key="y.yearId" :label="yearOptionLabel(y)" :value="y.yearId" />
        </el-select>
      </el-form-item>
      <el-form-item label="专业" prop="majorId">
        <el-select
          v-model="queryParams.majorId"
          placeholder="请选择专业"
          clearable
          filterable
          :loading="majorOptionsLoading"
          style="width: 200px"
        >
          <el-option v-for="opt in majorOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="结论类别" prop="category">
        <el-select v-model="queryParams.category" placeholder="请选择结论类别" clearable style="width: 160px">
          <el-option v-for="dict in eval_verdict_category" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态" prop="orderStatus">
        <el-select v-model="queryParams.orderStatus" placeholder="请选择状态" clearable style="width: 150px">
          <el-option v-for="dict in eval_order_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Document /></el-icon></span>
        <span class="card-title">决策单列表</span>
      </div>

    <el-row :gutter="10" class="mb8">
      <!-- <el-col :span="1.5">
        <el-button type="primary" plain icon="MagicStick" @click="handleGenerate" v-hasPermi="['sztb:order:generate']">生成决策单</el-button>
      </el-col> -->
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Edit" :disabled="single" @click="handleAdjust" v-hasPermi="['sztb:order:adjust']">调整结论</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="CircleCheck" :disabled="single" @click="handleClose" v-hasPermi="['sztb:order:close']">闭环</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="info" plain icon="Clock" @click="handleHistory">跨学年链路</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="orderList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="决策单编号" align="center" prop="orderCode" width="150" />
      <el-table-column label="批次" align="center" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.batchName || batchLabel(scope.row.batchId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="学年" align="center" width="130">
        <template #default="scope">
          <span>{{ scope.row.yearName || yearLabel(scope.row.yearId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="专业" align="center" width="140" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.majorName || majorLabel(scope.row.majorId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="学院" align="center" width="150" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.collegeName || collegeLabel(scope.row.collegeId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="结论类别" align="center" prop="category" width="110">
        <template #default="scope">
          <dict-tag :options="eval_verdict_category" :value="scope.row.category" />
        </template>
      </el-table-column>
      <el-table-column label="得分" align="center" prop="score" width="80" />
      <el-table-column label="上年类别" align="center" prop="lastYearCategory" width="110">
        <template #default="scope">
          <dict-tag :options="eval_verdict_category" :value="scope.row.lastYearCategory" />
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" prop="orderStatus" width="100">
        <template #default="scope">
          <dict-tag :options="eval_order_status" :value="scope.row.orderStatus" />
        </template>
      </el-table-column>
      <el-table-column label="调整" align="center" prop="adjustFlag" width="80">
        <template #default="scope">
          <el-tag v-if="scope.row.adjustFlag === '1'" type="warning" size="small">已调整</el-tag>
          <el-tag v-else type="info" size="small">未调整</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="资源政策" align="center" prop="resourcePolicy" :show-overflow-tooltip="true" />
      <el-table-column label="复审频次" align="center" prop="reviewFreq" width="100" />
      <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="View" @click="handleDetail(scope.row)">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog title="生成决策单" v-model="generateOpen" width="520px" append-to-body>
      <el-form ref="generateRef" :model="generateForm" :rules="generateRules" label-width="110px">
        <el-form-item label="审定记录" prop="verdictId">
          <el-select
            v-model="generateForm.verdictId"
            placeholder="请选择审定记录"
            filterable
            :loading="verdictOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in verdictOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="generateLoading" @click="submitGenerateForm">确 定</el-button>
          <el-button @click="generateOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="调整结论类别" v-model="adjustOpen" width="560px" append-to-body>
      <el-form ref="adjustRef" :model="adjustForm" :rules="adjustRules" label-width="110px">
        <el-form-item label="决策单编号">
          <el-input v-model="adjustForm.orderCode" disabled />
        </el-form-item>
        <el-form-item label="目标类别" prop="category">
          <el-select v-model="adjustForm.category" placeholder="请选择目标类别" style="width: 100%">
            <el-option v-for="dict in eval_verdict_category" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="调整理由" prop="adjustReason">
          <el-input v-model="adjustForm.adjustReason" type="textarea" :rows="4" placeholder="调整理由必填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitAdjustForm">确 定</el-button>
          <el-button @click="adjustOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="决策单详情" v-model="detailOpen" width="760px" append-to-body>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="决策单编号">{{ detail.orderCode }}</el-descriptions-item>
        <el-descriptions-item label="批次">{{ detail.batchName || batchLabel(detail.batchId) }}</el-descriptions-item>
        <el-descriptions-item label="学年">{{ detail.yearName || yearLabel(detail.yearId) }}</el-descriptions-item>
        <el-descriptions-item label="专业">{{ detail.majorName || majorLabel(detail.majorId) }}</el-descriptions-item>
        <el-descriptions-item label="学院">{{ detail.collegeName || collegeLabel(detail.collegeId) }}</el-descriptions-item>
        <el-descriptions-item label="结论类别">
          <dict-tag :options="eval_verdict_category" :value="detail.category" />
        </el-descriptions-item>
        <el-descriptions-item label="审定记录ID">{{ detail.verdictId }}</el-descriptions-item>
        <el-descriptions-item label="得分">{{ detail.score }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <dict-tag :options="eval_order_status" :value="detail.orderStatus" />
        </el-descriptions-item>
        <el-descriptions-item label="结论" :span="2">{{ detail.conclusion }}</el-descriptions-item>
        <el-descriptions-item label="资源政策" :span="2">{{ detail.resourcePolicy }}</el-descriptions-item>
        <el-descriptions-item label="调整理由" :span="2">{{ detail.adjustReason }}</el-descriptions-item>
      </el-descriptions>
    </el-dialog>

    <el-dialog title="跨学年决策链路" v-model="historyOpen" width="860px" append-to-body>
      <el-form :inline="true">
        <el-form-item label="专业">
          <el-select
            v-model="historyMajorId"
            placeholder="请选择专业"
            filterable
            clearable
            :loading="majorOptionsLoading"
            style="width: 240px"
          >
            <el-option v-for="opt in majorOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" :loading="historyLoading" @click="loadHistory">查询</el-button>
        </el-form-item>
      </el-form>
      <el-table v-loading="historyLoading" :data="historyList" size="small" border>
        <el-table-column label="决策单编号" align="center" prop="orderCode" width="150" />
        <el-table-column label="学年" align="center" width="130">
          <template #default="scope">
            <span>{{ scope.row.yearName || yearLabel(scope.row.yearId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结论类别" align="center" prop="category" width="110">
          <template #default="scope">
            <dict-tag :options="eval_verdict_category" :value="scope.row.category" />
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" prop="orderStatus" width="100">
          <template #default="scope">
            <dict-tag :options="eval_order_status" :value="scope.row.orderStatus" />
          </template>
        </el-table-column>
        <el-table-column label="上年类别" align="center" prop="lastYearCategory" width="110">
          <template #default="scope">
            <dict-tag :options="eval_verdict_category" :value="scope.row.lastYearCategory" />
          </template>
        </el-table-column>
        <el-table-column label="前序决策单ID" align="center" prop="prevOrderId" width="120" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup name="DecisionOrder">
import { listDecisionOrder, getDecisionOrder, listDecisionOrderByMajor, generateDecisionOrder, adjustDecisionOrder, closeDecisionOrder } from '@/api/sztb/output/decisionOrder'
import { useSztbDict } from '@/utils/sztbDict'
import {
  loadMajorOptions as fetchMajorOptions,
  loadCollegeOptions as fetchCollegeOptions,
  loadBatchOptions as fetchBatchOptions,
  loadVerdictOptions as fetchVerdictOptions
} from '@/utils/optionSources'
import { Document } from '@element-plus/icons-vue'
import useYearStore from '@/store/modules/year'
import { useRoute } from 'vue-router'

const { proxy } = getCurrentInstance()
const yearStore = useYearStore()
const { eval_verdict_category, eval_order_status } = useSztbDict('eval_verdict_category', 'eval_order_status')

/** 学年下拉：数据源为学年 store（/sztb/batch/schoolYear/option 全量下发） */
const yearOptions = computed(() => yearStore.options)

/** 学年下拉项文案：学年名（如「2026-2027 学年」）+ 当前标记 */
function yearOptionLabel(y) {
  return `${y.yearName || y.yearCode}${y.isCurrent ? '（当前）' : ''}`
}

/* ---------------- 下拉选项数据源 ---------------- *
 * 原「批次ID / 专业ID / 审定记录ID」是裸 ID 输入框 / 数字上下选，现统一改下拉。
 */
const majorOptions = ref([])
const majorOptionsLoading = ref(false)
const collegeOptions = ref([])
const collegeOptionsLoading = ref(false)
const batchOptions = ref([])
const batchOptionsLoading = ref(false)
const verdictOptions = ref([])
const verdictOptionsLoading = ref(false)

function initOptionSources() {
  majorOptionsLoading.value = true
  fetchMajorOptions().then(list => { majorOptions.value = list }).finally(() => { majorOptionsLoading.value = false })

  collegeOptionsLoading.value = true
  fetchCollegeOptions().then(list => { collegeOptions.value = list }).finally(() => { collegeOptionsLoading.value = false })

  batchOptionsLoading.value = true
  fetchBatchOptions().then(list => { batchOptions.value = list }).finally(() => { batchOptionsLoading.value = false })

  verdictOptionsLoading.value = true
  fetchVerdictOptions().then(list => { verdictOptions.value = list }).finally(() => { verdictOptionsLoading.value = false })
}

/* ID → 名称显示（列表/详情回填；查不到退回 #ID，不编名字） */
function majorLabel(majorId) {
  if (majorId === null || majorId === undefined || majorId === '') return '—'
  const hit = majorOptions.value.find(o => o.value === majorId)
  return hit ? hit.label : `#${majorId}`
}
function collegeLabel(collegeId) {
  if (collegeId === null || collegeId === undefined || collegeId === '') return '—'
  const hit = collegeOptions.value.find(o => o.value === collegeId)
  return hit ? hit.label : `#${collegeId}`
}
function batchLabel(batchId) {
  if (batchId === null || batchId === undefined || batchId === '') return '—'
  const hit = batchOptions.value.find(o => o.value === batchId)
  return hit ? hit.label : `#${batchId}`
}
function yearLabel(yearId) {
  if (yearId === null || yearId === undefined || yearId === '') return '—'
  const hit = yearOptions.value.find(y => y.yearId === yearId)
  return hit ? (hit.yearName || hit.yearCode) : `#${yearId}`
}

const orderList = ref([])
const historyList = ref([])
const generateOpen = ref(false)
const adjustOpen = ref(false)
const detailOpen = ref(false)
const historyOpen = ref(false)
const generateLoading = ref(false)
const historyLoading = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const total = ref(0)
const detail = ref({})
const historyMajorId = ref(undefined)

const data = reactive({
  generateForm: { verdictId: undefined },
  adjustForm: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    orderCode: undefined,
    batchId: undefined,
    yearId: undefined,
    majorId: undefined,
    category: undefined,
    orderStatus: undefined
  },
  generateRules: {
    verdictId: [{ required: true, message: '审定记录ID不能为空', trigger: 'blur' }]
  },
  adjustRules: {
    category: [{ required: true, message: '目标类别不能为空', trigger: 'change' }],
    adjustReason: [{ required: true, message: '调整理由不能为空', trigger: 'blur' }]
  }
})

const { queryParams, generateForm, adjustForm, generateRules, adjustRules } = toRefs(data)

/** 查询决策单列表 */
function getList() {
  loading.value = true
  listDecisionOrder(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    orderList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    orderList.value = []
    total.value = 0
    loading.value = false
  })
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 学年筛选变化：选了具体学年就一并同步顶部切换器，保证全站口径一致 */
function handleYearChange(val) {
  if (val != null) yearStore.switchYear(val)
  handleQuery()
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef')
  // 重置 = 回到默认口径「跟随顶部切换器」，而不是放开成全部学年
  queryParams.value.yearId = yearStore.yearId
  handleQuery()
}

/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.orderId)
  single.value = selection.length !== 1
}

/** 查看决策单详情 */
function handleDetail(row) {
  getDecisionOrder(row.orderId).then(response => {
    detail.value = response.data || {}
    detailOpen.value = true
  })
}

/** 打开生成决策单弹窗 */
function handleGenerate() {
  generateForm.value = { verdictId: undefined }
  generateOpen.value = true
  proxy.resetForm('generateRef')
}

/** 提交生成决策单 */
function submitGenerateForm() {
  proxy.$refs['generateRef'].validate(valid => {
    if (!valid) {
      return
    }
    generateLoading.value = true
    generateDecisionOrder(generateForm.value.verdictId).then(() => {
      proxy.$modal.msgSuccess('决策单已生成')
      generateOpen.value = false
      generateLoading.value = false
      getList()
    }).catch(() => {
      generateLoading.value = false
    })
  })
}

/** 打开调整结论弹窗 */
function handleAdjust(row) {
  const target = row && row.orderId ? row : orderList.value.find(item => item.orderId === ids.value[0])
  adjustForm.value = {
    orderId: target ? target.orderId : ids.value[0],
    orderCode: target ? target.orderCode : '',
    category: target ? target.category : undefined,
    adjustReason: undefined
  }
  adjustOpen.value = true
  proxy.resetForm('adjustRef')
}

/** 提交调整结论 */
function submitAdjustForm() {
  proxy.$refs['adjustRef'].validate(valid => {
    if (!valid) {
      return
    }
    adjustDecisionOrder(adjustForm.value.orderId, adjustForm.value.category, adjustForm.value.adjustReason).then(() => {
      proxy.$modal.msgSuccess('调整成功')
      adjustOpen.value = false
      getList()
    })
  })
}

/** 决策单闭环 */
function handleClose() {
  const orderId = ids.value[0]
  proxy.$modal.confirm('闭环后决策单将标记为已闭环，是否继续？').then(function () {
    return closeDecisionOrder(orderId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('已闭环')
  }).catch(() => {})
}

/** 打开跨学年链路弹窗 */
function handleHistory() {
  historyList.value = []
  historyMajorId.value = undefined
  historyOpen.value = true
}

/** 查询该专业的跨学年决策链路 */
function loadHistory() {
  if (!historyMajorId.value) {
    proxy.$modal.msgWarning('请选择专业')
    return
  }
  historyLoading.value = true
  listDecisionOrderByMajor(historyMajorId.value).then(response => {
    historyList.value = response.data || []
    historyLoading.value = false
  }).catch(() => {
    historyLoading.value = false
  })
}

// 学年列表先就位，再把本页学年筛选初始化成「顶部切换器的学年」，最后取数。
// 切换学年时本页会被 /redirect 重挂，因此每次挂载都会重新对齐。
//
// ★ 2026-10-08：支持从「专业画像」页带 `majorId` 进来 —— 原静态决策单页 `/decision`
//   有 `?majorId=x` 的约定（`views/major/portrait.vue#goDecision`），该页随双轨收敛
//   改指本动态路由 `/order`；这里把 query 接成**初始筛选条件**，
//   否则「看本专业决策单」会退化成看全量列表（功能静默降级）。
const route = useRoute()
const qMajorId = route.query.majorId
if (qMajorId != null && qMajorId !== '') {
  // 下拉选项的 value 是数字，URL 里拿到的是字符串 —— 转成数字否则匹配不上、下拉显示空
  const n = Number(qMajorId)
  queryParams.value.majorId = Number.isNaN(n) ? String(qMajorId) : n
}
yearStore.ensureLoaded().then(() => {
  queryParams.value.yearId = yearStore.yearId
  getList()
})
initOptionSources()
</script>
