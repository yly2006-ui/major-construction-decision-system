<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">专家档案</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="专家编码" prop="expertCode">
        <el-input v-model="queryParams.expertCode" placeholder="请输入专家编码" clearable style="width: 200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="专家姓名" prop="expertName">
        <el-input v-model="queryParams.expertName" placeholder="请输入专家姓名" clearable style="width: 200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="所在单位" prop="orgName">
        <el-input v-model="queryParams.orgName" placeholder="请输入所在单位" clearable style="width: 200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="专家类型" prop="expertType">
        <el-select v-model="queryParams.expertType" placeholder="请选择专家类型" clearable style="width: 200px">
          <el-option v-for="dict in eval_expert_type" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="专家状态" prop="expertStatus">
        <el-select v-model="queryParams.expertStatus" placeholder="请选择专家状态" clearable style="width: 200px">
          <el-option v-for="dict in eval_expert_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Avatar /></el-icon></span>
        <span class="card-title">专家档案列表</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:expert:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate" v-hasPermi="['sztb:expert:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['sztb:expert:remove']">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="expertList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="专家编码" align="center" prop="expertCode" width="110" />
      <el-table-column label="专家姓名" align="center" prop="expertName" width="100" />
      <el-table-column label="所在单位" align="center" prop="orgName" :show-overflow-tooltip="true" />
      <el-table-column label="专家类型" align="center" prop="expertType" width="110">
        <template #default="scope">
          <dict-tag :options="eval_expert_type" :value="scope.row.expertType" />
        </template>
      </el-table-column>
      <el-table-column label="职称" align="center" prop="titleName" width="100" />
      <el-table-column label="专业特长" align="center" prop="specialty" :show-overflow-tooltip="true" />
      <el-table-column label="企业挂靠" align="center" min-width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.enterpriseNames || '—' }}</span>
        </template>
      </el-table-column>
      <el-table-column label="COI 关系数" align="center" width="110">
        <template #default="scope">
          <el-tag :type="(scope.row.relationCount || 0) > 0 ? 'warning' : 'info'" effect="plain">
            {{ scope.row.relationCount ?? 0 }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="COI 状态" align="center" width="110">
        <template #default="scope">
          <dict-tag v-if="scope.row.coiStatus" :options="eval_coi_status" :value="scope.row.coiStatus" />
          <span v-else>—</span>
        </template>
      </el-table-column>
      <el-table-column label="手机号" align="center" prop="phone" width="120" />
      <el-table-column label="数据来源" align="center" prop="sourceType" width="100">
        <template #default="scope">
          <dict-tag :options="eval_data_source" :value="scope.row.sourceType" />
        </template>
      </el-table-column>
      <el-table-column label="状态" align="center" prop="expertStatus" width="90">
        <template #default="scope">
          <dict-tag :options="eval_expert_status" :value="scope.row.expertStatus" />
        </template>
      </el-table-column>
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:expert:edit']">修改</el-button>
          <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:expert:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="640px" append-to-body>
      <el-form ref="expertRef" :model="form" :rules="rules" label-width="100px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="专家编码" prop="expertCode">
              <el-input v-model="form.expertCode" placeholder="留空则按 EXP-XXX 自动生成" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="专家姓名" prop="expertName">
              <el-input v-model="form.expertName" placeholder="请输入专家姓名" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="专家类型" prop="expertType">
              <el-select v-model="form.expertType" placeholder="请选择专家类型" style="width: 100%">
                <el-option v-for="dict in eval_expert_type" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="专家状态" prop="expertStatus">
              <el-select v-model="form.expertStatus" placeholder="请选择专家状态" style="width: 100%">
                <el-option v-for="dict in eval_expert_status" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="所在单位" prop="orgName">
          <el-input v-model="form.orgName" placeholder="请输入所在单位/学校" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="职称" prop="titleName">
              <el-input v-model="form.titleName" placeholder="请输入职称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="数据来源" prop="sourceType">
              <el-select v-model="form.sourceType" placeholder="请选择数据来源" style="width: 100%">
                <el-option v-for="dict in eval_data_source" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="专业特长" prop="specialty">
          <el-input v-model="form.specialty" placeholder="请输入专业特长" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" placeholder="请输入邮箱" />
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
  </div>
</template>

<script setup name="Expert">
import { listExpert, getExpert, addExpert, updateExpert, delExpert } from '@/api/sztb/expert/expert'
import { useSztbDict } from '@/utils/sztbDict'
import { Avatar } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_expert_type, eval_expert_status, eval_data_source, eval_coi_status } = useSztbDict('eval_expert_type', 'eval_expert_status', 'eval_data_source', 'eval_coi_status')

const expertList = ref([])
const open = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const multiple = ref(true)
const total = ref(0)
const title = ref('')

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    expertCode: undefined,
    expertName: undefined,
    orgName: undefined,
    expertType: undefined,
    expertStatus: undefined
  },
  rules: {
    expertName: [{ required: true, message: '专家姓名不能为空', trigger: 'blur' }],
    expertType: [{ required: true, message: '专家类型不能为空', trigger: 'change' }],
    phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }],
    email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 查询专家档案列表 */
function getList() {
  loading.value = true
  listExpert(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    expertList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    expertList.value = []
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
    expertId: undefined,
    expertCode: undefined,
    expertName: undefined,
    orgName: undefined,
    expertType: undefined,
    titleName: undefined,
    specialty: undefined,
    phone: undefined,
    email: undefined,
    sourceType: 'manual',
    expertStatus: 'active'
  }
  proxy.resetForm('expertRef')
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
  ids.value = selection.map(item => item.expertId)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  open.value = true
  title.value = '新增专家档案'
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  const expertId = row.expertId || ids.value[0]
  getExpert(expertId).then(response => {
    form.value = response.data
    open.value = true
    title.value = '修改专家档案'
  })
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['expertRef'].validate(valid => {
    if (!valid) {
      return
    }
    if (form.value.expertId !== undefined) {
      updateExpert(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addExpert(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

/** 删除按钮操作 */
function handleDelete(row) {
  const expertIds = row.expertId || ids.value
  proxy.$modal.confirm('是否确认删除专家档案编号为"' + expertIds + '"的数据项？').then(function () {
    return delExpert(expertIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

getList()
</script>
