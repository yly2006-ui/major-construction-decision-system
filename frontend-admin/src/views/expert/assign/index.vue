<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">评审分配</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="分配编码" prop="assignCode">
        <el-input v-model="queryParams.assignCode" placeholder="请输入分配编码" clearable style="width: 170px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="专家" prop="expertId">
        <el-select
          v-model="queryParams.expertId"
          placeholder="请选择专家"
          clearable
          filterable
          :loading="expertOptionsLoading"
          style="width: 200px"
        >
          <el-option v-for="opt in expertOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="批次" prop="batchId">
        <el-select
          v-model="queryParams.batchId"
          placeholder="请选择批次"
          clearable
          filterable
          :loading="batchOptionsLoading"
          style="width: 210px"
        >
          <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="专业" prop="majorId">
        <el-select
          v-model="queryParams.majorId"
          placeholder="请选择专业"
          clearable
          filterable
          :loading="majorOptionsLoading"
          style="width: 190px"
        >
          <el-option v-for="opt in majorOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="分配状态" prop="assignStatus">
        <el-select v-model="queryParams.assignStatus" placeholder="请选择分配状态" clearable style="width: 160px">
          <el-option v-for="dict in eval_assign_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="COI状态" prop="coiStatus">
        <el-select v-model="queryParams.coiStatus" placeholder="请选择COI状态" clearable style="width: 150px">
          <el-option v-for="dict in eval_coi_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="是否终评" prop="isFinalFlag">
        <el-select v-model="queryParams.isFinalFlag" placeholder="请选择" clearable style="width: 120px">
          <el-option label="是" value="1" />
          <el-option label="否" value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Tickets /></el-icon></span>
        <span class="card-title">分配单列表</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:assign:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate" v-hasPermi="['sztb:assign:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['sztb:assign:remove']">删除</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Search" @click="handleCoiMatch">COI 预检</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="assignList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="分配编码" align="center" prop="assignCode" width="130" />
      <el-table-column label="批次" align="center" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.batchName || batchLabel(scope.row.batchId) }}</span>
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
      <el-table-column label="专家" align="center" width="140" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.expertName || expertLabel(scope.row.expertId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="轮次" align="center" prop="roundNo" width="70" />
      <el-table-column label="分配状态" align="center" prop="assignStatus" width="110">
        <template #default="scope">
          <dict-tag :options="eval_assign_status" :value="scope.row.assignStatus" />
        </template>
      </el-table-column>
      <el-table-column label="COI状态" align="center" prop="coiStatus" width="100">
        <template #default="scope">
          <dict-tag :options="eval_coi_status" :value="scope.row.coiStatus" />
        </template>
      </el-table-column>
      <el-table-column label="终评" align="center" prop="isFinalFlag" width="70">
        <template #default="scope">
          <el-tag v-if="scope.row.isFinalFlag === '1'" type="success" size="small">是</el-tag>
          <el-tag v-else type="info" size="small">否</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="评分" align="center" width="90">
        <template #default="scope">
          <span v-if="scope.row.scoreOverall !== null && scope.row.scoreOverall !== undefined">
            {{ scope.row.scoreOverall }}
          </span>
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="冲突原因" align="center" width="150" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.conflictReason || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="分配人" align="center" prop="assignUserName" width="100" />
      <el-table-column label="分配时间" align="center" prop="assignTime" width="160" />
      <el-table-column label="截止时间" align="center" prop="deadlineAt" width="160" />
      <el-table-column label="提交时间" align="center" prop="submitTime" width="160" />
      <el-table-column label="操作" align="center" width="220" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:assign:edit']">修改</el-button>
          <!-- 撤销：仅未提交、未撤销的任务可操作。已提交的走了会让「已评」变「未评」而评分还在库里 -->
          <el-button
            v-if="scope.row.assignStatus !== 'submitted' && scope.row.assignStatus !== 'cancelled'"
            link type="warning" icon="CircleClose" @click="handleCancel(scope.row)"
            v-hasPermi="['sztb:assign:edit']">撤销</el-button>
          <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:assign:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="660px" append-to-body>
      <el-form ref="assignRef" :model="form" :rules="rules" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="分配编码" prop="assignCode">
              <el-input v-model="form.assignCode" placeholder="留空则按 RA-XXXXXX 自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="批次" prop="batchId">
              <el-select
                v-model="form.batchId"
                placeholder="请选择批次"
                filterable
                clearable
                :loading="batchOptionsLoading"
                style="width: 100%"
                @change="onFormBatchChange"
              >
                <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="专业" prop="majorId">
              <el-select
                v-model="form.majorId"
                placeholder="请选择专业"
                filterable
                clearable
                :loading="majorOptionsLoading"
                style="width: 100%"
                @change="onFormMajorChange"
              >
                <el-option v-for="opt in majorOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="学院" prop="collegeId">
              <el-select
                v-model="form.collegeId"
                placeholder="请选择学院"
                filterable
                clearable
                :loading="collegeOptionsLoading"
                style="width: 100%"
              >
                <el-option v-for="opt in collegeOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="专家" prop="expertId">
              <el-select
                v-model="form.expertId"
                placeholder="请选择专家"
                filterable
                clearable
                :loading="expertOptionsLoading"
                style="width: 100%"
              >
                <el-option v-for="opt in expertOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="提报册" prop="submissionId">
              <el-select
                v-model="form.submissionId"
                placeholder="请选择提报册"
                filterable
                clearable
                :loading="submissionOptionsLoading"
                :no-data-text="isBlank(form.batchId) && isBlank(form.majorId) ? '暂无数据' : '当前批次/专业下没有提报册'"
                style="width: 100%"
              >
                <el-option v-for="opt in filteredSubmissionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="轮次" prop="roundNo">
              <el-select v-model="form.roundNo" placeholder="请选择轮次" style="width: 100%">
                <el-option v-for="n in 5" :key="n" :label="`第 ${n} 轮`" :value="n" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="是否终评" prop="isFinalFlag">
              <el-select v-model="form.isFinalFlag" placeholder="请选择" style="width: 100%">
                <el-option label="是" value="1" />
                <el-option label="否" value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="材料不完整" prop="materialIncompleteFlag">
              <el-select v-model="form.materialIncompleteFlag" placeholder="请选择" style="width: 100%">
                <el-option label="否" value="0" />
                <el-option label="是" value="1" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="截止时间" prop="deadlineAt">
          <el-date-picker v-model="form.deadlineAt" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="请选择截止时间" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="submitting" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="COI 冲突预检" v-model="matchOpen" width="560px" append-to-body>

      <el-form ref="matchRef" :model="matchForm" label-width="100px">
        <el-form-item label="专家">
          <el-select
            v-model="matchForm.expertId"
            placeholder="请选择专家"
            filterable
            clearable
            :loading="expertOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in expertOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="提报册">
          <el-select
            v-model="matchForm.submissionId"
            placeholder="请选择提报册"
            filterable
            clearable
            :loading="submissionOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in submissionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <el-descriptions v-if="matchResult" :column="1" border style="margin-top: 12px">
        <el-descriptions-item label="是否命中">
          <el-tag v-if="matchResult.hit" type="danger">命中冲突</el-tag>
          <el-tag v-else type="success">未发现冲突</el-tag>
        </el-descriptions-item>
        <el-descriptions-item v-if="matchResult.hit" label="匹配方式">{{ matchResult.matchType }}</el-descriptions-item>
        <el-descriptions-item v-if="matchResult.hit" label="企业名称">{{ matchResult.conflictEntName || matchResult.entName }}</el-descriptions-item>
        <el-descriptions-item v-if="matchResult.hit" label="统一社会信用代码">{{ matchResult.uscc }}</el-descriptions-item>
        <el-descriptions-item v-if="matchResult.hit" label="说明">{{ matchResult.remark || matchResult.detail }}</el-descriptions-item>
      </el-descriptions>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="matchLoading" @click="submitMatchForm">开始预检</el-button>
          <el-button @click="matchOpen = false">关 闭</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="撤销评审任务" v-model="cancelOpen" width="520px" append-to-body>
      <el-alert
        type="warning" :closable="false" show-icon
        title="撤销后该任务退出终评汇总，不再计入专家均分，也不再阻塞「生成审定」"
        style="margin-bottom: 16px"
      />
      <el-form ref="cancelFormRef" :model="cancelForm" :rules="cancelRules" label-width="90px">
        <el-form-item label="任务">
          <span>{{ cancelRow.assignCode || '—' }} · {{ cancelRow.expertName || '专家 #' + cancelRow.expertId }}</span>
        </el-form-item>
        <el-form-item label="当前状态">
          <el-tag size="small" type="info">{{ assignStatusLabel(cancelRow.assignStatus) }}</el-tag>
        </el-form-item>
        <el-form-item label="撤销理由" prop="reason">
          <el-input
            v-model="cancelForm.reason" type="textarea" :rows="3" maxlength="500" show-word-limit
            placeholder="如：专家长期未响应，多次联系未果，改由后备专家评审"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="cancelSubmitting" @click="submitCancel">确 定</el-button>
          <el-button @click="cancelOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="ExpertAssign">
import { listReviewAssign, getReviewAssign, addReviewAssign, updateReviewAssign, delReviewAssign, cancelReviewAssign } from '@/api/sztb/expert/reviewAssign'
import { matchCoiConflict } from '@/api/sztb/expert/coiMatch'
import { useSztbDict } from '@/utils/sztbDict'
import {
  loadMajorOptions as fetchMajorOptions,
  loadCollegeOptions as fetchCollegeOptions,
  loadBatchOptions as fetchBatchOptions,
  loadExpertOptions as fetchExpertOptions,
  loadSubmissionOptions as fetchSubmissionOptions
} from '@/utils/optionSources'
import { Tickets } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_assign_status, eval_coi_status } = useSztbDict('eval_assign_status', 'eval_coi_status')

