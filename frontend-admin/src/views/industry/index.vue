<template>
  <div class="app-container">
    <!-- 页头 -->
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">产业链库</h2>
      </div>
      <p class="mju-head-sub">共 {{ total }} 条产业链</p>
    </div>

    <data-fallback-alert
      :show="degraded"
      title="产业链接口未返回数据"
    />

    <!-- 查询条 -->
    <el-form :model="query" inline class="page-card filter-card">
      <el-form-item label="链编码">
        <el-input v-model="query.chainCode" placeholder="请输入链编码" clearable style="width: 140px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="链名">
        <el-input v-model="query.chainName" placeholder="请输入链名" clearable style="width: 180px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="属性">
        <el-select v-model="query.chainAttr" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="d in eval_chain_attr" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.chainStatus" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="d in eval_chain_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="来源">
        <el-select v-model="query.sourceType" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="d in eval_chain_source" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <!-- 列表 -->
    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Share /></el-icon></span>
        <span class="card-title">产业链列表</span>
      </div>

      <div class="toolbar">
        <el-button v-hasPermi="['sztb:chain:add']" type="primary" @click="openCreate">+ 新增产业链</el-button>
        <el-button plain @click="load">刷新</el-button>
      </div>

    <el-table v-loading="loading" :data="rows" border stripe style="width: 100%">
      <el-table-column label="链编码" width="120">
        <template #default="{ row }">{{ row.chainCode || '—' }}</template>
      </el-table-column>
      <el-table-column label="产业链名称" min-width="200" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.chainName || '—' }}</template>
      </el-table-column>
      <el-table-column label="国标行业" width="150" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.gbCode || row.gbId || '—' }}</template>
      </el-table-column>
      <el-table-column label="属性标签" width="100" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_chain_attr" :value="row.chainAttr" />
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_chain_status" :value="row.chainStatus" />
        </template>
      </el-table-column>
      <el-table-column label="来源" width="110" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_chain_source" :value="row.sourceType" />
        </template>
      </el-table-column>
      <el-table-column label="环节数" width="90" align="center">
        <template #default="{ row }">
          <el-tag type="info" effect="plain">{{ row.linkCount ?? 0 }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="关联企业" width="110" align="center">
        <template #default="{ row }">
          <span v-if="entStatMap[row.chainId] === undefined" class="cell-muted">…</span>
          <el-tooltip v-else-if="entStatMap[row.chainId] === null" content="挂链统计查询失败" placement="top">
            <span class="cell-muted">—</span>
          </el-tooltip>
          <el-link v-else type="primary" :underline="false" @click="openEnt(row)">
            <el-tag :type="entStatMap[row.chainId].count ? 'primary' : 'info'" effect="plain">
              {{ entStatMap[row.chainId].count }}
            </el-tag>
          </el-link>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openLinks(row)">环节序列</el-button>
          <!-- 主链维护：仅对具备 sztb:chain:edit/remove 的角色（教务处/学院管理员）显示 -->
          <el-button v-hasPermi="['sztb:chain:edit']" link type="primary" size="small" @click="openEdit(row)">修改</el-button>
          <el-button v-hasPermi="['sztb:chain:remove']" link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无产业链数据" />
      </template>
    </el-table>

    <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total"
      @pagination="load" />
    </div>

    <!-- 新增 / 修改 -->
    <el-dialog v-model="formVisible" :title="formTitle" width="620px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="120px">
        <el-form-item label="链编码">
          <el-input v-model="form.chainCode" placeholder="留空自动生成 IC-XXX" :disabled="isEdit" />
        </el-form-item>
        <el-form-item label="产业链名称" prop="chainName">
          <el-input v-model="form.chainName" placeholder="如 新一代信息技术产业链" />
        </el-form-item>
        <el-form-item label="国标行业" prop="gbId">
          <el-select v-model="form.gbId" placeholder="请选择行业分类" filterable style="width: 100%">
            <el-option v-for="g in gbOptions" :key="g.gbId" :label="`${g.gbCode} ${g.gbName}`" :value="g.gbId" />
          </el-select>
        </el-form-item>
        <el-form-item label="属性标签" prop="chainAttr">
          <el-select v-model="form.chainAttr" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in eval_chain_attr" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.chainStatus" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in eval_chain_status" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="form.sourceType" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in eval_chain_source" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 环节序列 -->
    <el-dialog v-model="linkVisible" title="产业链环节序列" width="760px" append-to-body>
      <div class="link-head">
        <span class="link-chain">{{ linkTarget?.chainName }}</span>
        <el-button v-hasPermi="['sztb:chainLink:add']" type="primary" size="small" @click="openLinkCreate">+ 新增环节</el-button>
      </div>
      <el-table v-loading="linkLoading" :data="linkRows" border stripe max-height="380">
        <el-table-column label="序号" width="80" align="center">
          <template #default="{ row }">{{ row.linkOrder ?? '—' }}</template>
        </el-table-column>
        <el-table-column label="环节编码" width="120">
          <template #default="{ row }">{{ row.linkCode || '—' }}</template>
        </el-table-column>
        <el-table-column label="环节名称" min-width="180">
          <template #default="{ row }">{{ row.linkName || '—' }}</template>
        </el-table-column>
        <!-- 链段层级：图 2 岗位图按它（上/中/下游）把环节归位，未配置的环节在四图页会告警 -->
        <el-table-column label="链段层级" width="110" align="center">
          <template #default="{ row }">
            <dict-tag v-if="row.stageLevel" :options="eval_chain_stage" :value="row.stageLevel" />
            <span v-else class="stage-empty">未配置</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === '0' ? 'success' : 'info'" effect="plain">
              {{ row.status === '0' ? '正常' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPermi="['sztb:chainLink:edit']" link type="primary" size="small" @click="openLinkEdit(row)">修改</el-button>
            <el-button v-hasPermi="['sztb:chainLink:remove']" link type="danger" size="small" @click="handleLinkDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="该链暂无环节" />
        </template>
      </el-table>
    </el-dialog>

    <!-- 新增 / 修改环节 -->
    <el-dialog v-model="linkFormVisible" :title="linkFormTitle" width="520px" append-to-body>
      <el-form ref="linkFormRef" :model="linkForm" :rules="linkFormRules" label-width="110px">
        <el-form-item label="环节编码">
          <el-input v-model="linkForm.linkCode" placeholder="如 L-01" />
        </el-form-item>
        <el-form-item label="环节名称" prop="linkName">
          <el-input v-model="linkForm.linkName" placeholder="如 研发设计" />
        </el-form-item>
        <el-form-item label="环节序号" prop="linkOrder">
          <el-input-number v-model="linkForm.linkOrder" :min="1" :max="99" />
        </el-form-item>
        <el-form-item label="链段层级" prop="stageLevel">
          <el-select v-model="linkForm.stageLevel" placeholder="未配置（上/中/下游）" clearable style="width: 100%">
            <el-option v-for="d in eval_chain_stage" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="linkForm.status">
            <el-radio value="0">正常</el-radio>
            <el-radio value="1">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="linkForm.remark" type="textarea" :rows="2" />
        </el-form-item>
        <el-alert v-if="isLinkEdit" type="warning" :closable="false" show-icon>
          环节不允许变更所属产业链
        </el-alert>
      </el-form>
      <template #footer>
        <el-button @click="linkFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="linkSubmitting" @click="submitLinkForm">确定</el-button>
      </template>
    </el-dialog>

    <!-- 关联企业明细：一条挂接 = 企业 × 链 × 环节，同一企业可挂多个环节 -->
    <el-dialog v-model="entVisible" width="760px" append-to-body :title="`关联企业 · ${entTarget?.chainName || ''}`">
      <div class="ent-head">
        <span class="ent-summary">
          共 <b>{{ entDetailRows.length }}</b> 条挂接，涉及 <b>{{ entDetailEntCount }}</b> 家企业
        </span>
        <span class="ent-note">已逻辑删除的挂接不计入</span>
      </div>
      <el-table v-loading="entDetailLoading" :data="entDetailRows" border stripe max-height="380">
        <el-table-column label="企业名称" min-width="230" :show-overflow-tooltip="true">
          <template #default="{ row }">{{ row.entName }}</template>
        </el-table-column>
        <el-table-column label="所在环节" min-width="170">
          <template #default="{ row }">{{ row.linkName }}</template>
        </el-table-column>
        <el-table-column label="链上角色" width="120" align="center">
          <template #default="{ row }">
            <dict-tag v-if="row.entRole" :options="eval_ent_attr" :value="row.entRole" />
            <span v-else class="cell-muted">—</span>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="该链暂无企业挂接" />
        </template>
      </el-table>
      <template #footer>
        <el-button @click="entVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="IndustryChain">
import { computed, getCurrentInstance, reactive, ref } from 'vue'
import { Share } from '@element-plus/icons-vue'

import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useSztbDict } from '@/utils/sztbDict'
import {
  listChain,
  getChain,
  addChain,
  updateChain,
  delChain
} from '@/api/sztb/org/chain'
import {
  listChainLink,
  addChainLink,
  updateChainLink,
  delChainLink
} from '@/api/sztb/org/chainLink'
import { listGbIndustry } from '@/api/sztb/org/gbIndustry'
import { listEntChain } from '@/api/sztb/org/entChain'
import { listEnterprise } from '@/api/sztb/org/enterprise'

const { proxy } = getCurrentInstance()
// eval_chain_stage = 链段层级（up 上游 / mid 中游 / down 下游），后端 DimChainLink.stageLevel 的取值域
// eval_ent_attr = 企业在本链环节中的角色（dragon 链上龙头 / dragon_support 龙头配套 / normal 一般）
const dicts = useSztbDict(
  'eval_chain_attr',
  'eval_chain_status',
  'eval_chain_source',
  'eval_chain_stage',
  'eval_ent_attr'
)
const eval_chain_attr = dicts.eval_chain_attr
const eval_chain_status = dicts.eval_chain_status
const eval_chain_source = dicts.eval_chain_source
const eval_chain_stage = dicts.eval_chain_stage
const eval_ent_attr = dicts.eval_ent_attr

const loading = ref(false)
const degraded = ref(false)
const rows = ref([])
const total = ref(0)

const query = reactive({
  chainCode: '',
  chainName: '',
  chainAttr: '',
  chainStatus: '',
  sourceType: '',
  pageNum: 1,
  pageSize: 10
})

/** 行业分类下拉 */
const gbOptions = ref([])

/**
 * 关联企业统计：chainId -> { count, rows }（查询失败记 null，不静默降级）
 *
 * ★ 数据源是 `dim_enterprise_chain`（企业×产业链×环节三元挂接），**不是** `major_count`。
 *   `dim_industry_chain.major_count`（页面原「关联专业数」列）后端**从未维护**，全库恒 0，
 *   与真实挂接完全脱节；后端要修得加 syncChainMajorCount 或在 pageQuery 里 join 统计。
 * ★ `/sztb/org/entChain/list` 固定只返 del_flag=0 —— **已逻辑删除的挂接不计入**；
 *   且该接口**无行级收窄**（挂链关系全校共享），所以同一条链各角色看到的数是一致的，
 *   不像产业图挂接（industryMap/list 强制带 submissionId 且按角色收窄）。
 */
const entStatMap = ref({})
const entStatLoading = ref(false)
/** entId -> 企业名称（明细弹窗用，拿不到就回落 ID） */
const entOptions = ref({})

/** 逐链统计关联企业数（只统计当前页的链，避免全量 N+1） */
async function loadEntStats(list) {
  entStatMap.value = {}
  if (!list.length) return
  entStatLoading.value = true
  const results = await Promise.allSettled(
    list.map((r) => listEntChain({ chainId: r.chainId, pageNum: 1, pageSize: 999 }))
  )
  const map = {}
  list.forEach((r, i) => {
    const item = results[i]
    if (item.status === 'fulfilled') {
      const linkRows = item.value?.rows || []
      // 同一家企业可能挂在本链的多个环节上 ⇒ 按 entId 去重才是「关联企业数」
      const ids = [...new Set(linkRows.map((x) => x.entId).filter((v) => v != null))]
      map[r.chainId] = { count: ids.length, rows: linkRows }
    } else {
      map[r.chainId] = null
    }
  })
  entStatMap.value = map
  entStatLoading.value = false
}

/** 产业链列表（A 线 TableDataInfo 平铺信封） */
async function load() {
  loading.value = true
  try {
    const res = await listChain(query)
    rows.value = res.rows || []
    total.value = res.total || 0
    degraded.value = false
    loadEntStats(rows.value)
  } catch (e) {
    rows.value = []
    total.value = 0
    degraded.value = true
  } finally {
    loading.value = false
  }
}

async function loadGbOptions() {
  try {
    const res = await listGbIndustry({ pageNum: 1, pageSize: 200 })
    gbOptions.value = res.rows || []
  } catch (e) {
    gbOptions.value = []
  }
}

function handleQuery() {
  query.pageNum = 1
  load()
}

function resetQuery() {
  query.chainCode = ''
  query.chainName = ''
  query.chainAttr = ''
  query.chainStatus = ''
  query.sourceType = ''
  handleQuery()
}

/* ---------- 链 CRUD ---------- */

const formVisible = ref(false)
const formTitle = ref('新增产业链')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref()
const defaultForm = () => ({
  chainId: null,
  chainCode: '',
  chainName: '',
  gbId: null,
  chainAttr: 'normal',
  chainStatus: 'active',
  sourceType: 'office',
  remark: ''
})
const form = reactive(defaultForm())

const formRules = {
  chainName: [{ required: true, message: '请输入产业链名称', trigger: 'blur' }],
  gbId: [{ required: true, message: '请选择国标行业分类', trigger: 'change' }],
  chainAttr: [{ required: true, message: '请选择属性标签', trigger: 'change' }]
}

function openCreate() {
  Object.assign(form, defaultForm())
  isEdit.value = false
  formTitle.value = '新增产业链'
  formVisible.value = true
  if (!gbOptions.value.length) loadGbOptions()
}

async function openEdit(row) {
  Object.assign(form, defaultForm())
  isEdit.value = true
  formTitle.value = '修改产业链'
  try {
    const res = await getChain(row.chainId)
    Object.assign(form, res.data || row)
  } catch (e) {
    Object.assign(form, row)
  }
  formVisible.value = true
  if (!gbOptions.value.length) loadGbOptions()
}

async function submitForm() {
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateChain(form)
      proxy.$modal.msgSuccess('修改成功')
    } else {
      await addChain(form)
      proxy.$modal.msgSuccess('新增成功')
    }
    formVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

function handleDelete(row) {
  proxy.$modal
    .confirm(`确认删除产业链「${row.chainName}」？链下有环节或被企业挂接时会拒绝删除。`)
    .then(async () => {
      await delChain(row.chainId)
      proxy.$modal.msgSuccess('删除成功')
      load()
    })
    .catch(() => {})
}

/* ---------- 环节序列 ---------- */

const linkVisible = ref(false)
const linkLoading = ref(false)
const linkRows = ref([])
const linkTarget = ref(null)

async function loadLinks() {
  if (!linkTarget.value) return
  linkLoading.value = true
  try {
    const res = await listChainLink({ chainId: linkTarget.value.chainId, pageNum: 1, pageSize: 100 })
    linkRows.value = res.rows || []
  } catch (e) {
    linkRows.value = []
  } finally {
    linkLoading.value = false
  }
}

function openLinks(row) {
  linkTarget.value = row
  linkVisible.value = true
  loadLinks()
}

const linkFormVisible = ref(false)
const linkFormTitle = ref('新增环节')
const isLinkEdit = ref(false)
const linkSubmitting = ref(false)
const linkFormRef = ref()
const defaultLinkForm = () => ({
  linkId: null,
  chainId: null,
  linkCode: '',
  linkName: '',
  linkOrder: 1,
  stageLevel: '',
  status: '0',
  remark: ''
})
const linkForm = reactive(defaultLinkForm())

const linkFormRules = {
  linkName: [{ required: true, message: '请输入环节名称', trigger: 'blur' }],
  linkOrder: [{ required: true, message: '请输入环节序号', trigger: 'change' }]
}

function openLinkCreate() {
  Object.assign(linkForm, defaultLinkForm())
  linkForm.chainId = linkTarget.value.chainId
  // 序号默认接在现有环节之后
  linkForm.linkOrder = (linkRows.value.length || 0) + 1
  isLinkEdit.value = false
  linkFormTitle.value = '新增环节'
  linkFormVisible.value = true
}

function openLinkEdit(row) {
  Object.assign(linkForm, defaultLinkForm(), row, { stageLevel: row.stageLevel || '' })
  isLinkEdit.value = true
  linkFormTitle.value = '修改环节'
  linkFormVisible.value = true
}

/**
 * 环节提交载荷
 *
 * 后端 DimChainLinkUpdate 是**部分更新**：MyBatis-Plus updateById 只写非 null 字段，
 * 接口注释口径为「不传表示未变更」，所以链段层级要分两条路：
 *  - 新增：没选就**不带该字段**，让库列保持 NULL（= 未配置）；
 *  - 编辑：显式带空串 —— 空串能过服务层字典校验（StringUtils.isNotEmpty 为假），也能被
 *    updateById 写下去，用来表达「从上游/中游/下游改回未配置」；只把字段删掉是清不掉的。
 */
function buildLinkPayload() {
  const payload = { ...linkForm }
  if (isLinkEdit.value) {
    payload.stageLevel = payload.stageLevel || ''
  } else if (!payload.stageLevel) {
    delete payload.stageLevel
  }
  return payload
}

async function submitLinkForm() {
  const ok = await linkFormRef.value?.validate().catch(() => false)
  if (!ok) return
  linkSubmitting.value = true
  try {
    const payload = buildLinkPayload()
    if (isLinkEdit.value) {
      await updateChainLink(payload)
      proxy.$modal.msgSuccess('修改成功')
    } else {
      await addChainLink(payload)
      proxy.$modal.msgSuccess('新增成功')
    }
    linkFormVisible.value = false
    loadLinks()
    load()
  } finally {
    linkSubmitting.value = false
  }
}

function handleLinkDelete(row) {
  proxy.$modal
    .confirm(`确认删除环节「${row.linkName}」？被企业挂接的环节会拒绝删除。`)
    .then(async () => {
      await delChainLink(row.linkId)
      proxy.$modal.msgSuccess('删除成功')
      loadLinks()
      load()
    })
    .catch(() => {})
}

/* ---------- 关联企业明细 ---------- */

const entVisible = ref(false)
const entTarget = ref(null)
const entDetailLoading = ref(false)
/** linkId -> 环节名称（挂接行 linkId=0 表示「仅到链」） */
const entLinkNames = ref({})

/** 企业名称映射（拉一次即可；失败不阻塞，明细回落 ID） */
async function loadEntOptions() {
  if (Object.keys(entOptions.value).length) return
  try {
    const res = await listEnterprise({ pageNum: 1, pageSize: 999 })
    const map = {}
    ;(res.rows || []).forEach((e) => {
      map[e.entId] = e.entName || e.entCode || '企业#' + e.entId
    })
    entOptions.value = map
  } catch (e) {
    entOptions.value = {}
  }
}

async function openEnt(row) {
  entTarget.value = row
  entVisible.value = true
  entDetailLoading.value = true
  try {
    const [links] = await Promise.all([
      listChainLink({ chainId: row.chainId, pageNum: 1, pageSize: 200 }).catch(() => ({ rows: [] })),
      loadEntOptions()
    ])
    const m = {}
    ;(links.rows || []).forEach((l) => {
      m[l.linkId] = l.linkName
    })
    entLinkNames.value = m
  } finally {
    entDetailLoading.value = false
  }
}

/** 当前链的挂接明细：补上企业名称 / 环节名称 */
const entDetailRows = computed(() => {
  const stat = entStatMap.value[entTarget.value?.chainId]
  const rows = stat?.rows || []
  return rows.map((r) => ({
    ...r,
    entName: entOptions.value[r.entId] || '企业#' + r.entId,
    // linkId=0 = 只挂到链、未指定环节
    linkName: r.linkId ? entLinkNames.value[r.linkId] || '环节#' + r.linkId : '仅到链（未指定环节）'
  }))
})

/** 明细里的企业数（模板里用不了 Set，故单独算） */
const entDetailEntCount = computed(() => new Set(entDetailRows.value.map((r) => r.entId)).size)

load()
</script>

<style lang="scss" scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.link-head {
  display: flex;
  align-items: center;
  margin-bottom: 12px;
}

.link-chain {
  font-weight: 600;
  color: var(--mju-text-primary, #1f2937);
}

.link-head .el-button {
  margin-left: auto;
}

/* 表单行内说明（与 org/major、output/lists 等页同款，本工程为逐页 scoped 定义） */
.form-tip {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  line-height: 18px;
  color: #909399;
}

/* 环节未配置链段层级（stage_level 为空/NULL，四图页会按「未配置分段」处理） */
.stage-empty {
  font-size: 12px;
  color: #c0c4cc;
}

/* 统计未维护 / 查询失败 / 加载中的占位（不拿 0 冒充真实值） */
.cell-muted {
  color: #c0c4cc;
}

.ent-head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.ent-summary {
  font-size: 13px;
  color: var(--mju-text-regular, #606266);
}

.ent-note {
  font-size: 12px;
  color: #909399;
}
</style>
