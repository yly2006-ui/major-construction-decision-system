<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">评分管理</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="评审任务" prop="assignId">
        <el-select
          v-model="queryParams.assignId"
          placeholder="请选择评审任务"
          clearable
          filterable
          :loading="assignOptionsLoading"
          style="width: 220px"
        >
          <el-option v-for="opt in assignOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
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
      <el-form-item label="评分状态" prop="scoreStatus">
        <el-select v-model="queryParams.scoreStatus" placeholder="请选择评分状态" clearable style="width: 150px">
          <el-option v-for="dict in eval_score_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Star /></el-icon></span>
        <span class="card-title">评分列表</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:score:add']">新增评分</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate" v-hasPermi="['sztb:score:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="CircleCheck" :disabled="single" @click="handleSubmit" v-hasPermi="['sztb:score:submit']">提交锁定</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['sztb:score:remove']">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="scoreList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="评审任务" align="center" prop="assignId" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ assignLabel(scope.row.assignId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="专家" align="center" width="140" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.expertName || expertLabel(scope.row.expertId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="专业" align="center" width="140" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.majorName || majorLabel(scope.row.majorId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="批次" align="center" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.batchName || batchLabel(scope.row.batchId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="总档" align="center" prop="totalLevel" width="80">
        <template #default="scope">
          <el-tag type="primary" size="small">{{ scope.row.totalLevel }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="总体评价" align="center" prop="overallJudge" width="110" />
      <el-table-column label="评语" align="center" prop="commentText" :show-overflow-tooltip="true" />
      <el-table-column label="材料完整" align="center" prop="materialFullFlag" width="90">
        <template #default="scope">
          <el-tag v-if="scope.row.materialFullFlag === '1'" type="success" size="small">完整</el-tag>
          <el-tag v-else type="warning" size="small">不完整</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="评分状态" align="center" prop="scoreStatus" width="100">
        <template #default="scope">
          <dict-tag :options="eval_score_status" :value="scope.row.scoreStatus" />
        </template>
      </el-table-column>
      <el-table-column label="离群" align="center" prop="isOutlierFlag" width="80">
        <template #default="scope">
          <el-tag v-if="scope.row.isOutlierFlag === '1'" type="danger" size="small">是</el-tag>
          <el-tag v-else type="info" size="small">否</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="提交时间" align="center" prop="submitTime" width="160" />
      <el-table-column label="操作" align="center" width="180" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="View" @click="handleDetail(scope.row)">明细</el-button>
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:score:edit']">修改</el-button>
          <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:score:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="760px" append-to-body>
      <el-form ref="scoreRef" :model="form" :rules="rules" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="评审任务" prop="assignId">
              <el-select
                v-model="form.assignId"
                placeholder="请选择评审任务"
                filterable
                clearable
                :loading="assignOptionsLoading"
                style="width: 100%"
              >
                <el-option v-for="opt in assignOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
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
                style="width: 100%"
              >
                <el-option v-for="opt in submissionOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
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
              >
                <el-option v-for="opt in majorOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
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
              >
                <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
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

        <el-divider content-position="left">五维锚点评分</el-divider>
        <el-table :data="form.dims" size="small" border>
          <el-table-column label="评分维度" width="140">
            <template #default="scope">
              <dict-tag :options="eval_ability_dim" :value="scope.row.dimCode" />
            </template>
          </el-table-column>
          <el-table-column label="锚点档位（1-5）" width="200" align="center">
            <template #default="scope">
              <el-rate v-model="scope.row.anchorLevel" :max="5" show-score score-template="{value} 档" />
            </template>
          </el-table-column>
          <el-table-column label="打分理由">
            <template #default="scope">
              <el-input v-model="scope.row.reasonText" placeholder="请填写该维度的打分理由" />
            </template>
          </el-table-column>
        </el-table>

        <el-divider content-position="left">总体评价</el-divider>
        <el-row>
          <el-col :span="12">
            <el-form-item label="总档" prop="totalLevel">
              <el-input v-model="form.totalLevel" disabled placeholder="由服务端按权重计算" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="总体评价" prop="overallJudge">
              <el-input v-model="form.overallJudge" placeholder="请输入总体评价" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="评语" prop="commentText">
          <el-input v-model="form.commentText" type="textarea" :rows="3" placeholder="评语需满足 score.commentMinLength 规定的最少字数" />
        </el-form-item>
        <el-form-item label="材料引用" prop="commentRef">
          <el-input v-model="form.commentRef" placeholder="材料引用的页码或附件名，选填" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="材料完整" prop="materialFullFlag">
              <el-select v-model="form.materialFullFlag" placeholder="请选择" style="width: 100%">
                <el-option label="完整" value="1" />
                <el-option label="不完整" value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="量表版本" prop="scaleVersion">
              <el-input v-model="form.scaleVersion" placeholder="请输入量表版本" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="签名" prop="signName">
              <el-input v-model="form.signName" placeholder="请输入签名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="签名单位" prop="signOrg">
              <el-input v-model="form.signOrg" placeholder="请输入签名单位" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="评分明细" v-model="detailOpen" width="680px" append-to-body>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="评分ID">{{ detail.scoreId }}</el-descriptions-item>
        <el-descriptions-item label="评审任务ID">{{ detail.assignId }}</el-descriptions-item>
        <el-descriptions-item label="专家">{{ detail.expertName || detail.expertId }}</el-descriptions-item>
        <el-descriptions-item label="专业">{{ detail.majorName || detail.majorId }}</el-descriptions-item>
        <el-descriptions-item label="批次">{{ detail.batchName || detail.batchId }}</el-descriptions-item>
        <el-descriptions-item label="总档">{{ detail.totalLevel }}</el-descriptions-item>
        <el-descriptions-item label="总体评价">{{ detail.overallJudge }}</el-descriptions-item>
        <el-descriptions-item label="评分状态">
          <dict-tag :options="eval_score_status" :value="detail.scoreStatus" />
        </el-descriptions-item>
        <el-descriptions-item label="提交时间">{{ detail.submitTime }}</el-descriptions-item>
        <el-descriptions-item label="评语" :span="2">{{ detail.commentText }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="detail.dims" size="small" border style="margin-top: 12px">
        <el-table-column label="评分维度" align="center" width="130">
          <template #default="scope">
            <dict-tag :options="eval_ability_dim" :value="scope.row.dimCode" />
          </template>
        </el-table-column>
        <el-table-column label="锚点档位" align="center" prop="anchorLevel" width="110" />
        <el-table-column label="打分理由" align="center" prop="reasonText" :show-overflow-tooltip="true" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup name="ExpertScore">
import { listScore, getScore, addScore, updateScore, submitScore, delScore } from '@/api/sztb/expert/score'
import { useSztbDict } from '@/utils/sztbDict'
import {
  loadAssignOptions as fetchAssignOptions,
  loadSubmissionOptions as fetchSubmissionOptions,
  loadMajorOptions as fetchMajorOptions,
  loadBatchOptions as fetchBatchOptions,
  loadExpertOptions as fetchExpertOptions
} from '@/utils/optionSources'
import { Star } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_score_status, eval_ability_dim } = useSztbDict('eval_score_status', 'eval_ability_dim')

/* ---------------- 下拉选项数据源 ---------------- *
 * 原「评审任务ID / 提报册ID / 专业ID / 批次ID / 专家ID」均为裸 ID 上下选，现统一改下拉。
 */
const assignOptions = ref([])
const assignOptionsLoading = ref(false)
const submissionOptions = ref([])
const submissionOptionsLoading = ref(false)
const majorOptions = ref([])
const majorOptionsLoading = ref(false)
const batchOptions = ref([])
const batchOptionsLoading = ref(false)
const expertOptions = ref([])
const expertOptionsLoading = ref(false)

function initOptionSources() {
  assignOptionsLoading.value = true
  fetchAssignOptions().then(list => { assignOptions.value = list }).finally(() => { assignOptionsLoading.value = false })

  submissionOptionsLoading.value = true
  fetchSubmissionOptions().then(list => { submissionOptions.value = list }).finally(() => { submissionOptionsLoading.value = false })

  majorOptionsLoading.value = true
  fetchMajorOptions().then(list => { majorOptions.value = list }).finally(() => { majorOptionsLoading.value = false })

  batchOptionsLoading.value = true
  fetchBatchOptions().then(list => { batchOptions.value = list }).finally(() => { batchOptionsLoading.value = false })

  expertOptionsLoading.value = true
  fetchExpertOptions().then(list => { expertOptions.value = list }).finally(() => { expertOptionsLoading.value = false })
}

/* ID → 名称显示（查不到退回 #ID，不编名字） */
function assignLabel(assignId) {
  if (assignId === null || assignId === undefined || assignId === '') return '—'
  const hit = assignOptions.value.find(o => o.value === assignId)
  return hit ? hit.label : `分配单 #${assignId}`
}
function expertLabel(expertId) {
  if (expertId === null || expertId === undefined || expertId === '') return '—'
  const hit = expertOptions.value.find(o => o.value === expertId)
  return hit ? hit.label : `专家 #${expertId}`
}
function majorLabel(majorId) {
  if (majorId === null || majorId === undefined || majorId === '') return '—'
  const hit = majorOptions.value.find(o => o.value === majorId)
  return hit ? hit.label : `#${majorId}`
}
function batchLabel(batchId) {
  if (batchId === null || batchId === undefined || batchId === '') return '—'
  const hit = batchOptions.value.find(o => o.value === batchId)
  return hit ? hit.label : `#${batchId}`
}

const DIM_CODES = ['faculty', 'course', 'training', 'enterprise', 'cost']

const scoreList = ref([])
const open = ref(false)
const detailOpen = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref('')
const detail = ref({})

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    assignId: undefined,
    expertId: undefined,
    batchId: undefined,
    majorId: undefined,
    scoreStatus: undefined
  },
  rules: {
    assignId: [{ required: true, message: '评审任务不能为空', trigger: 'change' }],
    expertId: [{ required: true, message: '专家不能为空', trigger: 'change' }],
    majorId: [{ required: true, message: '专业不能为空', trigger: 'change' }],
    commentText: [{ required: true, message: '评语不能为空', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 构造五维空明细 */
function buildEmptyDims() {
  return DIM_CODES.map(function (code) {
    return { dimCode: code, anchorLevel: 3, reasonText: undefined }
  })
}

/** 查询专家评分列表 */
function getList() {
  loading.value = true
  listScore(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    scoreList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    scoreList.value = []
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
    scoreId: undefined,
    assignId: undefined,
    submissionId: undefined,
    majorId: undefined,
    batchId: undefined,
    expertId: undefined,
    scaleVersion: undefined,
    totalLevel: undefined,
    overallJudge: undefined,
    commentText: undefined,
    commentRef: undefined,
    materialFullFlag: '1',
    signName: undefined,
    signOrg: undefined,
    dims: buildEmptyDims()
  }
  proxy.resetForm('scoreRef')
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
  ids.value = selection.map(item => item.scoreId)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  open.value = true
  title.value = '新增专家评分'
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  const scoreId = row.scoreId || ids.value[0]
  getScore(scoreId).then(response => {
    const data = response.data || {}
    data.dims = data.dims && data.dims.length ? data.dims : buildEmptyDims()
    form.value = data
    open.value = true
    title.value = '修改专家评分'
  })
}

/** 查看评分明细 */
function handleDetail(row) {
  getScore(row.scoreId).then(response => {
    detail.value = response.data || {}
    detailOpen.value = true
  })
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['scoreRef'].validate(valid => {
    if (!valid) {
      return
    }
    if (form.value.scoreId !== undefined) {
      updateScore(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addScore(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

/** 提交评分（锁定） */
function handleSubmit(row) {
  const scoreId = row.scoreId || ids.value[0]
  proxy.$modal.confirm('提交后评分将锁定且不可修改，是否继续？').then(function () {
    return submitScore(scoreId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('提交成功')
  }).catch(() => {})
}

/** 删除按钮操作 */
function handleDelete(row) {
  const scoreIds = row.scoreId || ids.value
  proxy.$modal.confirm('是否确认删除专家评分编号为"' + scoreIds + '"的数据项？').then(function () {
    return delScore(scoreIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

getList()
initOptionSources()
</script>

<style lang="scss" scoped>
.form-tip {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}
</style>