/* ---------------- 下拉选项数据源 ---------------- *
 * 原「批次ID / 专业ID / 学院ID / 专家ID / 提报册ID」均为裸 ID 上下选，现统一改下拉。
 */
const majorOptions = ref([])
const majorOptionsLoading = ref(false)
const collegeOptions = ref([])
const collegeOptionsLoading = ref(false)
const batchOptions = ref([])
const batchOptionsLoading = ref(false)
const expertOptions = ref([])
const expertOptionsLoading = ref(false)
const submissionOptions = ref([])
const submissionOptionsLoading = ref(false)

function initOptionSources() {
  majorOptionsLoading.value = true
  fetchMajorOptions().then(list => { majorOptions.value = list }).finally(() => { majorOptionsLoading.value = false })

  collegeOptionsLoading.value = true
  fetchCollegeOptions().then(list => { collegeOptions.value = list }).finally(() => { collegeOptionsLoading.value = false })

  batchOptionsLoading.value = true
  fetchBatchOptions().then(list => { batchOptions.value = list }).finally(() => { batchOptionsLoading.value = false })

  expertOptionsLoading.value = true
  fetchExpertOptions().then(list => { expertOptions.value = list }).finally(() => { expertOptionsLoading.value = false })

  submissionOptionsLoading.value = true
  fetchSubmissionOptions().then(list => { submissionOptions.value = list }).finally(() => { submissionOptionsLoading.value = false })
}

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
function expertLabel(expertId) {
  if (expertId === null || expertId === undefined || expertId === '') return '—'
  const hit = expertOptions.value.find(o => o.value === expertId)
  return hit ? hit.label : `专家 #${expertId}`
}
/** 选定专业 → 自动带出所属学院 */
function onFormMajorChange(majorId) {
  const hit = majorOptions.value.find(o => o.value === majorId)
  if (hit && hit.collegeId) form.value.collegeId = hit.collegeId
  // 换了专业，原来选的册子可能就不属于这个专业了
  pruneSubmission()
}

