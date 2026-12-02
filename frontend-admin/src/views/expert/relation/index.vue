<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">专家-企业关系</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="专家" prop="expertId">
        <el-select v-model="queryParams.expertId" placeholder="全部专家" clearable filterable :loading="expertOptionsLoading" style="width: 220px">
          <el-option v-for="opt in expertOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="企业名称" prop="entNameText">
        <el-input v-model="queryParams.entNameText" placeholder="请输入企业名称" clearable style="width: 200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="关系类型" prop="relationType">
        <el-select v-model="queryParams.relationType" placeholder="请选择关系类型" clearable style="width: 200px">
          <el-option v-for="dict in eval_expert_ent_rel" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Connection /></el-icon></span>
        <span class="card-title">挂靠关系列表</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:expertRelation:add']">新增</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Edit" :disabled="single" @click="handleUpdate" v-hasPermi="['sztb:expertRelation:edit']">修改</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['sztb:expertRelation:remove']">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="relationList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="专家" align="center" width="140">
        <template #default="scope">
          <span>{{ scope.row.expertName || scope.row.expertId }}</span>
          <div v-if="scope.row.expertCode" class="cell-sub">{{ scope.row.expertCode }}</div>
        </template>
      </el-table-column>
      <el-table-column label="企业" align="center" prop="entName" :show-overflow-tooltip="true">
        <template #default="scope">
          <span v-if="scope.row.entName">{{ scope.row.entName }}</span>
          <el-tag v-else-if="!scope.row.entId" type="warning" size="small">未入库</el-tag>
          <span v-else>{{ scope.row.entId }}</span>
        </template>
      </el-table-column>
      <el-table-column label="关系类型" align="center" prop="relationType" width="110">
        <template #default="scope">
          <dict-tag :options="eval_expert_ent_rel" :value="scope.row.relationType" />
        </template>
      </el-table-column>
      <el-table-column label="起始日期" align="center" prop="beginDate" width="120" />
      <el-table-column label="结束日期" align="center" prop="endDate" width="120" />
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:expertRelation:edit']">修改</el-button>
          <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:expertRelation:remove']">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="560px" append-to-body>
      <el-form ref="relationRef" :model="form" :rules="rules" label-width="100px">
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
        <el-form-item label="关联企业" prop="entId">
          <el-select
            v-model="form.entId"
            placeholder="请选择企业（未入库请选 0 并填写名称）"
            filterable
            clearable
            :loading="enterpriseOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in enterpriseOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="企业名称" prop="entNameText">
          <el-input v-model="form.entNameText" placeholder="企业未入库时必填，含曾用名" />
        </el-form-item>
        <el-form-item label="关系类型" prop="relationType">
          <el-select v-model="form.relationType" placeholder="请选择关系类型" style="width: 100%">
            <el-option v-for="dict in eval_expert_ent_rel" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="起始日期" prop="beginDate">
              <el-date-picker v-model="form.beginDate" type="date" value-format="YYYY-MM-DD" placeholder="请选择起始日期" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="结束日期" prop="endDate">
              <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" placeholder="请选择结束日期" style="width: 100%" />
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

<script setup name="ExpertRelation">
import { listExpertRelation, getExpertRelation, addExpertRelation, updateExpertRelation, delExpertRelation } from '@/api/sztb/expert/expertRelation'
import { useSztbDict } from '@/utils/sztbDict'
import {
  loadExpertOptions as fetchExpertOptions,
  loadEnterpriseOptions as fetchEnterpriseOptions
} from '@/utils/optionSources'
import { Connection } from '@element-plus/icons-vue'

const { proxy } = getCurrentInstance()
const { eval_expert_ent_rel } = useSztbDict('eval_expert_ent_rel')

/* 专家 / 企业下拉（原为裸 ID 上下选） */
const expertOptions = ref([])
const expertOptionsLoading = ref(false)
const enterpriseOptions = ref([])
const enterpriseOptionsLoading = ref(false)

function initOptionSources() {
  expertOptionsLoading.value = true
  fetchExpertOptions().then(list => { expertOptions.value = list }).finally(() => { expertOptionsLoading.value = false })
  enterpriseOptionsLoading.value = true
  fetchEnterpriseOptions().then(list => {
    // 补一行「未入库企业」哨兵值 0，对应后端 entId=0 + entNameText 的口径
    enterpriseOptions.value = [{ value: 0, label: '未入库企业（填 0，需填名称）' }, ...list]
  }).finally(() => { enterpriseOptionsLoading.value = false })
}

const relationList = ref([])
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
    expertId: undefined,
    entNameText: undefined,
    relationType: undefined
  },
  rules: {
    expertId: [{ required: true, message: '专家不能为空', trigger: 'change' }],
    relationType: [{ required: true, message: '关系类型不能为空', trigger: 'change' }],
    entNameText: [{
      validator: function (rule, value, callback) {
        if (Number(form.value.entId) === 0 && !value) {
          callback(new Error('企业未入库时企业名称必填'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 查询专家企业关系列表 */
function getList() {
  loading.value = true
  listExpertRelation(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    relationList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    relationList.value = []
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
    id: undefined,
    expertId: undefined,
    entId: 0,
    entNameText: undefined,
    relationType: undefined,
    beginDate: undefined,
    endDate: undefined
  }
  proxy.resetForm('relationRef')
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
  ids.value = selection.map(item => item.id)
  single.value = selection.length !== 1
  multiple.value = !selection.length
}

/** 新增按钮操作 */
function handleAdd() {
  reset()
  open.value = true
  title.value = '新增专家企业关系'
}

/** 修改按钮操作 */
function handleUpdate(row) {
  reset()
  const id = row.id || ids.value[0]
  getExpertRelation(id).then(response => {
    form.value = response.data
    open.value = true
    title.value = '修改专家企业关系'
  })
}

/** 提交按钮 */
function submitForm() {
  proxy.$refs['relationRef'].validate(valid => {
    if (!valid) {
      return
    }
    if (form.value.id !== undefined) {
      updateExpertRelation(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addExpertRelation(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

/** 删除按钮操作 */
function handleDelete(row) {
  const delIds = row.id || ids.value
  proxy.$modal.confirm('是否确认删除专家企业关系编号为"' + delIds + '"的数据项？').then(function () {
    return delExpertRelation(delIds)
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
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.6;
}

.cell-sub {
  font-size: 12px;
  color: var(--el-text-color-secondary);
  line-height: 1.4;
}
</style>
