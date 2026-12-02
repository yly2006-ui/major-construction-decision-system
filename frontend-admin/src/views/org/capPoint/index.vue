<!-- 能力点主数据（模块 02 组织与主数据）
     接口契约：
       GET    /sztb/org/capPoint/list      权限 sztb:capPoint:list   分页列表（A 线：res.rows）
       GET    /sztb/org/capPoint/{capId}   权限 sztb:capPoint:query  详情
       POST   /sztb/org/capPoint           权限 sztb:capPoint:add    新增
       PUT    /sztb/org/capPoint           权限 sztb:capPoint:edit   修改
       DELETE /sztb/org/capPoint/{capId}   权限 sztb:capPoint:remove 删除（逻辑删）
     后端菜单 menu_id=2212（visible=0，侧边栏不显示，入口走 roleMenu.js 顶栏矩阵）。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">能力点主数据</h2>
      </div>
    </div>
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="90px"  class="page-card filter-card">
      <el-form-item label="能力点编码" prop="capCode">
        <el-input v-model="queryParams.capCode" placeholder="请输入能力点编码" clearable style="width: 160px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="能力点名称" prop="capName">
        <el-input v-model="queryParams.capName" placeholder="请输入能力点名称" clearable style="width: 190px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="所属专业" prop="majorId">
        <el-select v-model="queryParams.majorId" placeholder="全部" clearable filterable style="width: 190px">
          <el-option label="公共（不限专业）" :value="0" />
          <el-option v-for="item in majorOptions" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
        </el-select>
      </el-form-item>
      <el-form-item label="能力类型" prop="capType">
        <el-select v-model="queryParams.capType" placeholder="全部" clearable style="width: 140px">
          <el-option v-for="dict in eval_cap_type" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Aim /></el-icon></span>
        <span class="card-title">能力点主数据</span>
        <!-- <span class="card-head-extra">共 {{ total }} 个能力点</span> -->
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:capPoint:add']">新增</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="capPointList">
        <!-- <el-table-column label="能力点ID" align="center" prop="capId" width="100" /> -->
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="能力点编码" align="center" prop="capCode" width="130" />
        <el-table-column label="能力点名称" align="left" prop="capName" min-width="200" :show-overflow-tooltip="true" />
        <el-table-column label="能力类型" align="center" width="120">
          <template #default="scope">
            <dict-tag :options="eval_cap_type" :value="scope.row.capType" />
          </template>
        </el-table-column>
        <el-table-column label="所属专业" align="left" min-width="160" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ majorName(scope.row.majorId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="来源" align="center" width="110">
          <template #default="scope">
            <dict-tag :options="eval_data_source" :value="scope.row.sourceType" />
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" width="90">
          <template #default="scope">
            <dict-tag :options="sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:capPoint:edit']">修改</el-button>
            <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:capPoint:remove']">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">暂无能力点数据</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="640px" append-to-body>
      <el-form ref="capPointRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="能力点编码" prop="capCode">
          <el-input v-model="form.capCode" placeholder="如 CAP-DEV-01" maxlength="32" />
        </el-form-item>
        <el-form-item label="能力点名称" prop="capName">
          <el-input v-model="form.capName" placeholder="如 嵌入式固件设计与联调" maxlength="150" />
        </el-form-item>
        <el-form-item label="能力类型" prop="capType">
          <el-select v-model="form.capType" placeholder="请选择能力类型" clearable style="width: 100%">
            <el-option v-for="dict in eval_cap_type" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="所属专业" prop="majorId">
          <el-select v-model="form.majorId" placeholder="请选择所属专业" filterable clearable style="width: 100%">
            <el-option label="公共（不限专业）" :value="0" />
            <el-option v-for="item in majorOptions" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源" prop="sourceType">
          <el-select v-model="form.sourceType" placeholder="请选择来源" clearable style="width: 100%">
            <el-option v-for="dict in eval_data_source" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
            <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="选填" />
        </el-form-item>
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

<script setup name="OrgCapPoint">
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { Aim } from '@element-plus/icons-vue'
import { listCapPoint, getCapPoint, addCapPoint, updateCapPoint, delCapPoint } from '@/api/sztb/org/capPoint'
import { listMajor } from '@/api/sztb/org/major'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
// ⚠ sourceType 用 eval_data_source（后端 DimCourse 注释明写、值域 manual/import/auto 覆盖能力点）；
//   曾经的 eval_source_type 是前端捏造的字典名（sys_dict_type 无此类型）→ 整列空白。
const { eval_cap_type, eval_data_source, sys_normal_disable } =
  useSztbDict('eval_cap_type', 'eval_data_source', 'sys_normal_disable')

const capPointList = ref([])
const majorOptions = ref([])
const open = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const total = ref(0)
const title = ref('')

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    capCode: undefined,
    capName: undefined,
    majorId: undefined,
    capType: undefined,
    status: undefined
  },
  rules: {
    capCode: [
      { required: true, message: '能力点编码不能为空', trigger: 'blur' },
      { max: 32, message: '能力点编码长度不能超过 32 个字符', trigger: 'blur' }
    ],
    capName: [
      { required: true, message: '能力点名称不能为空', trigger: 'blur' },
      { max: 150, message: '能力点名称长度不能超过 150 个字符', trigger: 'blur' }
    ],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

const isEdit = computed(() => form.value.capId !== undefined && form.value.capId !== null)

function majorName(majorId) {
  // major_id=0 是约定的「公共能力点」（不限专业），不是失效外键——不能回落成裸数字
  if (majorId === null || majorId === undefined || Number(majorId) === 0) return '公共（不限专业）'
  const hit = majorOptions.value.find((m) => Number(m.majorId) === Number(majorId))
  return hit ? hit.majorName : `未知专业(${majorId})`
}

function loadMajors() {
  listMajor({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      majorOptions.value = res.rows || []
    })
    .catch(() => {
      // 禁止静默降级：映射拿不到时列表列会显示裸数字、搜索下拉无数据，
      // 必须点名接口让用户知道是哪一步挂了（而不是看起来像没数据）
      majorOptions.value = []
      proxy.$modal.msgError('专业列表加载失败（GET /sztb/org/major/list），所属专业暂显示为数字，请刷新或重新查询重试')
    })
}

function getList() {
  loading.value = true
  listCapPoint(queryParams.value)
    .then((res) => {
      capPointList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
      // 专业首拉失败过的话，随任意一次查询自愈补拉（loadMajors 失败只提示不清缓存判断，这里按空判）
      if (!majorOptions.value.length) loadMajors()
    })
    .catch(() => {
      capPointList.value = []
      total.value = 0
      loading.value = false
    })
}

function cancel() {
  open.value = false
  reset()
}

function reset() {
  form.value = {
    capId: undefined,
    capCode: undefined,
    capName: undefined,
    capType: undefined,
    majorId: undefined,
    sourceType: undefined,
    status: '0',
    remark: undefined
  }
  proxy.resetForm('capPointRef')
}

function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

function resetQuery() {
  proxy.resetForm('queryRef')
  handleQuery()
}

function handleAdd() {
  reset()
  open.value = true
  title.value = '新增能力点'
}

function handleUpdate(row) {
  reset()
  getCapPoint(row.capId).then((res) => {
    form.value = res.data || {}
    if (form.value.status === undefined || form.value.status === null) form.value.status = '0'
    open.value = true
    title.value = '修改能力点'
  })
}

function submitForm() {
  proxy.$refs['capPointRef'].validate((valid) => {
    if (!valid) return
    if (isEdit.value) {
      updateCapPoint(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addCapPoint(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

function handleDelete(row) {
  proxy.$modal.confirm('是否确认删除能力点「' + (row.capName || row.capId) + '」？').then(function () {
    return delCapPoint(row.capId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

loadMajors()
getList()
</script>
