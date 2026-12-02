<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">清单输出</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="批次" prop="batchId">
        <el-select
          v-model="queryParams.batchId"
          placeholder="请选择批次"
          clearable
          filterable
          :loading="batchOptionsLoading"
          style="width: 230px"
        >
          <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="清单类型" prop="listType">
        <el-select v-model="queryParams.listType" placeholder="请选择清单类型" clearable style="width: 180px">
          <el-option v-for="dict in eval_list_type" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="清单状态" prop="listStatus">
        <el-select v-model="queryParams.listStatus" placeholder="请选择清单状态" clearable style="width: 180px">
          <el-option v-for="dict in eval_list_status" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Tickets /></el-icon></span>
        <span class="card-title">清单列表</span>
      </div>

    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="MagicStick" @click="handleGenerate" v-hasPermi="['sztb:list:generate']">生成清单</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="warning" plain icon="Lock" :disabled="single" @click="handleLock" v-hasPermi="['sztb:list:lock']">锁定清单</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="success" plain icon="Download" :disabled="single" :loading="exportExcelLoading" @click="handleExportExcel" v-hasPermi="['sztb:list:export']">导出 Excel</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="info" plain icon="Upload" :disabled="single" @click="handleExport" v-hasPermi="['sztb:list:export']">报送登记</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="listData" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="批次" align="center" width="180" :show-overflow-tooltip="true">
        <template #default="scope">
          <span>{{ scope.row.batchName || batchLabel(scope.row.batchId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="学年" align="center" width="130">
        <template #default="scope">
          <span>{{ scope.row.yearName || yearLabel(scope.row.yearId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="清单类型" align="center" prop="listType" width="150">
        <template #default="scope">
          <dict-tag :options="eval_list_type" :value="scope.row.listType" />
        </template>
      </el-table-column>
      <el-table-column label="清单版本" align="center" prop="listVersion" width="110" />
      <el-table-column label="状态" align="center" prop="listStatus" width="130">
        <template #default="scope">
          <dict-tag :options="eval_list_status" :value="scope.row.listStatus" />
        </template>
      </el-table-column>
      <el-table-column label="条目数" align="center" prop="itemCount" width="90" />
      <el-table-column label="水印文本" align="center" prop="watermarkText" :show-overflow-tooltip="true" />
      <el-table-column label="生成时间" align="center" prop="generatedAt" width="160" />
      <el-table-column label="锁定时间" align="center" prop="lockedAt" width="160" />
      <el-table-column label="操作" align="center" width="240" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="View" @click="handleDetail(scope.row)">条目</el-button>
          <el-button link type="primary" icon="Download" v-hasPermi="['sztb:list:export']" @click="handleExportExcel(scope.row)">导出</el-button>
          <!-- 行内锁定：已锁定的行不显示（后端会拒「重复锁定」）。
               其余状态（draft 待党委会审议 / approved 已审定 / unlocked 已解锁）都允许锁定 -->
          <el-button
            v-if="scope.row.listStatus !== 'locked'"
            link type="warning" icon="Lock"
            v-hasPermi="['sztb:list:lock']"
            @click="handleLock(scope.row)"
          >锁定</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog title="生成三张清单" v-model="generateOpen" width="520px" append-to-body>
      <el-form ref="generateRef" :model="generateForm" :rules="generateRules" label-width="100px">
        <el-form-item label="批次" prop="batchId">
          <el-select
            v-model="generateForm.batchId"
            placeholder="请选择批次"
            filterable
            :loading="batchOptionsLoading"
            style="width: 100%"
          >
            <el-option v-for="opt in batchOptions" :key="opt.value" :label="opt.label" :value="opt.value" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="generateLoading" @click="submitGenerateForm">确 定</el-button>
          <el-button @click="generateOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="报送导出文件登记" v-model="exportOpen" width="560px" append-to-body>
      <el-form ref="exportRef" :model="exportForm" :rules="exportRules" label-width="100px">
        <el-form-item label="批次">
          <el-input v-model="exportForm.batchName" disabled />
        </el-form-item>
        <!-- <el-form-item label="清单ID">
          <el-input v-model="exportForm.listId" disabled />
        </el-form-item> -->
        <el-form-item label="导出文件" prop="fileId">
          <el-upload
            :show-file-list="false"
            :http-request="handleUploadExportFile"
            :before-upload="beforeUploadExportFile"
          >
            <el-button type="primary" plain icon="Upload" :loading="uploadLoading">上传文件</el-button>
          </el-upload>
          <div v-if="exportForm.fileId" class="form-tip">已上传，附件ID：{{ exportForm.fileId }}</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" @click="submitExportForm">确 定</el-button>
          <el-button @click="exportOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog title="清单条目" v-model="detailOpen" width="900px" append-to-body>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="清单ID">{{ detail.list.listId }}</el-descriptions-item>
        <el-descriptions-item label="清单类型">
          <dict-tag :options="eval_list_type" :value="detail.list.listType" />
        </el-descriptions-item>
        <el-descriptions-item label="清单状态">
          <dict-tag :options="eval_list_status" :value="detail.list.listStatus" />
        </el-descriptions-item>
      </el-descriptions>
      <el-table :data="detail.items" size="small" border style="margin-top: 12px">
        <el-table-column label="排名" align="center" prop="rankNo" width="70" />
        <el-table-column label="专业" align="center" width="140" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ scope.row.majorName || majorLabel(scope.row.majorId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="学院" align="center" width="150" :show-overflow-tooltip="true">
          <template #default="scope">
            <span>{{ scope.row.collegeName || collegeLabel(scope.row.collegeId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="类别" align="center" prop="category" width="110">
          <template #default="scope">
            <dict-tag :options="eval_verdict_category" :value="scope.row.category" />
          </template>
        </el-table-column>
        <el-table-column label="得分" align="center" prop="score" width="80" />
        <el-table-column label="指标方向" align="center" prop="direction" width="100">
          <template #default="scope">
            <dict-tag :options="eval_direction" :value="scope.row.direction" />
          </template>
        </el-table-column>
        <el-table-column label="处置方式" align="center" width="170" :show-overflow-tooltip="true">
          <template #default="scope">
            <span v-if="scope.row.disposalType">{{ scope.row.disposalType }}</span>
            <!-- 限制撤销清单的处置方式后端故意留空（须教务处人工选），空着就锁不了 -->
            <span v-else-if="detail.list.listType === 'restrict'" class="cell-missing">未填写</span>
            <span v-else>—</span>
          </template>
        </el-table-column>
        <el-table-column label="停招年份" align="center" prop="pauseEnrollYear" width="100" />
        <el-table-column label="支撑举措" align="center" prop="supportMeasure" :show-overflow-tooltip="true" />
        <el-table-column label="依据" align="center" prop="reason" :show-overflow-tooltip="true" />
        <el-table-column label="操作" align="center" width="90" fixed="right">
          <template #default="scope">
            <el-button link type="primary" :disabled="detailLocked" @click="openItemEdit(scope.row)">补录</el-button>
          </template>
        </el-table-column>
      </el-table>
      <p v-if="detail.list.listType === 'restrict'" class="detail-tip">
        限制撤销清单锁定前，必须逐条补录「处置方式与依据」；选「暂停招生」还要填停招年份，否则锁定会被拒绝。
      </p>
    </el-dialog>

    <!-- 补录清单条目：限制撤销清单的「处置方式与依据」只能人工选，生成时后端不预填 -->
    <el-dialog title="补录清单条目" v-model="itemEditOpen" width="620px" append-to-body>
      <el-form :model="itemForm" label-width="120px" class="item-form">
        <el-form-item label="专业">
          <span>{{ itemForm.majorName || majorLabel(itemForm.majorId) }}</span>
        </el-form-item>
        <el-form-item label="入清单理由">
          <el-input v-model="itemForm.reason" type="textarea" :rows="2" maxlength="1000" show-word-limit
            placeholder="可修正自动生成的判定依据" />
        </el-form-item>
        <template v-if="itemListType === 'key_build' || itemListType === 'upgrade'">
          <el-form-item label="建设/升级方向">
            <el-input v-model="itemForm.direction" maxlength="200" placeholder="如：面向集成电路封装测试方向升级" />
          </el-form-item>
        </template>
        <template v-if="itemListType === 'key_build'">
          <el-form-item label="拟支持措施">
            <el-input v-model="itemForm.supportMeasure" type="textarea" :rows="2" maxlength="500" show-word-limit
              placeholder="如：生均资源系数 1.2，新增 2 个产业教授岗位" />
          </el-form-item>
        </template>
        <template v-if="itemListType === 'restrict'">
          <el-form-item label="处置方式" required>
            <el-select v-model="itemForm.disposalType" filterable allow-create default-first-option clearable
              placeholder="从下拉里选，或直接输入自定义处置" style="width: 100%">
              <el-option v-for="opt in DISPOSAL_PRESETS" :key="opt" :label="opt" :value="opt" />
            </el-select>
            <!-- <div class="form-tip">预设的是常见处置口径；措辞不同的，直接在下拉框里输入即可。</div> -->
          </el-form-item>
          <el-form-item v-if="needPauseYear" label="停招年份" required>
            <el-input v-model="itemForm.pauseEnrollYear" maxlength="4" placeholder="如：2027" style="width: 160px" />
            <!-- <div class="form-tip">从哪个招生年度起停招；留空时后端按当前学年自动带出。</div> -->
          </el-form-item>
          <el-form-item label="处置依据">
            <el-input v-model="itemForm.disposalReason" type="textarea" :rows="3" maxlength="160" show-word-limit
              placeholder="选填，如：红线触发 + 两轮整改未达效" />
            <div class="form-tip">
              <!-- 写入清单的最终内容：<span class="disposal-preview">{{ disposalComposed || '（待填写）' }}</span> -->
            </div>
          </el-form-item>
        </template>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" :loading="itemSaving" @click="submitItemEdit">保 存</el-button>
          <el-button @click="itemEditOpen = false">取 消</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="OutThreeList">
import { listOutThreeList, getOutThreeList, generateOutThreeList, lockOutThreeList, markOutThreeListExported, exportOutThreeListExcel, updateOutThreeListItem } from '@/api/sztb/output/outThreeList'
import { uploadBizFile } from '@/api/sztb/support/bizFile'
import { useSztbDict } from '@/utils/sztbDict'
import {
  loadMajorOptions as fetchMajorOptions,
  loadCollegeOptions as fetchCollegeOptions,
  loadBatchOptions as fetchBatchOptions
} from '@/utils/optionSources'
import { blobValidate } from '@/utils/ruoyi'
import errorCodeMap from '@/utils/errorCode'
import { saveAs } from 'file-saver'
import { Tickets } from '@element-plus/icons-vue'
import useYearStore from '@/store/modules/year'

const { proxy } = getCurrentInstance()
const yearStore = useYearStore()
const { eval_list_type, eval_list_status, eval_verdict_category, eval_direction } = useSztbDict('eval_list_type', 'eval_list_status', 'eval_verdict_category', 'eval_direction')

/** 学年下拉：数据源为学年 store（/sztb/batch/schoolYear/option 全量下发） */
const yearOptions = computed(() => yearStore.options)

/** 学年下拉项文案：学年名（如「2026-2027 学年」）+ 当前标记 */
function yearOptionLabel(y) {
  return `${y.yearName || y.yearCode}${y.isCurrent ? '（当前）' : ''}`
}

/* ---------------- 下拉选项数据源 ---------------- *
 * 原「批次ID」是裸 ID 输入框 / 数字上下选，现统一改下拉。
 */
const majorOptions = ref([])
const collegeOptions = ref([])
const batchOptions = ref([])
const batchOptionsLoading = ref(false)

function initOptionSources() {
  fetchMajorOptions().then(list => { majorOptions.value = list })
  fetchCollegeOptions().then(list => { collegeOptions.value = list })
  batchOptionsLoading.value = true
  fetchBatchOptions().then(list => { batchOptions.value = list }).finally(() => { batchOptionsLoading.value = false })
}

function majorLabel(majorId) {
  if (majorId === null || majorId === undefined || majorId === '') return '—'
  const hit = majorOptions.value.find(o => o.value === majorId)
  return hit ? hit.label : `#${majorId}`
}
function collegeLabel(collegeId) {
  if (collegeId === null || collegeId === undefined || collegeId === '') return '—'
  const hit = collegeOptions.value.find(o => o.value === collegeId)
  return hit ? hit.label : `#${collegeId}`
}
function batchLabel(batchId) {
  if (batchId === null || batchId === undefined || batchId === '') return '—'
  const hit = batchOptions.value.find(o => o.value === batchId)
  return hit ? hit.label : `#${batchId}`
}
function yearLabel(yearId) {
  if (yearId === null || yearId === undefined || yearId === '') return '—'
  const hit = yearOptions.value.find(y => y.yearId === yearId)
  return hit ? (hit.yearName || hit.yearCode) : `#${yearId}`
}

const listData = ref([])
const generateOpen = ref(false)
const exportOpen = ref(false)
const detailOpen = ref(false)
const generateLoading = ref(false)
const uploadLoading = ref(false)
const exportExcelLoading = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const single = ref(true)
const total = ref(0)
const detail = ref({ list: {}, items: [] })

const data = reactive({
  generateForm: { batchId: undefined },
  exportForm: { listId: undefined, batchName: undefined, fileId: undefined },
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    batchId: undefined,
    yearId: undefined,
    listType: undefined,
    listStatus: undefined
  },
  generateRules: {
    batchId: [{ required: true, message: '批次不能为空', trigger: 'change' }]
  },
  exportRules: {
    fileId: [{ required: true, message: '请先上传导出文件', trigger: 'change' }]
  }
})

const { queryParams, generateForm, exportForm, generateRules, exportRules } = toRefs(data)

/** 查询三张清单列表 */
function getList() {
  loading.value = true
  listOutThreeList(queryParams.value).then(response => {
    // 后端返回 R<PageResult<OutThreeListVo>>，分页主体在 data 里，不是顶层 rows
    const page = response.data || {}
    listData.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    listData.value = []
    total.value = 0
    loading.value = false
  })
}

/** 搜索按钮操作 */
function handleQuery() {
  queryParams.value.pageNum = 1
  getList()
}

/** 学年筛选变化：选了具体学年就一并同步顶部切换器，保证全站口径一致 */
function handleYearChange(val) {
  if (val != null) yearStore.switchYear(val)
  handleQuery()
}

/** 重置按钮操作 */
function resetQuery() {
  proxy.resetForm('queryRef')
  // 重置 = 回到默认口径「跟随顶部切换器」，而不是放开成全部学年
  queryParams.value.yearId = yearStore.yearId
  handleQuery()
}

/** 多选框选中数据 */
function handleSelectionChange(selection) {
  ids.value = selection.map(item => item.listId)
  single.value = selection.length !== 1
}

/** 查看清单条目 */
function handleDetail(row) {
  getOutThreeList(row.listId).then(response => {
    const data = response.data || {}
    detail.value = { list: data.list || {}, items: data.items || [] }
    detailOpen.value = true
  })
}

/* ---------------- 补录清单条目 ---------------- *
 * 限制撤销清单的「处置方式与依据」生成时后端故意留空（系统判不了该专业该限制招生、
 * 暂停招生还是撤销），而锁定前 collectMissingFields 会逐条校验它非空 —— 没有这个入口，
 * 清单生成出来后就是死锁：锁定被拒，页面上又没地方填。
 */
const itemEditOpen = ref(false)
const itemSaving = ref(false)
const itemForm = ref({})
const itemListType = computed(() => detail.value.list?.listType || '')
/** 已锁定清单不能改条目（后端也会拒），行内按钮先置灰 */
const detailLocked = computed(() => detail.value.list?.listStatus === 'locked')
/** 处置方式里写了「暂停招生」才需要停招年份；留空时后端按学年自动带出 */
const needPauseYear = computed(() => String(itemForm.value.disposalType || '').includes('暂停招生'))

/**
 * 处置方式的预设口径。
 *
 * ★ 不做成 sys_dict_data：字典是后端数据，新增字典项属于后端改动。
 *   这里只做前端预设，select 开了 allow-create，措辞不在预设里就直接输入。
 */
const DISPOSAL_PRESETS = ['限制招生', '暂停招生', '撤销专业', '限期整改']

/** 把库里的整串（如「暂停招生（2027）：红线触发 + 两轮整改未达效」）拆成三段 */
function splitDisposal(raw) {
  const s = String(raw || '').trim()
  if (!s) {
    return { type: '', year: '', reason: '' }
  }
  const m = s.match(/^(限制招生|暂停招生|撤销专业|限期整改)\s*(?:[（(]\s*(\d{4})\s*[）)])?\s*(?:[：:]\s*([\s\S]*))?$/)
  if (m) {
    return { type: m[1], year: m[2] || '', reason: (m[3] || '').trim() }
  }
  // 完全自定义的措辞（或旧数据里人工写的长句）：整串留在处置方式里，不猜着拆
  return { type: s, year: '', reason: '' }
}

/** 提交 / 预览用的最终字符串：处置方式 +（停招年份）+：依据 */
const disposalComposed = computed(() => {
  const f = itemForm.value
  // 自定义输入里若已带了年份，先摘掉，避免和停招年份输入框重复拼接
  const type = String(f.disposalType || '').trim().replace(/[（(]\s*\d{4}\s*[）)]/g, '').trim()
  if (!type) {
    return ''
  }
  const year = String(f.pauseEnrollYear || '').trim()
  const reason = String(f.disposalReason || '').trim()
  let text = type
  if (type.includes('暂停招生') && year) {
    text += `（${year}）`
  }
  if (reason) {
    text += `：${reason}`
  }
  return text
})

function openItemEdit(row) {
  const parsed = splitDisposal(row.disposalType)
  itemForm.value = {
    itemId: row.itemId,
    majorId: row.majorId,
    majorName: row.majorName,
    reason: row.reason || '',
    direction: row.direction || '',
    supportMeasure: row.supportMeasure || '',
    disposalType: parsed.type,
    disposalReason: parsed.reason,
    pauseEnrollYear: row.pauseEnrollYear || parsed.year
  }
  itemEditOpen.value = true
}

/** 保存补录：只提交本清单类型需要的字段；后端约定传 null 不改、传空串清空 */
function submitItemEdit() {
  const f = itemForm.value
  const listId = detail.value.list?.listId
  if (!listId || !f.itemId) {
    proxy.$modal.msgError('清单条目信息缺失，请刷新后重试')
    return
  }
  const payload = { reason: f.reason }
  if (itemListType.value === 'key_build' || itemListType.value === 'upgrade') {
    payload.direction = f.direction
  }
  if (itemListType.value === 'key_build') {
    payload.supportMeasure = f.supportMeasure
  }
  if (itemListType.value === 'restrict') {
    const disposal = disposalComposed.value
    if (!disposal) {
      proxy.$modal.msgWarning('限制撤销清单必须选择或输入「处置方式」')
      return
    }
    // disposal_type 是 varchar(200)，超长后端会截断，这里先拦
    if (disposal.length > 200) {
      proxy.$modal.msgWarning(`处置方式与依据合计 ${disposal.length} 字，超出 200 字上限，请精简依据`)
      return
    }
    payload.disposalType = disposal
    // 空串 = 交给后端按学年带出（2026-2027 → 2027），不传年份时不要写死 null
    if (needPauseYear.value && String(f.pauseEnrollYear || '').trim()) {
      payload.pauseEnrollYear = String(f.pauseEnrollYear).trim()
    }
  }
  itemSaving.value = true
  updateOutThreeListItem(listId, f.itemId, payload).then(() => {
    proxy.$modal.msgSuccess('已保存')
    itemSaving.value = false
    itemEditOpen.value = false
    // 重新拉详情：让「未填写」红字与处置方式列立刻反映最新值
    getOutThreeList(listId).then(response => {
      const data = response.data || {}
      detail.value = { list: data.list || detail.value.list, items: data.items || [] }
    })
  }).catch(() => {
    itemSaving.value = false
  })
}

/** 打开生成清单弹窗 */
function handleGenerate() {
  generateOpen.value = true
  generateForm.value = { batchId: undefined }
  proxy.resetForm('generateRef')
}

/** 提交生成清单 */
function submitGenerateForm() {
  proxy.$refs['generateRef'].validate(valid => {
    if (!valid) {
      return
    }
    generateLoading.value = true
    generateOutThreeList(generateForm.value.batchId).then(() => {
      proxy.$modal.msgSuccess('清单已生成')
      generateOpen.value = false
      generateLoading.value = false
      getList()
    }).catch(() => {
      generateLoading.value = false
    })
  })
}

/** 锁定清单（draft 待党委会审议 / approved 已审定 / unlocked 已解锁 → locked 已锁定）
 *
 *  ⚠ 锁定即定稿：1.0 没有解锁入口（解锁需二级审批，已收口），后端也会拒「重复锁定」，
 *    所以弹窗里把不可逆说清楚，别让用户以为还能退回来。
 *
 *  @param {Object} [row] 行内按钮传入当前行；工具栏按钮不传，取勾选的那一条
 */
function handleLock(row) {
  const listId = row?.listId || ids.value[0]
  if (!listId) {
    proxy.$modal.msgWarning('请先勾选一条清单')
    return
  }
  proxy.$modal.confirm('锁定后清单条目不可再修改，且当前版本没有解锁入口，是否继续？').then(function () {
    return lockOutThreeList(listId)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('锁定成功')
  }).catch(() => {})
}

/** 导出清单 Excel（后端直出 xlsx，带版本号与水印）
 *
 *  两条纪律见 api 层 JSDoc：
 *  1) 失败时后端返回 **JSON 而非文件** → 必须先 blobValidate 判别，否则用户会下到一个
 *     打不开的假 Excel（错误 JSON 被存成 .xlsx）；
 *  2) 响应头里的文件名在拦截器里丢了 → 前端按 `{清单类型中文}清单_{版本号}.xlsx` 自己拼，
 *     与后端 exportFileName 保持一致。
 *
 *  @param {Object} [row] 行内按钮传入当前行；工具栏按钮不传，取勾选的那一条
 */
function handleExportExcel(row) {
  const listId = row?.listId || ids.value[0]
  if (!listId) {
    proxy.$modal.msgWarning('请先勾选一条清单')
    return
  }
  const target = (row?.listId ? row : listData.value.find((item) => item.listId === listId)) || {}
  exportExcelLoading.value = true

  exportOutThreeListExcel(listId).then((blob) => {
    if (!blobValidate(blob)) {
      // 不是文件 —— 读出来把后端的错误信息透传给用户
      const reader = new FileReader()
      reader.onload = () => {
        let msg = '导出失败'
        try {
          const rsp = JSON.parse(reader.result)
          msg = errorCodeMap[rsp.code] || rsp.msg || msg
        } catch (e) {
          // 非 JSON 文本，保持默认提示
        }
        proxy.$modal.msgError(msg)
        exportExcelLoading.value = false
      }
      reader.onerror = () => {
        proxy.$modal.msgError('导出失败')
        exportExcelLoading.value = false
      }
      reader.readAsText(blob)
      return
    }
    saveAs(new Blob([blob], { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' }), buildExportFileName(target))
    proxy.$modal.msgSuccess('导出成功')
    exportExcelLoading.value = false
  }).catch(() => {
    exportExcelLoading.value = false
  })
}

/** 与后端 OutThreeListController.exportFileName 同名规则：{清单类型中文}清单_{版本号}.xlsx */
function buildExportFileName(row) {
  const typeName = { key_build: '重点强化', upgrade: '升级培育', restrict: '限制撤销' }[row.listType] || row.listType || '清单'
  const version = row.listVersion || '未锁定'
  return typeName + '清单_' + version + '.xlsx'
}

/** 打开报送登记弹窗（工具栏按钮未传行时取当前勾选的一条） */
function handleExport(row) {
  const listId = row?.listId || ids.value[0]
  // 工具栏按钮是 @click="handleExport" 直接绑的，row 收到的是 MouseEvent 而不是行数据，
  // 所以必须按 listId 回查当前页数据，否则批次名会取空、退成「—」
  const target = listData.value.find((item) => item.listId === listId) || {}
  const batchName = target.batchName || batchLabel(target.batchId)
  exportOpen.value = true
  // 先 reset 再赋值：resetFields 会把表单还原成首次渲染时的初始值，顺序反了会清掉 listId
  exportForm.value = { listId: undefined, batchName: undefined, fileId: undefined }
  proxy.resetForm('exportRef')
  exportForm.value = { listId: listId, batchName: batchName, fileId: undefined }
}

/** 上传前校验 */
function beforeUploadExportFile(file) {
  const allowExt = ['pdf', 'jpg', 'png', 'xlsx']
  const ext = file.name.split('.').pop().toLowerCase()
  if (allowExt.indexOf(ext) === -1) {
    proxy.$modal.msgError('不允许的附件格式：' + ext + '，仅支持 ' + allowExt.join('、'))
    return false
  }
  return true
}

/** 上传导出文件 */
function handleUploadExportFile(options) {
  uploadLoading.value = true
  uploadBizFile(options.file, 'list_export').then(response => {
    const data = response.data || {}
    exportForm.value.fileId = data.fileId
    uploadLoading.value = false
    proxy.$modal.msgSuccess('上传成功')
  }).catch(() => {
    uploadLoading.value = false
  })
}

/** 提交报送登记 */
function submitExportForm() {
  proxy.$refs['exportRef'].validate(valid => {
    if (!valid) {
      return
    }
    markOutThreeListExported(exportForm.value.listId, exportForm.value.fileId).then(() => {
      proxy.$modal.msgSuccess('报送登记成功')
      exportOpen.value = false
      getList()
    })
  })
}

// 学年列表先就位，再把本页学年筛选初始化成「顶部切换器的学年」，最后取数。
// 切换学年时本页会被 /redirect 重挂，因此每次挂载都会重新对齐。
yearStore.ensureLoaded().then(() => {
  queryParams.value.yearId = yearStore.yearId
  getList()
})
initOptionSources()
</script>

<style lang="scss" scoped>
.form-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

/* 必填未填：清单条目里提示「未填写」，否则用户看不出为什么锁不了 */
.cell-missing {
  color: var(--el-color-danger);
  font-weight: 600;
}

.detail-tip {
  margin: 12px 0 0;
  font-size: 12px;
  line-height: 1.6;
  color: var(--el-color-warning);
}

.item-form {
  padding-right: 8px;
}

/* 最终写入清单的那句话：给个底色，让用户看清下拉 + 依据拼出来的结果 */
.disposal-preview {
  padding: 1px 6px;
  font-size: 12px;
  color: var(--el-text-color-primary);
  background: var(--el-fill-color-light);
  border-radius: 3px;
}
</style>