const assignList = ref([])
const open = ref(false)
const matchOpen = ref(false)
const matchLoading = ref(false)
const matchResult = ref(null)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref('')

const data = reactive({
  form: {},
  matchForm: {
    expertId: undefined,
    submissionId: undefined
  },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    assignCode: undefined,
    expertId: undefined,
    batchId: undefined,
    majorId: undefined,
    assignStatus: undefined,
    coiStatus: undefined,
    isFinalFlag: undefined
  },
  rules: {
    batchId: [{ required: true, message: '批次不能为空', trigger: 'change' }],
    majorId: [{ required: true, message: '专业不能为空', trigger: 'change' }],
    expertId: [{ required: true, message: '专家不能为空', trigger: 'change' }],
    roundNo: [{ required: true, message: '轮次不能为空', trigger: 'change' }]
  }
})

const { queryParams, form, matchForm, rules } = toRefs(data)

/** 空值判定：表单/接口里 undefined、null、空串一律算「没选」 */
function isBlank(v) {
  return v === undefined || v === null || v === ''
}

/**
 * 提报册下拉：按已选的「批次 / 专业」就地过滤
 *
 * loadSubmissionOptions() 返回的每一项都带 batchId / majorId，所以这里纯本地过滤，
 * 不改数据源、也不额外发请求。
 * 原来四个下拉各选各的，能选出「批次 5 / 专业 14」配一份属于「批次 28 / 专业 4」的
 * 册子 —— 库里已经出现过这种错配（assign_id=158，batch/major 与 submission 对不上）。
 */
