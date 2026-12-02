<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">参数配置</h2>
      </div>
    </div>

    <div class="page-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Setting /></el-icon></span>
        <span class="card-title">参数配置</span>
      </div>
      <el-tabs v-model="activeTab" class="param-tabs">
      <el-tab-pane label="参数定义" name="def">
        <el-form :model="defQuery" ref="defQueryRef" :inline="true" class="filter-card">
          <el-form-item label="参数键" prop="paramKey">
            <el-input v-model="defQuery.paramKey" placeholder="请输入参数键（模糊）" clearable style="width: 200px" @keyup.enter="getDefList" />
          </el-form-item>
          <el-form-item label="参数名称" prop="paramName">
            <el-input v-model="defQuery.paramName" placeholder="请输入参数名称（模糊）" clearable style="width: 200px" @keyup.enter="getDefList" />
          </el-form-item>
          <el-form-item label="参数组" prop="paramGroup">
            <el-select v-model="defQuery.paramGroup" placeholder="请选择参数组" clearable style="width: 180px">
              <el-option v-for="dict in eval_param_group" :key="dict.value" :label="dict.label" :value="dict.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="defQuery.status" placeholder="请选择状态" clearable style="width: 140px">
              <el-option label="正常" value="0" />
              <el-option label="停用" value="1" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="getDefList">搜索</el-button>
            <el-button icon="Refresh" @click="resetDefQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="Plus" @click="handleDefAdd" v-hasPermi="['sztb:param:add']">新增</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="success" plain icon="Edit" :disabled="defSingle" @click="handleDefUpdate" v-hasPermi="['sztb:param:edit']">修改</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="danger" plain icon="Delete" :disabled="defMultiple" @click="handleDefDelete" v-hasPermi="['sztb:param:remove']">删除</el-button>
          </el-col>
        </el-row>

        <el-table v-loading="defLoading" :data="defList" @selection-change="handleDefSelectionChange">
          <el-table-column type="selection" width="55" align="center" />
          <el-table-column label="序号" type="index" :index="seqIndex(defQuery)" align="center" width="70" />
          <el-table-column label="参数组" align="center" prop="paramGroup" width="130">
            <template #default="scope">
              <dict-tag :options="eval_param_group" :value="scope.row.paramGroup" />
            </template>
          </el-table-column>
          <el-table-column label="参数键" align="center" prop="paramKey" width="230" />
          <el-table-column label="参数名称" align="center" prop="paramName" :show-overflow-tooltip="true" />
          <el-table-column label="值类型" align="center" prop="valueType" width="100">
            <template #default="scope">
              <dict-tag :options="eval_param_value_type" :value="scope.row.valueType" />
            </template>
          </el-table-column>
          <el-table-column label="默认值" align="center" prop="defaultValue" width="120" />
          <el-table-column label="单位" align="center" prop="unit" width="80" />
          <el-table-column label="变更级别" align="center" prop="changeLevel" width="100">
            <template #default="scope">
              <el-tag v-if="scope.row.changeLevel === 2" type="warning" size="small">敏感</el-tag>
              <el-tag v-else type="info" size="small">普通</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" align="center" prop="status" width="90">
            <template #default="scope">
              <el-tag v-if="scope.row.status === '0'" type="success" size="small">正常</el-tag>
              <el-tag v-else type="info" size="small">停用</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
            <template #default="scope">
              <el-button link type="primary" icon="Edit" @click="handleDefUpdate(scope.row)" v-hasPermi="['sztb:param:edit']">修改</el-button>
              <el-button link type="primary" icon="Delete" @click="handleDefDelete(scope.row)" v-hasPermi="['sztb:param:remove']">删除</el-button>
            </template>
          </el-table-column>
        </el-table>

        <pagination v-show="defTotal > 0" :total="defTotal" v-model:page="defQuery.pageNum" v-model:limit="defQuery.pageSize" @pagination="getDefList" />
      </el-tab-pane>

      <el-tab-pane label="参数值" name="value">
        <el-form :model="queryParams" ref="queryRef" :inline="true" class="filter-card">
          <el-form-item label="参数键" prop="paramKey">
            <el-input v-model="queryParams.paramKey" placeholder="请输入参数键" clearable style="width: 200px" @keyup.enter="getValueList" />
          </el-form-item>
          <el-form-item label="参数ID" prop="paramId">
            <el-select v-model="queryParams.paramId" placeholder="全部参数" clearable filterable style="width: 220px">
              <el-option v-for="d in defList" :key="d.paramId" :label="`${d.paramName || d.paramKey}（#${d.paramId}）`" :value="d.paramId" />
            </el-select>
          </el-form-item>
          <el-form-item label="学年" prop="yearId">
            <el-select v-model="queryParams.yearId" placeholder="全部学年" clearable filterable style="width: 180px">
              <el-option v-for="b in batchSelectOptions" :key="'y' + b.value" :label="b.value === 0 ? '0 · 全局' : (b.raw && b.raw.yearCode) || b.label" :value="b.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="批次" prop="batchId">
            <el-select v-model="queryParams.batchId" placeholder="全部批次" clearable filterable style="width: 220px">
              <el-option v-for="b in batchSelectOptions" :key="'b' + b.value" :label="b.value === 0 ? '0 · 不绑定' : b.label" :value="b.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="当前生效" prop="isCurrent">
            <el-select v-model="queryParams.isCurrent" placeholder="请选择" clearable style="width: 130px">
              <el-option label="是" value="1" />
              <el-option label="否" value="0" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" icon="Search" @click="getValueList">搜索</el-button>
            <el-button icon="Refresh" @click="resetQuery">重置</el-button>
          </el-form-item>
        </el-form>

        <el-row :gutter="10" class="mb8">
          <el-col :span="1.5">
            <el-button type="primary" plain icon="Edit" @click="handleChangeValue" v-hasPermi="['sztb:param:change']">变更参数值</el-button>
          </el-col>
          <el-col :span="1.5">
            <el-button type="info" plain icon="Clock" @click="handleHistory">版本历史</el-button>
          </el-col>
          <right-toolbar v-model:showSearch="showSearch" @queryTable="getValueList"></right-toolbar>
        </el-row>

        <el-table v-loading="valueLoading" :data="valueList">
          <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
          <el-table-column label="参数键" align="center" prop="paramKey" width="230" />
          <el-table-column label="学年" align="center" width="130">
            <template #default="scope">
              <span v-if="scope.row.yearName">{{ scope.row.yearName }}</span>
              <el-tag v-else-if="!Number(scope.row.yearId)" type="info" size="small">全局兜底</el-tag>
              <span v-else>{{ scope.row.yearId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="批次" align="center" width="180" :show-overflow-tooltip="true">
            <template #default="scope">
              <span v-if="scope.row.batchName">{{ scope.row.batchName }}</span>
              <el-tag v-else-if="!Number(scope.row.batchId)" type="info" size="small">不绑定批次</el-tag>
              <span v-else>{{ scope.row.batchId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="参数值" align="center" prop="paramValue" width="140" />
          <el-table-column label="版本" align="center" prop="paramVersion" width="100" />
          <el-table-column label="生效时间" align="center" prop="effectiveFrom" width="160" />
          <el-table-column label="失效时间" align="center" prop="effectiveTo" width="160" />
          <el-table-column label="当前生效" align="center" prop="isCurrent" width="100">
            <template #default="scope">
              <el-tag v-if="scope.row.isCurrent === '1'" type="success" size="small">生效中</el-tag>
              <el-tag v-else type="info" size="small">已退役</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="变更理由" align="center" prop="changeReason" :show-overflow-tooltip="true" />
          <el-table-column label="变更时间" align="center" prop="changeTime" width="160" />
        </el-table>

        <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getValueList" />
      </el-tab-pane>
    </el-tabs>
    </div>

    <el-dialog :title="title" v-model="open" width="640px" append-to-body>
      <el-form ref="defRef" :model="form" :rules="rules" label-width="110px">
        <el-row>
          <el-col :span="12">
            <el-form-item label="参数键" prop="paramKey">
              <el-input v-model="form.paramKey" :disabled="form.paramId !== undefined" placeholder="如 weights.ruleScoreWeight" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="参数名称" prop="paramName">
              <el-input v-model="form.paramName" placeholder="请输入参数名称" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="参数组" prop="paramGroup">
              <el-select v-model="form.paramGroup" placeholder="请选择参数组" style="width: 100%">
                <el-option v-for="dict in eval_param_group" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="值类型" prop="valueType">
              <el-select v-model="form.valueType" placeholder="请选择值类型" style="width: 100%">
                <el-option v-for="dict in eval_param_value_type" :key="dict.value" :label="dict.label" :value="dict.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="默认值" prop="defaultValue">
              <el-input v-model="form.defaultValue" placeholder="请输入默认值" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="单位" prop="unit">
              <el-input v-model="form.unit" placeholder="请输入单位" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row>
          <el-col :span="12">
            <el-form-item label="变更级别" prop="changeLevel">
              <el-select v-model="form.changeLevel" placeholder="请选择变更级别" style="width: 100%">
                <el-option label="普通" :value="1" />
                <el-option label="敏感" :value="2" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="status">
              <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
                <el-option label="正常" value="0" />
                <el-option label="停用" value="1" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="参数说明" prop="description">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="请输入参数说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitForm">确 定</el-button>
          <el-button @click="cancel">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="变更参数值" v-model="changeOpen" width="580px" append-to-body>
      <el-form ref="changeRef" :model="changeForm" :rules="changeRules" label-width="110px">
        <el-form-item label="参数键" prop="paramKey">
          <el-input v-model="changeForm.paramKey" placeholder="如 weights.ruleScoreWeight" />
        </el-form-item>
        <el-row>
          <el-col :span="12">
            <el-form-item label="学年" prop="yearId">
              <el-select v-model="changeForm.yearId" placeholder="0 · 全局" clearable filterable style="width: 100%">
                <el-option v-for="b in batchSelectOptions" :key="'cy' + b.value" :label="b.value === 0 ? '0 · 全局' : (b.raw && b.raw.yearCode) || b.label" :value="b.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="批次" prop="batchId">
              <el-select v-model="changeForm.batchId" placeholder="0 · 不绑定" clearable filterable style="width: 100%">
                <el-option v-for="b in batchSelectOptions" :key="'cb' + b.value" :label="b.value === 0 ? '0 · 不绑定' : b.label" :value="b.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="新参数值" prop="paramValue">
          <el-input v-model="changeForm.paramValue" placeholder="请输入新的参数值" />
        </el-form-item>
        <el-form-item label="变更理由" prop="changeReason">
          <el-input v-model="changeForm.changeReason" type="textarea" :rows="3" placeholder="请填写变更理由" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitChangeForm">确 定</el-button>
          <el-button @click="changeOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="参数版本历史" v-model="historyOpen" width="860px" append-to-body>
      <el-form :inline="true">
        <el-form-item label="参数键">
          <el-input v-model="historyKey" placeholder="如 weights.ruleScoreWeight" style="width: 260px" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" icon="Search" :loading="historyLoading" @click="loadHistory">查询</el-button>
        </el-form-item>
      </el-form>
      <el-table v-loading="historyLoading" :data="historyList" size="small" border>
        <el-table-column label="序号" type="index" align="center" width="70" />
        <el-table-column label="学年" align="center" width="130">
          <template #default="scope">
            <span v-if="scope.row.yearName">{{ scope.row.yearName }}</span>
            <el-tag v-else-if="!Number(scope.row.yearId)" type="info" size="small">全局兜底</el-tag>
            <span v-else>{{ scope.row.yearId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="批次" align="center" width="180" :show-overflow-tooltip="true">
          <template #default="scope">
            <span v-if="scope.row.batchName">{{ scope.row.batchName }}</span>
            <el-tag v-else-if="!Number(scope.row.batchId)" type="info" size="small">不绑定批次</el-tag>
            <span v-else>{{ scope.row.batchId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="参数值" align="center" prop="paramValue" width="130" />
        <el-table-column label="版本" align="center" prop="paramVersion" width="100" />
        <el-table-column label="当前生效" align="center" prop="isCurrent" width="100">
          <template #default="scope">
            <el-tag v-if="scope.row.isCurrent === '1'" type="success" size="small">生效中</el-tag>
            <el-tag v-else type="info" size="small">已退役</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="变更人" align="center" width="100">
          <template #default="scope">
            <span>{{ scope.row.changeUserName || scope.row.changeUserId || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="变更理由" align="center" prop="changeReason" :show-overflow-tooltip="true" />
        <el-table-column label="变更时间" align="center" prop="changeTime" width="160" />
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup name="EvalParam">
import { Setting } from '@element-plus/icons-vue'
import { listParamDef, getParamDef, addParamDef, updateParamDef, delParamDef, listParamValue, listParamValueHistory, changeParamValue } from '@/api/sztb/support/evalParam'
import { useSztbDict } from '@/utils/sztbDict'
import { loadBatchOptions } from '@/utils/optionSources'

const { proxy } = getCurrentInstance()
const { eval_param_group, eval_param_value_type } = useSztbDict('eval_param_group', 'eval_param_value_type')

/* 批次下拉（参数值查询 / 变更参数值弹窗）：
 * yearId、batchId 允许为 0（0 = 全局 / 不绑定），故在批次选项前额外补一条 0 的哨兵项。
 */
const batchOptions = ref([])

function initOptionSources() {
  loadBatchOptions().then(list => { batchOptions.value = list })
}

/** 批次选择项（含 0 哨兵） */
const batchSelectOptions = computed(() => [
  { value: 0, label: '0 · 全局 / 不绑定' },
  ...batchOptions.value
])

const activeTab = ref('def')

const defList = ref([])
const valueList = ref([])
const historyList = ref([])
const open = ref(false)
const changeOpen = ref(false)
const historyOpen = ref(false)
const defLoading = ref(true)
const valueLoading = ref(true)
const historyLoading = ref(false)
const showSearch = ref(true)
const defIds = ref([])
const defSingle = ref(true)
const defMultiple = ref(true)
const defTotal = ref(0)
const total = ref(0)
const title = ref('')
const historyKey = ref('')

const data = reactive({
  form: {},
  changeForm: {},
  defQuery: {
    pageNum: 1,
    pageSize: 10,
    paramKey: undefined,
    paramName: undefined,
    paramGroup: undefined,
    status: undefined
  },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    paramKey: undefined,
    paramId: undefined,
    yearId: undefined,
    batchId: undefined,
    isCurrent: undefined
  },
  rules: {
    paramKey: [{ required: true, message: '参数键不能为空', trigger: 'blur' }],
    paramName: [{ required: true, message: '参数名称不能为空', trigger: 'blur' }],
    paramGroup: [{ required: true, message: '参数组不能为空', trigger: 'change' }],
    valueType: [{ required: true, message: '值类型不能为空', trigger: 'change' }]
  },
  changeRules: {
    paramKey: [{ required: true, message: '参数键不能为空', trigger: 'blur' }],
    paramValue: [{ required: true, message: '新参数值不能为空', trigger: 'blur' }],
    changeReason: [{ required: true, message: '变更理由不能为空', trigger: 'blur' }]
  }
})

const { defQuery, queryParams, form, changeForm, rules, changeRules } = toRefs(data)

/** 查询参数定义列表 */
function getDefList() {
  defLoading.value = true
  listParamDef(defQuery.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    defList.value = page.rows || []
    defTotal.value = page.total || 0
    defLoading.value = false
  }).catch(() => {
    defList.value = []
    defTotal.value = 0
    defLoading.value = false
  })
}

/** 查询参数值列表 */
function getValueList() {
  valueLoading.value = true
  listParamValue(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    valueList.value = page.rows || []
    total.value = page.total || 0
    valueLoading.value = false
  }).catch(() => {
    valueList.value = []
    total.value = 0
    valueLoading.value = false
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
    paramId: undefined,
    paramKey: undefined,
    paramName: undefined,
    paramGroup: undefined,
    valueType: undefined,
    defaultValue: undefined,
    unit: undefined,
    changeLevel: 1,
    status: '0',
    description: undefined
  }
  proxy.resetForm('defRef')
}

/** 重置参数定义查询条件 */
function resetDefQuery() {
  proxy.resetForm('defQueryRef')
  defQuery.value.pageNum = 1
  getDefList()
}

/** 重置参数值查询条件 */
function resetQuery() {
  proxy.resetForm('queryRef')
  queryParams.value.pageNum = 1
  getValueList()
}

/** 参数定义多选框选中数据 */
function handleDefSelectionChange(selection) {
  defIds.value = selection.map(item => item.paramId)
  defSingle.value = selection.length !== 1
  defMultiple.value = !selection.length
}

/** 新增参数定义 */
function handleDefAdd() {
  reset()
  open.value = true
  title.value = '新增参数定义'
}

/** 修改参数定义 */
function handleDefUpdate(row) {
  reset()
  const paramId = row.paramId || defIds.value[0]
  getParamDef(paramId).then(response => {
    form.value = response.data
    open.value = true
    title.value = '修改参数定义'
  })
}

/** 提交参数定义 */
function submitForm() {
  proxy.$refs['defRef'].validate(valid => {
    if (!valid) {
      return
    }
    if (form.value.paramId !== undefined) {
      updateParamDef(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getDefList()
      })
    } else {
      addParamDef(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getDefList()
      })
    }
  })
}

/** 删除参数定义 */
function handleDefDelete(row) {
  const paramIds = row.paramId || defIds.value
  proxy.$modal.confirm('是否确认删除参数定义编号为"' + paramIds + '"的数据项？').then(function () {
    return delParamDef(paramIds)
  }).then(() => {
    getDefList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

/** 打开变更参数值弹窗 */
function handleChangeValue() {
  changeForm.value = {
    paramKey: queryParams.value.paramKey,
    yearId: 0,
    batchId: 0,
    paramValue: undefined,
    changeReason: undefined
  }
  changeOpen.value = true
  proxy.resetForm('changeRef')
}

/** 提交变更参数值 */
function submitChangeForm() {
  proxy.$refs['changeRef'].validate(valid => {
    if (!valid) {
      return
    }
    changeParamValue(changeForm.value).then(() => {
      proxy.$modal.msgSuccess('参数值已变更')
      changeOpen.value = false
      getValueList()
    })
  })
}

/** 打开版本历史弹窗 */
function handleHistory() {
  historyList.value = []
  historyKey.value = queryParams.value.paramKey || ''
  historyOpen.value = true
}

/** 查询参数版本历史 */
function loadHistory() {
  if (!historyKey.value) {
    proxy.$modal.msgWarning('请填写参数键')
    return
  }
  historyLoading.value = true
  listParamValueHistory({ paramKey: historyKey.value }).then(response => {
    historyList.value = response.data || []
    historyLoading.value = false
  }).catch(() => {
    historyLoading.value = false
  })
}

getDefList()
getValueList()
initOptionSources()
</script>

<style lang="scss" scoped>
.param-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 16px;
  }
}
</style>
