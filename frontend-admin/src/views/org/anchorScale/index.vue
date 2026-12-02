<!-- 锚点评级量表（模块 02 组织与主数据）
     接口契约：ruoyi-sztb/.../org/controller/DimAnchorScaleController.java  @RequestMapping("/sztb/org/anchorScale")
       GET  /sztb/org/anchorScale/list        权限 sztb:anchorScale:list  分页列表（A 线：res.rows）
       GET  /sztb/org/anchorScale/{scaleId}   权限 sztb:anchorScale:query 详情
       POST /sztb/org/anchorScale             权限 sztb:anchorScale:add   新增
       PUT  /sztb/org/anchorScale             权限 sztb:anchorScale:edit  修改（菜单 F 项名为「量表停用」，改 status 即停用）
     后端菜单 menu_id=2214（visible=0，侧边栏不显示，入口走 roleMenu.js 顶栏矩阵）。
     ⚠ 后端**没有删除接口**：量表只增改、不删；停用走「修改 → 状态置停用」。
     ⚠ 专家端评分提交必带 scaleVersion，本页维护的就是那份量表的版本与等级描述。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">锚点评级量表</h2>
      </div>
    </div>
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px" class="page-card filter-card">
      <el-form-item label="量表版本" prop="scaleVersion">
        <el-input v-model="queryParams.scaleVersion" placeholder="请输入量表版本" clearable style="width: 150px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="维度编码" prop="dimCode">
        <el-input v-model="queryParams.dimCode" placeholder="请输入维度编码" clearable style="width: 150px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="锚点等级" prop="anchorLevel">
        <el-input-number v-model="queryParams.anchorLevel" :min="1" :max="9" controls-position="right" placeholder="1~9" style="width: 130px" />
      </el-form-item>
      <el-form-item label="状态" prop="status">
        <el-select v-model="queryParams.status" placeholder="请选择状态" clearable style="width: 120px">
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
        <span class="card-title-icon"><el-icon><TrendCharts /></el-icon></span>
        <span class="card-title">锚点评级量表</span>
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:anchorScale:add']">新增</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="scaleList">
        <!-- <el-table-column label="量表ID" align="center" prop="scaleId" width="90" /> -->
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="量表版本" align="center" prop="scaleVersion" width="120" />
        <el-table-column label="维度编码" align="center" prop="dimCode" width="120" />
        <el-table-column label="锚点等级" align="center" prop="anchorLevel" width="100" />
        <el-table-column label="等级名称" align="left" prop="levelLabel" min-width="150" :show-overflow-tooltip="true" />
        <el-table-column label="等级描述" align="left" prop="descriptor" min-width="240" :show-overflow-tooltip="true" />
        <el-table-column label="区间提示" align="left" prop="rangeHint" min-width="160" :show-overflow-tooltip="true" />
        <el-table-column label="生效日期" align="center" prop="effectiveFrom" width="120" />
        <el-table-column label="状态" align="center" width="90">
          <template #default="scope">
            <dict-tag :options="sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="120" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:anchorScale:edit']">修改</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">暂无锚点评级量表数据</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="680px" append-to-body>
      <el-form ref="scaleRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="量表版本" prop="scaleVersion">
          <el-input v-model="form.scaleVersion" placeholder="如 v2026" maxlength="24" />
        </el-form-item>
        <el-form-item label="维度编码" prop="dimCode">
          <el-input v-model="form.dimCode" placeholder="如 quality / resource / output" maxlength="24" />
        </el-form-item>
        <el-form-item label="锚点等级" prop="anchorLevel">
          <el-input-number v-model="form.anchorLevel" :min="1" :max="9" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="等级名称" prop="levelLabel">
          <el-input v-model="form.levelLabel" placeholder="如 国内先进" maxlength="50" />
        </el-form-item>
        <el-form-item label="等级描述" prop="descriptor">
          <el-input v-model="form.descriptor" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="该等级的行为锚点描述" />
        </el-form-item>
        <el-form-item label="区间提示" prop="rangeHint">
          <el-input v-model="form.rangeHint" placeholder="如 4.00~5.00" maxlength="200" />
        </el-form-item>
        <el-form-item label="生效日期" prop="effectiveFrom">
          <el-date-picker v-model="form.effectiveFrom" type="date" value-format="YYYY-MM-DD" placeholder="请选择生效日期" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" placeholder="请选择状态" style="width: 100%">
            <el-option v-for="dict in sys_normal_disable" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="form.remark" type="textarea" :rows="2" maxlength="500" show-word-limit placeholder="选填" />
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

<script setup name="OrgAnchorScale">
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { TrendCharts } from '@element-plus/icons-vue'
import { listAnchorScale, getAnchorScale, addAnchorScale, updateAnchorScale } from '@/api/sztb/org/anchorScale'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
const { sys_normal_disable } = useSztbDict('sys_normal_disable')

const scaleList = ref([])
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
    scaleVersion: undefined,
    dimCode: undefined,
    anchorLevel: undefined,
    status: undefined
  },
  rules: {
    scaleVersion: [{ required: true, message: '量表版本不能为空', trigger: 'blur' }],
    dimCode: [{ required: true, message: '维度编码不能为空', trigger: 'blur' }],
    anchorLevel: [{ required: true, message: '锚点等级不能为空', trigger: 'change' }],
    levelLabel: [{ required: true, message: '等级名称不能为空', trigger: 'blur' }],
    descriptor: [{ max: 1000, message: '等级描述长度不能超过 1000 个字符', trigger: 'blur' }],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

const isEdit = computed(() => form.value.scaleId !== undefined && form.value.scaleId !== null)

function getList() {
  loading.value = true
  listAnchorScale(queryParams.value)
    .then((res) => {
      scaleList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
    })
    .catch(() => {
      scaleList.value = []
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
    scaleId: undefined,
    scaleVersion: undefined,
    dimCode: undefined,
    anchorLevel: undefined,
    levelLabel: undefined,
    descriptor: undefined,
    rangeHint: undefined,
    effectiveFrom: undefined,
    status: '0',
    remark: undefined
  }
  proxy.resetForm('scaleRef')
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
  title.value = '新增锚点等级'
}

function handleUpdate(row) {
  reset()
  getAnchorScale(row.scaleId).then((res) => {
    form.value = res.data || {}
    if (form.value.status === undefined || form.value.status === null) form.value.status = '0'
    open.value = true
    title.value = '修改锚点等级'
  })
}

function submitForm() {
  proxy.$refs['scaleRef'].validate((valid) => {
    if (!valid) return
    if (isEdit.value) {
      updateAnchorScale(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addAnchorScale(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

getList()
</script>