const filteredSubmissionOptions = computed(() => {
  const batchId = form.value.batchId
  const majorId = form.value.majorId
  if (isBlank(batchId) && isBlank(majorId)) return submissionOptions.value
  return submissionOptions.value.filter((opt) => {
    if (!isBlank(batchId) && String(opt.batchId) !== String(batchId)) return false
    if (!isBlank(majorId) && String(opt.majorId) !== String(majorId)) return false
    return true
  })
})

/** 批次/专业变了，已选的册子若不再属于新范围就清空，避免带着错配值提交 */
function pruneSubmission() {
  const sid = form.value.submissionId
  if (isBlank(sid)) return
  if (!filteredSubmissionOptions.value.some((opt) => String(opt.value) === String(sid))) {
    form.value.submissionId = undefined
  }
}

function onFormBatchChange() {
  pruneSubmission()
}

/** 查询评审任务分配列表 */
function getList() {
  loading.value = true
  listReviewAssign(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    assignList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    assignList.value = []
    total.value = 0
    loading.value = false
  })
}

/** 取消按钮 */
function cancel() {
  open.value = false
  reset()
}

/** 表单重置 */
function reset() {
  form.value = {
    assignId: undefined,
    assignCode: undefined,
    batchId: undefined,
    submissionId: undefined,
    majorId: undefined,
    collegeId: undefined,
    expertId: undefined,
    roundNo: 1,
    isFinalFlag: '1',
    // 匿名编号（anonymousNo）不再出现在表单上：后端实体注释写明「当前为专家实名评审，
    // 不做匿名；字段按库设计保留，不写入、不返回、不参与任何判断」，前端留着只会误导填报人。
    materialIncompleteFlag: '0',
    deadlineAt: undefined
  }
  proxy.resetForm('assignRef')
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.assignId)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  open.value = true
  title.value = '新增评审任务分配'
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  const assignId = row.assignId || ids.value[0]
  getReviewAssign(assignId).then(response => {
    form.value = response.data
    open.value = true
    title.value = '修改评审任务分配'
  })
}

