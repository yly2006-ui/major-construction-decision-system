<!-- 指标字典（模块 02 组织与主数据）
     接口契约：
       GET    /sztb/org/indicator/list           权限 sztb:indicator:list   分页列表（A 线：res.rows）
       GET    /sztb/org/indicator/{indicatorId}  权限 sztb:indicator:query  详情
       POST   /sztb/org/indicator                权限 sztb:indicator:add    新增
       PUT    /sztb/org/indicator                权限 sztb:indicator:edit   修改
       DELETE /sztb/org/indicator/{indicatorId}  权限 sztb:indicator:remove 删除（逻辑删）
     后端菜单 menu_id=2213（visible=0，侧边栏不显示，入口走 roleMenu.js 顶栏矩阵）。
     ★ 2026-10-05 后端变更：`componentCode` 已废弃（接口不收也不返回），归属页面 `pageCode`
       改由**指标编码前缀**在服务端判定（enroll. → P07 / employ. → P08 …），且 list 接口
       没有按图过滤的参数 ⇒ 本页「归属页面」只读展示、提交前从 payload 删掉，交给后端推导；
       列表按图取值用 `pageCode ?? componentCode` 兼容尚未重启的旧进程。
     ⚠ 已知：字典 eval_comp_code 的 P05~P08 前后端错位一位（见 utils/sztbDict.js 注释），
        页面只做展示，不在前端换算。
-->
<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">指标字典</h2>
      </div>
    </div>
    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" label-width="80px"  class="page-card filter-card">
      <el-form-item label="指标编码" prop="indicatorCode">
        <el-input v-model="queryParams.indicatorCode" placeholder="指标编码" clearable style="width: 170px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="指标名称" prop="indicatorName">
        <el-input v-model="queryParams.indicatorName" placeholder="指标名称关键词" clearable style="width: 190px" @keyup.enter="handleQuery" />
      </el-form-item>
      <!-- 原先的「归属组件」查询已移除：后端 2026-10-05 废弃 componentCode，
           且 /indicator/list 不提供按归属图过滤的参数，留着会是个「选了什么都不生效」的假筛子。
           归属页面改由指标编码前缀判定，用「指标编码」模糊搜索即可按图定位（enroll. / employ.）。 -->
      <el-form-item label="数据来源" prop="dataSource">
        <el-select v-model="queryParams.dataSource" placeholder="请选择来源" clearable style="width: 140px">
          <el-option v-for="dict in eval_data_source" :key="dict.value" :label="dict.label" :value="dict.value" />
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
        <span class="card-title-icon"><el-icon><DataAnalysis /></el-icon></span>
        <span class="card-title">指标字典</span>
        <!-- <span class="card-head-extra">共 {{ total }} 个指标</span> -->
      </div>

      <el-row :gutter="10" class="mb8">
        <el-col :span="1.5">
          <el-button type="primary" plain icon="Plus" @click="handleAdd" v-hasPermi="['sztb:indicator:add']">新增</el-button>
        </el-col>
        <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
      </el-row>

      <el-table v-loading="loading" :data="indicatorList">
        <!-- <el-table-column label="" align="center" prop="indicatorId" width="90" /> -->
        <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
        <el-table-column label="指标编码" align="center" prop="indicatorCode" width="150" />
        <el-table-column label="指标名称" align="left" prop="indicatorName" min-width="170" :show-overflow-tooltip="true" />
        <!-- 归属页面：后端按指标编码前缀判定（enroll. → 招生图 / employ. → 就业图 …）。
             取值 pageCode ?? componentCode —— 兼容尚未重启的旧后端进程（只回 componentCode）。
             原先的「归属组件」列与已注释的「页面编码」列合并为此列，避免同一件事显示两遍且有一个恒空。 -->
        <el-table-column label="归属页面" align="center" width="130">
          <template #default="scope">
            <dict-tag :options="eval_comp_code" :value="scope.row.pageCode || scope.row.componentCode" />
          </template>
        </el-table-column>
        <el-table-column label="口径说明" align="left" prop="caliber" min-width="220" :show-overflow-tooltip="true" />
        <el-table-column label="单位" align="center" prop="unit" width="80" />
        <el-table-column label="数据来源" align="center" width="120">
          <template #default="scope">
            <dict-tag :options="eval_data_source" :value="scope.row.dataSource" />
          </template>
        </el-table-column>
        <el-table-column label="方向" align="center" width="100">
          <template #default="scope">
            <dict-tag :options="eval_direction" :value="scope.row.direction" />
          </template>
        </el-table-column>
        <el-table-column label="趋势年数" align="center" prop="trendYears" width="100" />
        <el-table-column label="状态" align="center" width="90">
          <template #default="scope">
            <dict-tag :options="sys_normal_disable" :value="scope.row.status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width" fixed="right">
          <template #default="scope">
            <el-button link type="primary" icon="Edit" @click="handleUpdate(scope.row)" v-hasPermi="['sztb:indicator:edit']">修改</el-button>
            <el-button link type="primary" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['sztb:indicator:remove']">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <span class="table-empty-text">暂无指标数据</span>
        </template>
      </el-table>

      <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog :title="title" v-model="open" width="720px" append-to-body>
      <el-form ref="indicatorRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="指标编码" prop="indicatorCode">
          <el-input v-model="form.indicatorCode" placeholder="如 ENROLL_SCORE" maxlength="48" />
        </el-form-item>
        <el-form-item label="指标名称" prop="indicatorName">
          <el-input v-model="form.indicatorName" placeholder="如 招生质量指数" maxlength="100" />
        </el-form-item>
        <!-- 归属页面改为只读：后端 2026-10-05 起按指标编码前缀判定，前端不传（提交前从 payload 删掉）。
             原先注释掉的「页面编码」输入框 +「归属组件」下拉合并为此处 ——
             免得用户改出一个与编码前缀不符的归属，那会让指标在图上错位或直接消失 -->
        <el-form-item label="归属页面">
          <template v-if="isEdit">
            <dict-tag :options="eval_comp_code" :value="form.pageCode || form.componentCode" />
          </template>
        </el-form-item>
        <el-form-item label="口径说明" prop="caliber">
          <el-input v-model="form.caliber" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="统计口径、计算方式说明" />
        </el-form-item>
        <el-form-item label="单位" prop="unit">
          <el-input v-model="form.unit" placeholder="如 分 / % / 人" maxlength="20" />
        </el-form-item>
        <el-form-item label="数据来源" prop="dataSource">
          <el-select v-model="form.dataSource" placeholder="请选择数据来源" clearable style="width: 100%">
            <el-option v-for="dict in eval_data_source" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="方向" prop="direction">
          <el-select v-model="form.direction" placeholder="请选择方向" clearable style="width: 100%">
            <el-option v-for="dict in eval_direction" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="趋势年数" prop="trendYears">
          <el-input-number v-model="form.trendYears" :min="1" :max="10" controls-position="right" style="width: 100%" />
        </el-form-item>
        <el-form-item label="关联参数键" prop="refParamKey">
          <el-input v-model="form.refParamKey" placeholder="选填：关联 eval_param 的键" maxlength="64" />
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

