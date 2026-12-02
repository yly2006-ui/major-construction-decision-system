<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">学年管理</h2>
      </div>
    </div>
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px" class="page-card filter-card">
      <el-form-item label="学年代码" prop="yearCode">
        <el-input v-model="queryParams.yearCode" placeholder="如 2026-2027" clearable style="width: 150px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="学年名称" prop="yearName">
        <el-input v-model="queryParams.yearName" placeholder="学年名称关键词" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="学年状态" prop="yearStatus">
        <el-select v-model="queryParams.yearStatus" placeholder="请选择状态" clearable style="width: 140px">
          <el-option v-for="dict in eval_year_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Calendar /></el-icon></span>
        <span class="card-title">学年管理</span>
        <span class="card-head-extra">共 {{ total }} 个学年</span>
      </div>


      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:schoolYear:add']">新增</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="yearList">
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="学年代码" align="center" prop="yearCode" width="130" />
        <el-table-column label="学年名称" align="left" prop="yearName" min-width="180" :show-overflow-tooltip="true" />
        <el-table-column label="开始日期" align="center" prop="startDate" width="120" />
        <el-table-column label="结束日期" align="center" prop="endDate" width="120" />
        <el-table-column label="当前学年" align="center" width="100">
          <template #default="scope">
            <el-tag v-if="scope.row.isCurrent === '1'" type="success" size="small">当前</el-tag>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="学年状态" align="center" width="120">
          <template #default="scope">
            <dict-tag :options="eval_year_status" :value="scope.row.yearStatus" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="220" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:schoolYear:edit']">修改</el-button>
            <el-button
              link
              type="warning"
              icon="Star"
              :disabled="scope.row.isCurrent === '1'"
              @click="handleSetCurrent(scope.row)"
              v-hasPermi="['sztb:schoolYear:edit']"
            >设为当前</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">暂无学年数据</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="640px" append-to-body>
      <el-form ref="yearRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="学年代码" prop="yearCode">
          <el-input v-model="form.yearCode" placeholder="如 2026-2027" maxlength="16" />
        </el-form-item>
        <el-form-item label="学年名称" prop="yearName">
          <el-input v-model="form.yearName" placeholder="如 2026-2027 学年" maxlength="50" />
        </el-form-item>
        <el-form-item label="起止日期" prop="dateRange">
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="学年状态" prop="yearStatus">
          <el-select v-model="form.yearStatus" placeholder="请选择学年状态" style="width: 100%">
            <el-option v-for="dict in eval_year_status" :key="dict.value" :label="dict.label" :value="dict.value" />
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

<script setup name="BatchSchoolYear">
import { computed, getCurrentInstance, reactive, ref, toRefs, watch } from 'vue'
import { Calendar, Star } from '@element-plus/icons-vue'
import { listSchoolYear, getSchoolYear, addSchoolYear, updateSchoolYear, setCurrentSchoolYear } from '@/api/sztb/batch/schoolYear'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
const { eval_year_status } = useSztbDict('eval_year_status')

const yearList = ref([])
const open = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const total = ref(0)
const title = ref('')
/** 起止日期的临时载体（后端是两个独立字段，前端用 daterange 编辑） */
const dateRange = ref([])

const data = reactive({
  form: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    yearCode: undefined,
    yearName: undefined,
    yearStatus: undefined
  },
  rules: {
    yearCode: [
      { required: true, message: '学年代码不能为空', trigger: 'blur' },
      { max: 16, message: '学年代码长度不能超过 16 个字符', trigger: 'blur' }
    ],
    yearName: [
      { required: true, message: '学年名称不能为空', trigger: 'blur' },
      { max: 50, message: '学年名称长度不能超过 50 个字符', trigger: 'blur' }
    ],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

const isEdit = computed(() => form.value.yearId !== undefined && form.value.yearId !== null)

// 起止日期 <-> 表单字段（新增/修改打开时回填，提交时写回）
watch(dateRange, (val) => {
  form.value.startDate = val && val[0] ? val[0] : undefined
  form.value.endDate = val && val[1] ? val[1] : undefined
})

function getList() {
  loading.value = true
  listSchoolYear(queryParams.value)
    .then((res) => {
      yearList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
    })
    .catch(() => {
      yearList.value = []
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
    yearId: undefined,
    yearCode: undefined,
    yearName: undefined,
    startDate: undefined,
    endDate: undefined,
    yearStatus: undefined,
    remark: undefined
  }
  dateRange.value = []
  proxy.resetForm('yearRef')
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
  title.value = '新增学年'
}

function handleUpdate(row) {
  reset()
  getSchoolYear(row.yearId).then((res) => {
    form.value = res.data || {}
    dateRange.value = [form.value.startDate, form.value.endDate].filter(Boolean)
    open.value = true
    title.value = '修改学年'
  })
}

function submitForm() {
  proxy.$refs['yearRef'].validate((valid) => {
    if (!valid) return
    if (isEdit.value) {
      updateSchoolYear(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addSchoolYear(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

/** 设为当前学年：后端会把其它学年置为非当前，全局学年切换器随之变化 */
function handleSetCurrent(row) {
  proxy.$modal
    .confirm('把「' + (row.yearName || row.yearCode) + '」设为当前学年？其它学年会被置为非当前，全局学年切换器与所有按学年过滤的页面都会随之变化。')
    .then(function () {
      return setCurrentSchoolYear(row.yearId)
    })
    .then(() => {
      getList()
      proxy.$modal.msgSuccess('已设为当前学年')
    })
    .catch(() => {})
}

getList()
</script>