/**
 * 提交中标记：挡住双击 / 连点造成的并发插入
 *
 * 后端 insertAssign 是「先查重、再 insert」，查重和写入之间没有锁：两个并发请求会
 * 同时通过查重，第二条在 insert 时撞唯一键 uk_ra_batch_major_expert_round，
 * 而 DuplicateKeyException 没被转成业务提示，前端看到的是一整串 SQL 栈。
 * 前端把请求串行化，是这条链路上最省事的一道闸。
 */
const submitting = ref(false)

/** 提交按钮 */
function submitForm() {
  if (submitting.value) return
  proxy.$refs['assignRef'].validate(valid => {
    if (!valid) {
      return
    }
    // reset() 给的是 undefined，这里统一按「空即新增」判断，不再依赖 !== undefined
    const isEdit = !isBlank(form.value.assignId)
    submitting.value = true
    const req = isEdit ? updateReviewAssign(form.value) : addReviewAssign(form.value)
    req
      .then(() => {
        proxy.$modal.msgSuccess(isEdit ? '修改成功' : '新增成功')
        open.value = false
        getList()
      })
      .finally(() => {
        submitting.value = false
      })
  })
}

/** 删除按钮操作 */
function handleDelete(row) {
  const assignIds = row.assignId || ids.value
  proxy.$modal.confirm('是否确认删除评审任务分配编号为"' + assignIds + '"的数据项？').then(function () {
    return delReviewAssign(assignIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

/* ==================== 撤销评审任务 ==================== */
const cancelOpen = ref(false)
const cancelSubmitting = ref(false)
const cancelFormRef = ref()
const cancelRow = ref({})
const cancelForm = ref({ reason: '' })
const cancelRules = {
  reason: [{ required: true, message: '撤销理由不能为空', trigger: 'blur' }]
}

/** 分配状态字典翻译（弹窗里回显用，表格用的是 dict-tag 组件） */
function assignStatusLabel(status) {
  if (!status) return '—'
  const hit = eval_assign_status.value.find(d => d.value === status)
  return hit ? hit.label : status
}

/**
 * 打开撤销弹窗
 *
 * ★ 撤销 ≠ 删除：撤销把任务置「已撤销」并移出终评汇总（is_final_flag=0），记录保留、可追溯；
 *   删除是物理删，有引用时还会被拒。专家只是「不用评了」，不是「这个人没分配过」，所以走撤销。
 */
function handleCancel(row) {
  cancelRow.value = row
  cancelForm.value = { reason: '' }
  cancelOpen.value = true
}

/** 提交撤销 */
function submitCancel() {
  cancelFormRef.value.validate(valid => {
    if (!valid) return
    cancelSubmitting.value = true
    cancelReviewAssign(cancelRow.value.assignId, cancelForm.value.reason).then(() => {
      proxy.$modal.msgSuccess('撤销成功，该任务已退出终评汇总')
      cancelOpen.value = false
      getList()
    }).finally(() => {
      cancelSubmitting.value = false
    })
  })
}

/** 打开 COI 预检弹窗 */
function handleCoiMatch() {
  matchResult.value = null
  matchForm.value = {
    expertId: undefined,
    submissionId: undefined
  }
  matchOpen.value = true
}

/** 提交 COI 预检 */
function submitMatchForm() {
  if (!matchForm.value.expertId || !matchForm.value.submissionId) {
    proxy.$modal.msgWarning('请选择专家与提报册')
    return
  }
  matchLoading.value = true
  matchCoiConflict(matchForm.value.expertId, matchForm.value.submissionId).then(response => {
    matchResult.value = response.data || {}
    matchLoading.value = false
  }).catch(() => {
    matchLoading.value = false
  })
}

getList()
initOptionSources()
</script>
