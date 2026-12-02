<!-- 国标行业分类 · 主数据（模块 02 组织与主数据）
     接口契约：
       GET    /sztb/org/gbIndustry/list   权限 sztb:gbIndustry:list   分页列表（A 线：res.rows）
       GET    /sztb/org/gbIndustry/{gbId} 权限 sztb:gbIndustry:query  详情
       POST   /sztb/org/gbIndustry        权限 sztb:gbIndustry:add    新增
       PUT    /sztb/org/gbIndustry        权限 sztb:gbIndustry:edit   修改
       DELETE /sztb/org/gbIndustry/{gbId} 权限 sztb:gbIndustry:remove 删除（逻辑删）
     后端菜单 menu_id=2205（visible=0，侧边栏不显示，入口走 roleMenu.js 顶栏矩阵）。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">国标行业分类</h2>
      </div>
    </div>
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px" class="page-card filter-card">
      <el-form-item label="行业编码" prop="gbCode">
        <el-input v-model="queryParams.gbCode" placeholder="请输入行业编码" clearable style="width: 150px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="行业名称" prop="gbName">
        <el-input v-model="queryParams.gbName" placeholder="请输入行业名称" clearable style="width: 180px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="层级" prop="gbLevel">
        <el-select v-model="queryParams.gbLevel" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="dict in eval_gb_level" :key="dict.value" :label="dict.label" :value="dict.value" />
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
        <span class="card-title-icon"><el-icon>
            <Grid />
          </el-icon></span>
        <span class="card-title">国标行业分类</span>
        <!-- <span class="card-head-extra">共 {{ total }} 条</span> -->
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd"
            v-hasPermi="['sztb:gbIndustry:add']">新增</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="gbIndustryList">
        <!-- <el-table-column label="行业ID" align="center" prop="gbId" width="90" /> -->
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="行业编码" align="center" prop="gbCode" width="120" />
        <el-table-column label="行业名称" align="left" prop="gbName" min-width="200" :show-overflow-tooltip="true" />
        <el-table-column label="层级" align="center" width="110">
          <template #default="scope">
            <dict-tag :options="eval_gb_level" :value="scope.row.gbLevel" />
          </template>
        </el-table-column>
        <el-table-column label="上级分类" align="left" min-width="180" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ parentName(scope.row.parentId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" align="center" width="90">
          <template #default="scope">
            <dict-tag :options="sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)"
              v-hasPermi="['sztb:gbIndustry:edit']">修改</el-button>
            <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)"
              v-hasPermi="['sztb:gbIndustry:remove']">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">暂无国标行业分类数据</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum"
        v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="600px" append-to-body>
      <el-form ref="gbIndustryRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="行业编码" prop="gbCode">
          <el-input v-model="form.gbCode" placeholder="如 C39" maxlength="16" />
        </el-form-item>
        <el-form-item label="行业名称" prop="gbName">
          <el-input v-model="form.gbName" placeholder="如 计算机、通信和其他电子设备制造业" maxlength="100" />
        </el-form-item>
        <el-form-item label="层级" prop="gbLevel">
          <el-select v-model="form.gbLevel" placeholder="请选择层级" style="width: 100%">
            <el-option v-for="dict in eval_gb_level" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="上级分类" prop="parentId">
          <el-select v-model="form.parentId" placeholder="顶级分类请留空" clearable filterable style="width: 100%">
            <el-option v-for="item in topOptions" :key="item.gbId" :label="item.gbCode + ' ' + item.gbName"
              :value="item.gbId" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
            <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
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

<script setup name="OrgGbIndustry">
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { Grid } from '@element-plus/icons-vue'
import { listGbIndustry, getGbIndustry, addGbIndustry, updateGbIndustry, delGbIndustry } from '@/api/sztb/org/gbIndustry'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
const { eval_gb_level, sys_normal_disable } = useSztbDict('eval_gb_level', 'sys_normal_disable')

const gbIndustryList = ref([])
/** 上级分类下拉：全量拉取后排除自身（修改态），避免选到自己形成环 */
const topOptionsAll = ref([])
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
    gbCode: undefined,
    gbName: undefined,
    gbLevel: undefined,
    status: undefined
  },
  rules: {
    gbCode: [
      { required: true, message: '行业编码不能为空', trigger: 'blur' },
      { max: 16, message: '行业编码长度不能超过 16 个字符', trigger: 'blur' }
    ],
    gbName: [
      { required: true, message: '行业名称不能为空', trigger: 'blur' },
      { max: 100, message: '行业名称长度不能超过 100 个字符', trigger: 'blur' }
    ]
  }
})

const { queryParams, form, rules } = toRefs(data)

/** 是否修改态（有 gbId 即为修改） */
const isEdit = computed(() => form.value.gbId !== undefined && form.value.gbId !== null)

/** 上级下拉（修改时排除自己） */
const topOptions = computed(() =>
  topOptionsAll.value.filter((item) => item.gbId !== form.value.gbId)
)

/** 按 parentId 取上级名称（VO 不回填父名称，前端建映射） */
function parentName(parentId) {
  if (parentId === null || parentId === undefined) return '—'
  const hit = topOptionsAll.value.find((i) => i.gbId === parentId)
  return hit ? hit.gbCode + ' ' + hit.gbName : String(parentId)
}

/** 全量拉取（同时供上级名称映射与下拉使用） */
function loadAll() {
  listGbIndustry({ pageNum: 1, pageSize: 500 })
    .then((res) => {
      topOptionsAll.value = res.rows || []
    })
    .catch(() => {
      topOptionsAll.value = []
    })
}

/** 查询列表（A 线平铺信封：取 res.rows，不是 res.data.rows） */
function getList() {
  loading.value = true
  listGbIndustry(queryParams.value)
    .then((res) => {
      gbIndustryList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
    })
    .catch(() => {
      gbIndustryList.value = []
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
    gbId: undefined,
    gbCode: undefined,
    gbName: undefined,
    gbLevel: undefined,
    parentId: undefined,
    status: '0'
  }
  proxy.resetForm('gbIndustryRef')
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
  title.value = '新增国标行业分类'
}

function handleUpdate(row) {
  reset()
  getGbIndustry(row.gbId).then((res) => {
    form.value = res.data || {}
    if (form.value.status === undefined || form.value.status === null) form.value.status = '0'
    open.value = true
    title.value = '修改国标行业分类'
  })
}

function submitForm() {
  proxy.$refs['gbIndustryRef'].validate((valid) => {
    if (!valid) return
    if (isEdit.value) {
      updateGbIndustry(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
        loadAll()
      })
    } else {
      addGbIndustry(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
        loadAll()
      })
    }
  })
}

function handleDelete(row) {
  proxy.$modal.confirm('是否确认删除行业分类「' + (row.gbName || row.gbId) + '」？').then(function () {
    return delGbIndustry(row.gbId)
  }).then(() => {
    getList()
    loadAll()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => { })
}

loadAll()
getList()
</script>
