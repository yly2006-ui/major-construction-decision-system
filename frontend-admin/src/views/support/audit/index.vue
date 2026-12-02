<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">审计日志</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="业务模块" prop="bizModule">
        <el-select v-model="queryParams.bizModule" placeholder="请选择业务模块" clearable style="width: 120px">
          <el-option v-for="dict in eval_biz_module" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="动作" prop="action">
        <el-input v-model="queryParams.action" placeholder="如 expert.add" clearable style="width: 180px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="业务对象类型" prop="bizType">
        <!-- 曾经是自由输入框（要手打 sys_user_ext 这种表名，没人打得对）⇒ 改成下拉。
             候选 = 当前列表里真实出现过的 biz_type，label 走中文、value 仍是原码（查询等值匹配） -->
        <el-select v-model="queryParams.bizType" placeholder="请选择业务对象类型" clearable filterable style="width: 180px">
          <el-option v-for="t in bizTypeOptions" :key="t.value" :label="t.label" :value="t.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="业务对象" prop="bizId">
        <el-select v-model="queryParams.bizId" placeholder="全部业务对象" clearable filterable style="width: 200px">
          <el-option v-for="o in bizOptions" :key="o.value" :label="o.label" :value="o.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="操作人" prop="operatorUserId">
        <el-select v-model="queryParams.operatorUserId" placeholder="全部操作人" clearable filterable style="width: 130px">
          <el-option v-for="u in userOptions" :key="u.value" :label="u.label" :value="u.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="敏感操作" prop="sensitiveFlag">
        <el-select v-model="queryParams.sensitiveFlag" placeholder="请选择" clearable style="width: 130px">
          <el-option label="是" value="1" />
          <el-option label="否" value="0" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Document /></el-icon></span>
        <span class="card-title">审计日志</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="View" :disabled="single" @click="handleDetail" v-hasPermi="['sztb:audit:query']">查看详情</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="logList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="业务模块" align="center" prop="bizModule" width="110">
        <template #default="scope">
          <dict-tag :options="eval_biz_module" :value="scope.row.bizModule" />
        </template>
      </el-table-column>
      <el-table-column label="动作" align="center" prop="action" width="170" />
      <el-table-column label="业务对象类型" align="center" prop="bizType" width="150">
        <template #default="scope">
          <!-- 原码（sys_user_ext 这种）放悬浮提示里，列面上给人看中文 -->
          <span :title="scope.row.bizType">{{ bizTypeLabel(scope.row.bizType) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="业务对象" align="center" min-width="220" :show-overflow-tooltip="true">
        <template #default="scope">
          <div>{{ bizObjectPrimary(scope.row, bizCtx) }}</div>
          <div v-if="bizObjectSub(scope.row, bizCtx)" class="biz-object-sub">{{ bizObjectSub(scope.row, bizCtx) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="操作人" align="center" prop="operatorName" width="110" />
      <el-table-column label="角色" align="center" prop="operatorRole" />
      <el-table-column label="操作IP" align="center" prop="operatorIp" width="140" />
      <el-table-column label="敏感" align="center" prop="sensitiveFlag" width="80">
        <template #default="scope">
          <el-tag v-if="scope.row.sensitiveFlag === '1'" type="danger" size="small">敏感</el-tag>
          <el-tag v-else type="info" size="small">普通</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作时间" align="center" prop="operateTime" width="160" />
      <el-table-column label="操作" align="center" width="100" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="View" @click="handleDetail(scope.row)" v-hasPermi="['sztb:audit:query']">详情</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog title="审计日志详情" v-model="detailOpen" width="820px" append-to-body>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="业务模块">
          <dict-tag :options="eval_biz_module" :value="detail.bizModule" />
        </el-descriptions-item>
        <el-descriptions-item label="动作">{{ detail.action }}</el-descriptions-item>
        <el-descriptions-item label="业务对象类型">{{ bizTypeLabel(detail.bizType) }}</el-descriptions-item>
        <el-descriptions-item label="业务对象">{{ bizObjectPrimary(detail, bizCtx) }}</el-descriptions-item>
        <!-- 兜底时业务对象本身就是业务编码，没必要同一串显示两遍 -->
        <el-descriptions-item v-if="detail.bizCode && detail.bizCode !== bizObjectPrimary(detail, bizCtx)" label="业务编码">{{ detail.bizCode }}</el-descriptions-item>
        <el-descriptions-item label="操作人">{{ detail.operatorName }}</el-descriptions-item>
        <el-descriptions-item label="角色">{{ detail.operatorRole }}</el-descriptions-item>
        <el-descriptions-item label="操作IP">{{ detail.operatorIp }}</el-descriptions-item>
        <el-descriptions-item label="敏感操作">
          <el-tag v-if="detail.sensitiveFlag === '1'" type="danger" size="small">敏感</el-tag>
          <el-tag v-else type="info" size="small">普通</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="审批结果">{{ detail.approveResult }}</el-descriptions-item>
        <el-descriptions-item label="操作时间">{{ detail.operateTime }}</el-descriptions-item>
      </el-descriptions>
      <el-row :gutter="12" style="margin-top: 12px">
        <el-col :span="12">
          <div class="json-title">变更前</div>
          <pre class="json-view">{{ prettyBefore }}</pre>
        </el-col>
        <el-col :span="12">
          <div class="json-title">变更后</div>
          <pre class="json-view">{{ prettyAfter }}</pre>
        </el-col>
      </el-row>
    </el-dialog>
  </div>
</template>

<script setup name="BizAuditLog">
import { Document } from '@element-plus/icons-vue'
import { listBizAuditLog, getBizAuditLog } from '@/api/sztb/support/bizAuditLog'
import { useSztbDict } from '@/utils/sztbDict'
import { loadUserOptions } from '@/utils/optionSources'
import {
  bizTypeLabel,
  bizObjectPrimary,
  bizObjectSub,
  bizObjectOptionLabel,
  ensureBizResolvers
} from '@/utils/bizObjectLabel'

const { proxy } = getCurrentInstance()
const { eval_biz_module, eval_list_type } = useSztbDict('eval_biz_module', 'eval_list_type')

/* 操作人下拉（审计日志按人筛选，避免手填用户ID） */
const userOptions = ref([])

/* 「业务对象」的中文名解析上下文（ID → 名称），按当前列表真实出现过的 biz_type 按需加载 */
const bizResolvers = ref({})
/** 清单类型（key_build / upgrade / restrict）的中文，eval_verdict 要拼结论类型 */
const listTypeMap = computed(() => new Map((eval_list_type.value || []).map(d => [d.value, d.label])))
/** 模板/列渲染用的上下文（已是普通对象），免得到处写 ctx.listType 合并 */
const bizCtx = computed(() => ({ ...bizResolvers.value, listType: listTypeMap.value }))

/* 业务对象下拉：从审计日志自身聚合已出现过的 bizType+bizId 组合。
   用 computed 而不是 watch 一次性建数组 —— 中文名是异步补上的，computed 能跟着刷新。 */
const bizOptions = computed(() => {
  const map = new Map()
  logList.value.forEach(r => {
    if (r.bizId === null || r.bizId === undefined) return
    const key = `${r.bizType || '-'}#${r.bizId}`
    if (map.has(key)) return
    map.set(key, { value: r.bizId, label: bizObjectOptionLabel(r, bizCtx.value) })
  })
  return Array.from(map.values())
})

/* 业务对象类型下拉：聚合当前列表真实出现过的 biz_type，label 中文、value 原码 */
const bizTypeOptions = computed(() => {
  const seen = new Set()
  const list = []
  logList.value.forEach(r => {
    if (!r.bizType || seen.has(r.bizType)) return
    seen.add(r.bizType)
    list.push({ value: r.bizType, label: bizTypeLabel(r.bizType) })
  })
  return list
})

/** 按当前页出现的 biz_type 只加载需要的「ID → 名称」映射（借 optionSources 的会话缓存） */
function refreshBizCtx() {
  const types = Array.from(new Set(logList.value.map(r => r.bizType).filter(Boolean)))
  if (!types.length) return
  ensureBizResolvers(types).then(ctx => { bizResolvers.value = ctx })
}

function initOptionSources() {
  loadUserOptions().then(list => { userOptions.value = list })
  watch(logList, refreshBizCtx, { immediate: true })
}

const logList = ref([])
const detailOpen = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const total = ref(0)
const detail = ref({})

const data = reactive({
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    bizModule: undefined,
    action: undefined,
    bizType: undefined,
    bizId: undefined,
    operatorUserId: undefined,
    sensitiveFlag: undefined
  }
})

const { queryParams } = toRefs(data)

/** 格式化 JSON 文本 */
function formatJson(raw) {
  if (!raw) {
    return '（无）'
  }
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch (e) {
    return raw
  }
}

const prettyBefore = computed(function () {
  return formatJson(detail.value.beforeJson)
})

const prettyAfter = computed(function () {
  return formatJson(detail.value.afterJson)
})

/** 查询审计日志列表 */
function getList() {
  loading.value = true
  listBizAuditLog(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    logList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    logList.value = []
    total.value = 0
    loading.value = false
  })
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
}

/** 查看审计日志详情 */
function handleDetail(row) {
  getBizAuditLog(row.id || ids.value[0]).then(response => {
    detail.value = response.data || {}
    detailOpen.value = true
  })
}

getList()
initOptionSources()
</script>

<style lang="scss" scoped>
/* 「业务对象」列的第二行：已有中文名时把业务编码保留下来，别为了好看把信息删掉 */
.biz-object-sub {
  margin-top: 2px;
  font-size: 12px;
  line-height: 16px;
  color: var(--el-text-color-secondary);
}

.json-title {
  margin-bottom: 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--el-text-color-regular);
}

.json-view {
  max-height: 380px;
  overflow: auto;
  padding: 12px;
  margin: 0;
  background: var(--el-fill-color-light);
  border-radius: 4px;
  font-size: 12px;
  line-height: 1.6;
}
</style>