<script setup name="OrgIndicator">
import { computed, getCurrentInstance, reactive, ref, toRefs } from 'vue'
import { DataAnalysis } from '@element-plus/icons-vue'
import { listIndicator, getIndicator, addIndicator, updateIndicator, delIndicator } from '@/api/sztb/org/indicator'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
// 字典可能为空（后端未下发），页面对空字典不做兜底：下拉为空即「无法选」，避免提交与后端不一致的值
const { eval_comp_code, eval_data_source, eval_direction, sys_normal_disable } =
  useSztbDict('eval_comp_code', 'eval_data_source', 'eval_direction', 'sys_normal_disable')

const indicatorList = ref([])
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
    indicatorCode: undefined,
    indicatorName: undefined,
    dataSource: undefined,
    status: undefined
  },
  rules: {
    indicatorCode: [
      { required: true, message: '指标编码不能为空', trigger: 'blur' },
      { max: 48, message: '指标编码长度不能超过 48 个字符', trigger: 'blur' }
    ],
    indicatorName: [
      { required: true, message: '指标名称不能为空', trigger: 'blur' },
      { max: 100, message: '指标名称长度不能超过 100 个字符', trigger: 'blur' }
    ],
    caliber: [{ max: 500, message: '口径说明长度不能超过 500 个字符', trigger: 'blur' }],
    remark: [{ max: 500, message: '备注长度不能超过 500 个字符', trigger: 'blur' }]
  }
})

const { queryParams, form, rules } = toRefs(data)

const isEdit = computed(() => form.value.indicatorId !== undefined && form.value.indicatorId !== null)

function getList() {
  loading.value = true
  listIndicator(queryParams.value)
    .then((res) => {
      indicatorList.value = res.rows || []
      total.value = res.total || 0
      loading.value = false
    })
    .catch(() => {
      indicatorList.value = []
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
    indicatorId: undefined,
    indicatorCode: undefined,
    indicatorName: undefined,
    caliber: undefined,
    unit: undefined,
    dataSource: undefined,
    direction: undefined,
    trendYears: 3,
    refParamKey: undefined,
    status: '0',
    remark: undefined
  }
  proxy.resetForm('indicatorRef')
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
  title.value = '新增指标'
}

function handleUpdate(row) {
  reset()
  getIndicator(row.indicatorId).then((res) => {
    form.value = res.data || {}
    if (form.value.status === undefined || form.value.status === null) form.value.status = '0'
    open.value = true
    title.value = '修改指标'
  })
}

function submitForm() {
  proxy.$refs['indicatorRef'].validate((valid) => {
    if (!valid) return
    // 归属页面（pageCode）不由前端决定：后端按指标编码前缀推导，且「不传=保持原值」。
    // 这里显式删掉，既避免把编辑态回填的旧值再写回去，也让新增态走服务端推导。
    const payload = { ...form.value }
    delete payload.pageCode
    delete payload.componentCode
    if (isEdit.value) {
      updateIndicator(payload).then(() => {
        proxy.$modal.msgSuccess('修改成功')
        open.value = false
        getList()
      })
    } else {
      addIndicator(payload).then(() => {
        proxy.$modal.msgSuccess('新增成功')
        open.value = false
        getList()
      })
    }
  })
}

function handleDelete(row) {
  proxy.$modal.confirm('是否确认删除指标「' + (row.indicatorName || row.indicatorId) + '」？').then(function () {
    return delIndicator(row.indicatorId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

getList()
</script>

<style scoped lang="scss">
/* 表单项下方的灰色说明文字（与 org/major、org/capPoint 等页同款） */
.form-tip {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  line-height: 18px;
  color: #909399;
}
</style>
