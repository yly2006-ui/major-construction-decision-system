<!--
  样本企业库（A 线 模块 01 · T01-5 · BR-ENT-01）
  数据源：/sztb/org/enterprise（CRUD）、/sztb/org/entChain（挂链关系）、/sztb/org/chain
  ⚠ 路径是 /sztb/org/enterprise，不是 sampleEnterprise（实体名 DimSampleEnterprise* 但路径不同）。
  说明：uscc 必填且全局唯一；删除是**物理删除**，被挂链/专家关系/岗位样本/产业证据引用时拒绝。
-->
<template>
  <div class="app-container">
    <!-- 页头 -->
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">样本企业库</h2>
      </div>
      <p class="mju-head-sub">共 {{ total }} 家企业</p>
    </div>

    <data-fallback-alert
      :show="degraded"
      title="企业接口未返回数据"
      description="请确认当前账号具备权限。"
    />

    <!-- 查询条 -->
    <el-form :model="query" inline class="page-card filter-card">
      <el-form-item label="企业名称">
        <el-input v-model="query.entName" placeholder="模糊查询" clearable style="width: 180px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="信用代码">
        <el-input v-model="query.uscc" placeholder="统一社会信用代码" clearable style="width: 190px"
          @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="属性">
        <el-select v-model="query.entAttr" placeholder="全部" clearable style="width: 140px">
          <el-option v-for="d in eval_ent_attr" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="状态">
        <el-select v-model="query.entStatus" placeholder="全部" clearable style="width: 120px">
          <el-option v-for="d in eval_ent_status" :key="d.value" :label="d.label" :value="d.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="来源">
        <el-select v-model="query.sourceType" placeholder="全部" clearable style="width: 130px">
          <el-option v-for="d in eval_ent_source" :key="d.value" :label="d.label" :value="d.value" />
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
        <span class="card-title-icon"><el-icon><OfficeBuilding /></el-icon></span>
        <span class="card-title">企业列表</span>
        <div class="card-head-extra">
        </div>
      </div>

      <!-- 操作条 -->
      <div class="toolbar">
        <!-- ★ 2026-10-08：写操作补权限门禁（本页此前一个 v-hasPermi 都没挂）。
             校领导是只读监督角色（只有 sztb:enterprise:list/query），
             不该出现「新增企业 / 修改 / 删除」。权限串与后端
             DimSampleEnterpriseController#@PreAuthorize 一一对应。 -->
        <el-button v-hasPermi="['sztb:enterprise:add']" type="primary" @click="openCreate">+ 新增企业</el-button>
        <el-button plain @click="load">刷新</el-button>
      </div>

    <el-table v-loading="loading" :data="rows" border stripe style="width: 100%">
      <el-table-column label="序号" type="index" :index="seqIndex(query)" align="center" width="70" />
      <el-table-column label="企业编码" width="110">
        <template #default="{ row }">{{ row.entCode || '—' }}</template>
      </el-table-column>
      <el-table-column label="企业名称" min-width="220" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.entName || '—' }}</template>
      </el-table-column>
      <el-table-column label="统一社会信用代码" width="200" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.uscc || '—' }}</template>
      </el-table-column>
      <el-table-column label="国标行业" width="140" :show-overflow-tooltip="true">
        <template #default="{ row }">{{ row.gbCode || row.gbId || '—' }}</template>
      </el-table-column>
      <el-table-column label="属性" width="110" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_ent_attr" :value="row.entAttr" />
        </template>
      </el-table-column>
      <el-table-column label="规模" width="90" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_ent_scale" :value="row.entScale" />
        </template>
      </el-table-column>
      <el-table-column label="来源" width="120" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_ent_source" :value="row.sourceType" />
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <dict-tag :options="eval_ent_status" :value="row.entStatus" />
        </template>
      </el-table-column>
      <el-table-column label="工商核验" width="100" align="center">
        <template #default="{ row }">
          <el-tag :type="row.checkFlag === '1' ? 'success' : 'info'" effect="plain">
            {{ row.checkFlag === '1' ? '已核验' : '未核验' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openChains(row)">挂链关系</el-button>
          <el-button v-hasPermi="['sztb:enterprise:edit']" link type="primary" size="small" @click="openEdit(row)">修改</el-button>
          <el-button v-hasPermi="['sztb:enterprise:remove']" link type="danger" size="small" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无企业数据" />
      </template>
    </el-table>

    <pagination v-show="total > 0" v-model:page="query.pageNum" v-model:limit="query.pageSize" :total="total"
      @pagination="load" />
    </div>

    <!-- 新增 / 修改 -->
    <el-dialog v-model="formVisible" :title="formTitle" width="660px" append-to-body>
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="130px">
        <el-form-item label="企业编码">
          <el-input v-model="form.entCode" placeholder="留空自动生成 E-XXX" :disabled="isEdit" />
        </el-form-item>
        <el-form-item label="企业名称" prop="entName">
          <el-input v-model="form.entName" />
        </el-form-item>
        <el-form-item label="统一社会信用代码" prop="uscc">
          <el-input v-model="form.uscc" placeholder="18 位" :disabled="isEdit" />
        </el-form-item>
        <el-form-item label="曾用名 / 别名" prop="aliasNames">
          <!-- ★★ alias_names 在库中是 **json 列**，后端已按 JSON 数组严格校验
               （服务端 `normalizeAliasNames`：非空白但不是数组 → 抛
                「别名格式非法，应为 JSON 数组，如 [\"某某软件公司\"]」）。
               所以这里**不能**再给一个让用户手打 JSON 的文本框 —— 用户天然会输
               「某某软件公司」这种纯文本，提交必被后端拒绝。
               改为标签式录入：回车/失焦即成一枚标签，提交时 stringify 成数组。 -->
          <div class="alias-editor">
            <el-tag
              v-for="(a, i) in aliasList"
              :key="a + i"
              closable
              size="small"
              type="info"
              class="alias-tag"
              @close="removeAlias(i)"
            >
              {{ a }}
            </el-tag>
            <el-input
              v-model="aliasInput"
              class="alias-input"
              size="small"
              placeholder="输入后回车添加"
              @keyup.enter="addAlias"
              @blur="addAlias"
            />
          </div>
          <div class="alias-hint">供 COI 模糊匹配；可添加多个曾用名 / 别名，留空表示不填</div>
        </el-form-item>
        <el-form-item label="国标行业">
          <el-select v-model="form.gbId" placeholder="请选择行业分类" filterable clearable style="width: 100%">
            <el-option v-for="g in gbOptions" :key="g.gbId" :label="`${g.gbCode} ${g.gbName}`" :value="g.gbId" />
          </el-select>
        </el-form-item>
        <el-form-item label="企业属性" prop="entAttr">
          <el-select v-model="form.entAttr" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in eval_ent_attr" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="规模">
          <el-select v-model="form.entScale" placeholder="请选择" clearable style="width: 100%">
            <el-option v-for="d in eval_ent_scale" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="来源">
          <el-select v-model="form.sourceType" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in eval_ent_source" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-select v-model="form.entStatus" placeholder="请选择" style="width: 100%">
            <el-option v-for="d in eval_ent_status" :key="d.value" :label="d.label" :value="d.value" />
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

    <!-- 挂链关系 -->
    <el-dialog v-model="chainVisible" title="企业挂链关系" width="760px" append-to-body>
      <div class="link-head">
        <span class="link-chain">{{ chainTarget?.entName }}</span>
        <el-button v-hasPermi="['sztb:entChain:add']" type="primary" size="small" @click="openChainCreate">+ 新增挂链</el-button>
      </div>
      <el-table v-loading="chainLoading" :data="chainRows" border stripe max-height="380">
        <el-table-column label="产业链" min-width="170" :show-overflow-tooltip="true">
          <template #default="{ row }">
            {{ chainNameMap[row.chainId] || row.chainId }}
          </template>
        </el-table-column>
        <el-table-column label="所在环节" min-width="150" :show-overflow-tooltip="true">
          <template #default="{ row }">
            {{ row.linkId === 0 || row.linkId == null ? '仅到链' : linkNameMap[row.linkId] || row.linkId }}
          </template>
        </el-table-column>
        <el-table-column label="本链角色" width="120" align="center">
          <template #default="{ row }">
            <dict-tag :options="eval_ent_attr" :value="row.entRole" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130" fixed="right">
          <template #default="{ row }">
            <el-button v-hasPermi="['sztb:entChain:edit']" link type="primary" size="small" @click="openChainEdit(row)">修改</el-button>
            <el-button v-hasPermi="['sztb:entChain:remove']" link type="danger" size="small" @click="handleChainDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="该企业暂无挂链关系" />
        </template>
      </el-table>
    </el-dialog>

    <!-- 新增 / 修改挂链 -->
    <el-dialog v-model="chainFormVisible" :title="chainFormTitle" width="560px" append-to-body>
      <el-form ref="chainFormRef" :model="chainForm" :rules="chainFormRules" label-width="120px">
        <el-form-item label="产业链" prop="chainId">
          <el-select v-model="chainForm.chainId" placeholder="请选择（**请先选链**）" filterable style="width: 100%"
            @change="onChainChange">
            <el-option v-for="c in chainOptions" :key="c.chainId" :label="`${c.chainCode} ${c.chainName}`"
              :value="c.chainId" />
          </el-select>
        </el-form-item>
        <el-form-item label="所在环节">
          <el-select v-model="chainForm.linkId" placeholder="不选表示仅到链" clearable filterable style="width: 100%">
            <el-option v-for="l in linkOptions" :key="l.linkId" :label="l.linkName" :value="l.linkId" />
          </el-select>
        </el-form-item>
        <el-form-item label="本链角色">
          <el-select v-model="chainForm.entRole" placeholder="请选择" clearable style="width: 100%">
            <el-option v-for="d in eval_ent_attr" :key="d.value" :label="d.label" :value="d.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="chainFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="chainSubmitting" @click="submitChainForm">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="SampleEnterprise">
import { getCurrentInstance, reactive, ref } from 'vue'
import { OfficeBuilding } from '@element-plus/icons-vue'

import DataFallbackAlert from '@/components/Mju/DataFallbackAlert.vue'
import { useSztbDict } from '@/utils/sztbDict'
import {
  listEnterprise,
  getEnterprise,
  addEnterprise,
  updateEnterprise,
  delEnterprise
} from '@/api/sztb/org/enterprise'
import {
  listEntChain,
  addEntChain,
  updateEntChain,
  delEntChain
} from '@/api/sztb/org/entChain'
import { listChain } from '@/api/sztb/org/chain'
import { listChainLink } from '@/api/sztb/org/chainLink'
import { listGbIndustry } from '@/api/sztb/org/gbIndustry'

const { proxy } = getCurrentInstance()
const dicts = useSztbDict(
  'eval_ent_attr',
  'eval_ent_scale',
  'eval_ent_source',
  'eval_ent_status'
)
const eval_ent_attr = dicts.eval_ent_attr
const eval_ent_scale = dicts.eval_ent_scale
const eval_ent_source = dicts.eval_ent_source
const eval_ent_status = dicts.eval_ent_status

const loading = ref(false)
const degraded = ref(false)
const rows = ref([])
const total = ref(0)

const query = reactive({
  entName: '',
  uscc: '',
  entAttr: '',
  entStatus: '',
  sourceType: '',
  pageNum: 1,
  pageSize: 10
})

const gbOptions = ref([])

async function load() {
  loading.value = true
  try {
    const res = await listEnterprise(query)
    rows.value = res.rows || []
    total.value = res.total || 0
    degraded.value = false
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
  query.entName = ''
  query.uscc = ''
  query.entAttr = ''
  query.entStatus = ''
  query.sourceType = ''
  handleQuery()
}

/* ---------- 企业 CRUD ---------- */

const formVisible = ref(false)
const formTitle = ref('新增企业')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref()
/**
 * ★ 表单里的 aliasNames 保持**字符串**（json 列的原样文本），因为它是提交给后端的字段。
 *   但界面不再直接编辑它，而是编辑 `aliasList`（字符串数组），
 *   由 `aliasList` ↔ `form.aliasNames` 做双向同步（见 syncAliasesFromForm / commitAliases）。
 */
const defaultForm = () => ({
  entId: null,
  entCode: '',
  entName: '',
  uscc: '',
  aliasNames: '',
  gbId: null,
  entAttr: 'normal',
  entScale: '',
  sourceType: 'office',
  entStatus: 'active',
  remark: ''
})
const form = reactive(defaultForm())

/* ---------- 别名（json 列 ↔ 标签数组） ---------- */

/** 界面上的别名标签数组 */
const aliasList = ref([])
/** 输入框里正在输入的别名 */
const aliasInput = ref('')

/**
 * 把库里的 JSON 文本解析成标签数组。
 *
 * ★ 必须容错：列是 json 列，但历史数据可能有 null / '' / 非数组，
 *   任何一种都不能让整个弹窗炸掉 —— 解析失败就退化成空数组（等价于「没填别名」）。
 * ★ 兼容后端可能返回**已解析的数组**（Jackson 反序列化 json 列时）：
 *   实测当前返回的是字符串，但两种都接住更稳。
 */
function parseAliases(raw) {
  if (raw == null || raw === '') return []
  if (Array.isArray(raw)) return raw.map((x) => String(x)).filter(Boolean)
  try {
    const parsed = JSON.parse(String(raw))
    if (Array.isArray(parsed)) return parsed.map((x) => String(x)).filter(Boolean)
    // 合法 JSON 但不是数组（如库里有历史标量）——按单个别名处理，避免静默丢数据
    return parsed == null ? [] : [String(parsed)]
  } catch (e) {
    return []
  }
}

/** 由 form.aliasNames 反向填充标签数组（打开弹窗时调用） */
function syncAliasesFromForm() {
  aliasList.value = parseAliases(form.aliasNames)
  aliasInput.value = ''
}

/** 把标签数组写回 form.aliasNames（提交前调用） */
function commitAliases() {
  // ★ 空数组提交空串：后端 normalizeAliasNames 把空白一律按「未填」处理
  //   （新增走列默认 NULL，编辑走「不变更」），不会被判非法 JSON。
  form.aliasNames = aliasList.value.length ? JSON.stringify(aliasList.value) : ''
}

function addAlias() {
  const v = aliasInput.value.trim()
  aliasInput.value = ''
  if (!v) return
  if (aliasList.value.includes(v)) return
  aliasList.value.push(v)
}

function removeAlias(i) {
  aliasList.value.splice(i, 1)
}

const formRules = {
  entName: [{ required: true, message: '请输入企业名称', trigger: 'blur' }],
  uscc: [{ required: true, message: '请输入统一社会信用代码', trigger: 'blur' }],
  entAttr: [{ required: true, message: '请选择企业属性', trigger: 'change' }]
}

function openCreate() {
  Object.assign(form, defaultForm())
  syncAliasesFromForm()
  isEdit.value = false
  formTitle.value = '新增企业'
  formVisible.value = true
  if (!gbOptions.value.length) loadGbOptions()
}

async function openEdit(row) {
  Object.assign(form, defaultForm())
  isEdit.value = true
  formTitle.value = '修改企业'
  try {
    const res = await getEnterprise(row.entId)
    Object.assign(form, res.data || row)
  } catch (e) {
    Object.assign(form, row)
  }
  syncAliasesFromForm()
  formVisible.value = true
  if (!gbOptions.value.length) loadGbOptions()
}

async function submitForm() {
  // 把标签数组落回 aliasNames（json 文本）——必须在校验/提交之前
  addAlias()
  commitAliases()
  const ok = await formRef.value?.validate().catch(() => false)
  if (!ok) return
  submitting.value = true
  try {
    if (isEdit.value) {
      await updateEnterprise(form)
      proxy.$modal.msgSuccess('修改成功')
    } else {
      await addEnterprise(form)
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
    .confirm(`确认删除企业「${row.entName}」？删除为物理删除，被挂链/专家关系/岗位样本/产业证据引用时会拒绝。`)
    .then(async () => {
      await delEnterprise(row.entId)
      proxy.$modal.msgSuccess('删除成功')
      load()
    })
    .catch(() => {})
}

/* ---------- 挂链关系 ---------- */

const chainVisible = ref(false)
const chainLoading = ref(false)
const chainRows = ref([])
const chainTarget = ref(null)
const chainNameMap = ref({})
const linkNameMap = ref({})
const chainOptions = ref([])
const linkOptions = ref([])

async function loadChainOptions() {
  if (chainOptions.value.length) return
  try {
    const res = await listChain({ pageNum: 1, pageSize: 200 })
    const list = res.rows || []
    chainOptions.value = list
    const m = {}
    list.forEach((c) => {
      m[c.chainId] = c.chainName
    })
    chainNameMap.value = m
  } catch (e) {
    chainOptions.value = []
  }
}

async function loadLinks() {
  if (!chainTarget.value) return
  chainLoading.value = true
  try {
    const res = await listEntChain({ entId: chainTarget.value.entId, pageNum: 1, pageSize: 100 })
    const list = res.rows || []
    chainRows.value = list
    // 补齐链名 / 环节名（entChain 契约只有 ID，无展示名回填）
    const missingChains = [...new Set(list.map((r) => r.chainId).filter(Boolean))].filter(
      (id) => !chainNameMap.value[id]
    )
    if (missingChains.length) {
      await loadChainOptions()
    }
    // 逐链拉环节，建立 linkId → linkName 映射
    const linkIds = [...new Set(list.map((r) => r.linkId).filter((id) => id && id !== 0))]
    const map = { ...linkNameMap.value }
    await Promise.all(
      [...new Set(list.map((r) => r.chainId).filter(Boolean))].map(async (cid) => {
        try {
          const r = await listChainLink({ chainId: cid, pageNum: 1, pageSize: 100 })
          ;(r.rows || []).forEach((l) => {
            map[l.linkId] = l.linkName
          })
        } catch (e) {
          /* 忽略单链失败 */
        }
      })
    )
    linkNameMap.value = map
  } catch (e) {
    chainRows.value = []
  } finally {
    chainLoading.value = false
  }
}

async function openChains(row) {
  chainTarget.value = row
  chainVisible.value = true
  await loadChainOptions()
  loadLinks()
}

const chainFormVisible = ref(false)
const chainFormTitle = ref('新增挂链')
const chainSubmitting = ref(false)
const chainFormRef = ref()
const defaultChainForm = () => ({
  id: null,
  entId: null,
  chainId: null,
  linkId: null,
  entRole: ''
})
const chainForm = reactive(defaultChainForm())

const chainFormRules = {
  chainId: [{ required: true, message: '请选择产业链', trigger: 'change' }]
}

/** 换链后重新拉该链的环节；并清空已选环节（环节必须属于新链） */
async function onChainChange(chainId) {
  chainForm.linkId = null
  linkOptions.value = []
  if (!chainId) return
  try {
    const res = await listChainLink({ chainId, pageNum: 1, pageSize: 100 })
    linkOptions.value = res.rows || []
  } catch (e) {
    linkOptions.value = []
  }
}

async function openChainCreate() {
  Object.assign(chainForm, defaultChainForm())
  chainForm.entId = chainTarget.value.entId
  linkOptions.value = []
  chainFormTitle.value = '新增挂链'
  chainFormVisible.value = true
  await loadChainOptions()
}

async function openChainEdit(row) {
  Object.assign(chainForm, defaultChainForm(), row)
  chainFormTitle.value = '修改挂链'
  chainFormVisible.value = true
  await loadChainOptions()
  await onChainChange(row.chainId)
  chainForm.linkId = row.linkId || null
}

async function submitChainForm() {
  const ok = await chainFormRef.value?.validate().catch(() => false)
  if (!ok) return
  chainSubmitting.value = true
  try {
    const payload = { ...chainForm }
    // linkId 为空表示仅到链，按契约传 0（不是 null）
    if (payload.linkId === null || payload.linkId === undefined) payload.linkId = 0
    if (chainForm.id) {
      await updateEntChain(payload)
      proxy.$modal.msgSuccess('修改成功')
    } else {
      await addEntChain(payload)
      proxy.$modal.msgSuccess('新增成功')
    }
    chainFormVisible.value = false
    loadLinks()
  } finally {
    chainSubmitting.value = false
  }
}

function handleChainDelete(row) {
  proxy.$modal
    .confirm('确认删除该挂链关系？')
    .then(async () => {
      await delEntChain(row.id)
      proxy.$modal.msgSuccess('删除成功')
      loadLinks()
    })
    .catch(() => {})
}

load()
</script>

<style lang="scss" scoped>
.toolbar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.toolbar-note {
  font-size: 12px;
  color: var(--mju-text-muted, #9ca3af);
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

/* ---------- 别名标签录入 ---------- */
.alias-editor {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  width: 100%;
  min-height: 32px;
  padding: 3px 8px;
  border: 1px solid var(--el-border-color, #dcdfe6);
  border-radius: 4px;
  background: #fff;
  transition: border-color 0.2s;

  &:hover {
    border-color: var(--el-border-color-hover, #c0c4cc);
  }

  &:focus-within {
    border-color: var(--el-color-primary, #0a57f0);
  }
}

.alias-tag {
  flex-shrink: 0;
}

/* 输入框去边框，融进外层容器 */
.alias-input {
  flex: 1;
  min-width: 120px;

  :deep(.el-input__wrapper) {
    box-shadow: none !important;
    padding: 0;
    background: transparent;
  }
}

.alias-hint {
  width: 100%;
  font-size: 12px;
  line-height: 1.5;
  color: var(--mju-text-muted, #9ca3af);
}
</style>
