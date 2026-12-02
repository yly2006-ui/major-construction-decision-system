<!-- 课程主数据（模块 02 组织与主数据）
     接口契约：
       GET    /sztb/org/course/list         权限 sztb:course:list   分页列表（A 线：res.rows）
       GET    /sztb/org/course/{courseId}   权限 sztb:course:query  详情
       POST   /sztb/org/course              权限 sztb:course:add    新增
       PUT    /sztb/org/course              权限 sztb:course:edit   修改
       DELETE /sztb/org/course/{courseId}   权限 sztb:course:remove 删除（逻辑删）
     后端菜单 menu_id=2211（visible=0，侧边栏不显示，入口走 roleMenu.js 顶栏矩阵）。
-->
<template>
  <div class="app-container">
        <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">课程主数据</h2>
      </div>
    </div>
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px" class="page-card filter-card">
      <el-form-item label="课程编码" prop="courseCode">
        <el-input v-model="queryParams.courseCode" placeholder="请输入课程编码" clearable style="width: 150px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="课程名称" prop="courseName">
        <el-input v-model="queryParams.courseName" placeholder="请输入课程名称" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="所属专业" prop="majorId">
        <el-select v-model="queryParams.majorId" placeholder="请选择专业" clearable filterable style="width: 190px">
          <el-option label="公共（不限专业）" :value="0" />
          <el-option v-for="item in majorOptions" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
        </el-select>
      </el-form-item>
      <el-form-item label="课程类型" prop="courseType">
        <el-select v-model="queryParams.courseType" placeholder="请选择类型" clearable style="width: 140px">
          <el-option v-for="dict in eval_course_type" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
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
        <span class="card-title-icon"><el-icon><Reading /></el-icon></span>
        <span class="card-title">课程主数据</span>
        <!-- <span class="card-head-extra">共 {{ total }} 门课程</span> -->
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:course:add']">新增</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="courseList">
        <!-- <el-table-column label="课程ID" align="center" prop="courseId" width="90" /> -->
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="课程编码" align="center" prop="courseCode" width="120" />
        <el-table-column label="课程名称" align="left" prop="courseName" min-width="190" :show-overflow-tooltip="true" />
        <el-table-column label="所属专业" align="left" min-width="160" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ majorName(scope.row.majorId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="课程类型" align="center" width="120">
          <template #default="scope">
            <dict-tag :options="eval_course_type" :value="scope.row.courseType" />
          </template>
        </el-table-column>
        <el-table-column label="学分" align="center" prop="credit" width="80" />
        <el-table-column label="课程级别" align="center" width="120">
          <template #default="scope">
            <dict-tag :options="eval_course_level" :value="scope.row.courseLevel" />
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
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:course:edit']">修改</el-button>
            <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:course:remove']">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">暂无课程数据</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="640px" append-to-body>
      <el-form ref="courseRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="课程编码" prop="courseCode">
          <el-input v-model="form.courseCode" placeholder="如 CS0301" maxlength="32" />
        </el-form-item>
        <el-form-item label="课程名称" prop="courseName">
          <el-input v-model="form.courseName" placeholder="如 数据结构与算法" maxlength="150" />
        </el-form-item>
        <el-form-item label="所属专业" prop="majorId">
          <el-select v-model="form.majorId" placeholder="请选择所属专业" filterable clearable style="width: 100%">
            <el-option label="公共（不限专业）" :value="0" />
            <el-option v-for="item in majorOptions" :key="item.majorId" :label="item.majorName" :value="item.majorId" />
          </el-select>
        </el-form-item>
        <el-form-item label="课程类型" prop="courseType">
          <el-select v-model="form.courseType" placeholder="请选择课程类型" clearable style="width: 100%">
            <el-option v-for="dict in eval_course_type" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="学分" prop="credit">
          <el-input-number v-model="form.credit" :min="0" :max="20" :precision="1" :step="0.5" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="课程级别" prop="courseLevel">
          <el-select v-model="form.courseLevel" placeholder="请选择课程级别" clearable style="width: 100%">
            <el-option v-for="dict in eval_course_level" :key="dict.value" :label="dict.label" :value="dict.value" />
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

<script setup name="OrgCourse">
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { Reading } from '@element-plus/icons-vue'
import { listCourse, getCourse, addCourse, updateCourse, delCourse } from '@/api/sztb/org/course'
import { listMajor } from '@/api/sztb/org/major'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
// ⚠ sourceType 用 eval_data_source（后端 DimCourse 实体注释明写）；eval_source_type 是前端曾捏造的字典名（后端无此类型，整列空白）
const { eval_course_type, eval_course_level, eval_data_source, sys_normal_disable } =
  useSztbDict('eval_course_type', 'eval_course_level', 'eval_data_source', 'sys_normal_disable')

const courseList = ref([])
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
    courseCode: undefined,
    courseName: undefined,
    majorId: undefined,
    courseType: undefined,
    status: undefined
  },
  rules: {
    courseCode: [
      { required: true, message: '课程编码不能为空', trigger: 'blur' },
      { max: 32, message: '课程编码长度不能超过 32 个字符', trigger: 'blur' }
    ],
    courseName: [
      { required: true, message: '课程名称不能为空', trigger: 'blur' },
      { max: 150, message: '课程名称长度不能超过 150 个字符', trigger: 'blur' }
    ],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

const isEdit = computed(() => form.value.courseId !== undefined && form.value.courseId !== null)

/** 按 majorId 取专业名称（VO 不回填 majorName，前端建映射） */
function majorName(majorId) {
  if (majorId === null || majorId === undefined || Number(majorId) === 0) return '公共（不限专业）'
  const hit = majorOptions.value.find((m) => Number(m.majorId) === Number(majorId))
  return hit ? hit.majorName : `未知专业(${majorId})`
}

function loadMajors() {
  listMajor({ pageNum: 1, pageSize: 200 })
    .then((res) => {
      majorOptions.value = res.rows || []
    })
    .catch(() => {
      majorOptions.value = []
    })
}

function getList() {
  loading.value = true
  listCourse(queryParams.value)
    .then((res) => {
      courseList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
    })
    .catch(() => {
      courseList.value = []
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
    courseId: undefined,
    courseCode: undefined,
    courseName: undefined,
    majorId: undefined,
    courseType: undefined,
    credit: undefined,
    courseLevel: undefined,
    sourceType: undefined,
    status: '0',
    remark: undefined
  }
  proxy.resetForm('courseRef')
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
  title.value = '新增课程'
}

function handleUpdate(row) {
  reset()
  getCourse(row.courseId).then((res) => {
    form.value = res.data || {}
    if (form.value.status === undefined || form.value.status === null) form.value.status = '0'
    open.value = true
    title.value = '修改课程'
  })
}

function submitForm() {
  proxy.$refs['courseRef'].validate((valid) => {
    if (!valid) return
    if (isEdit.value) {
      updateCourse(form.value).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addCourse(form.value).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

function handleDelete(row) {
  proxy.$modal.confirm('是否确认删除课程「' + (row.courseName || row.courseId) + '」？').then(function () {
    return delCourse(row.courseId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

loadMajors()
getList()
</script>

<style lang="scss" scoped>
/* 表单行内说明（与 org/capPoint、org/major 等页同款，本工程为逐页 scoped 定义） */
.form-tip {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-text-color-secondary);
}
</style>
