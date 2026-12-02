<template>
  <div class="app-container">
    <div class="mju-page-head">
      <div class="mju-head-row">
        <h2 class="mju-head-title">附件管理</h2>
      </div>
    </div>

    <el-form :model="queryParams" ref="queryRef" :inline="true" v-show="showSearch" class="page-card filter-card">
      <el-form-item label="逻辑文件名" prop="fileName">
        <el-input v-model="queryParams.fileName" placeholder="请输入文件名（模糊）" clearable style="width: 200px" @keyup.enter="handleQuery" />
      </el-form-item>
      <el-form-item label="业务类型" prop="bizType">
        <el-select v-model="queryParams.bizType" placeholder="请选择业务类型" clearable style="width: 180px">
          <el-option v-for="dict in eval_file_biz_type" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="业务前缀" prop="bizPrefix">
        <el-select v-model="queryParams.bizPrefix" placeholder="请选择业务前缀" clearable style="width: 160px">
          <el-option v-for="dict in eval_file_prefix" :key="dict.value" :label="dict.label" :value="dict.value" />
        </el-select>
      </el-form-item>
      <el-form-item label="业务对象" prop="bizId">
        <el-select v-model="queryParams.bizId" placeholder="全部业务对象" clearable filterable style="width: 230px">
          <el-option v-for="f in bizIdOptions" :key="f.bizId" :label="f.label" :value="f.bizId" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" icon="Search" @click="handleQuery">搜索</el-button>
        <el-button icon="Refresh" @click="resetQuery">重置</el-button>
      </el-form-item>
    </el-form>

    <div class="page-card table-card">
      <div class="card-header">
        <span class="card-title-icon"><el-icon><Folder /></el-icon></span>
        <span class="card-title">附件列表</span>
      </div>
    <el-row :gutter="10" class="mb8">
      <el-col :span="1.5">
        <el-button type="primary" plain icon="Upload" @click="handleUpload" v-hasPermi="['sztb:file:upload']">上传附件</el-button>
      </el-col>
      <el-col :span="1.5">
        <el-button type="danger" plain icon="Delete" :disabled="multiple" @click="handleDelete" v-hasPermi="['sztb:file:remove']">删除</el-button>
      </el-col>
      <right-toolbar v-model:showSearch="showSearch" @queryTable="getList"></right-toolbar>
    </el-row>

    <el-table v-loading="loading" :data="fileList" @selection-change="handleSelectionChange">
      <el-table-column type="selection" width="55" align="center" />
      <el-table-column label="序号" type="index" :index="seqIndex(queryParams)" align="center" width="70" />
      <el-table-column label="文件名" align="center" prop="fileName" :show-overflow-tooltip="true" />
      <el-table-column label="扩展名" align="center" prop="fileExt" width="90" />
      <el-table-column label="大小" align="center" prop="fileSize" width="110">
        <template #default="scope">
          <span>{{ formatFileSize(scope.row.fileSize) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="业务类型" align="center" prop="bizType" width="140">
        <template #default="scope">
          <dict-tag :options="eval_file_biz_type" :value="scope.row.bizType" />
        </template>
      </el-table-column>
      <el-table-column label="业务前缀" align="center" prop="bizPrefix" width="110" />
      <el-table-column label="业务对象ID" align="center" prop="bizId" width="100" />
      <el-table-column label="已入快照" align="center" prop="snapFlag" width="100">
        <template #default="scope">
          <el-tag v-if="scope.row.snapFlag === '1'" type="warning" size="small">已入快照</el-tag>
          <el-tag v-else type="info" size="small">未入快照</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="上传人" align="center" prop="uploaderName" width="110" />
      <el-table-column label="上传时间" align="center" prop="uploadTime" width="160" />
      <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
        <template #default="scope">
          <el-button link type="primary" icon="Download" @click="handleDownload(scope.row)">下载</el-button>
          <el-button
            link
            type="primary"
            icon="Delete"
            :disabled="scope.row.snapFlag === '1'"
            @click="handleDelete(scope.row)"
            v-hasPermi="['sztb:file:remove']"
          >删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <pagination v-show="total > 0" :total="total" v-model:page="queryParams.pageNum" v-model:limit="queryParams.pageSize" @pagination="getList" />
    </div>

    <el-dialog title="上传附件" v-model="uploadOpen" width="600px" append-to-body>
      <el-form ref="uploadFormRef" :model="uploadForm" :rules="uploadRules" label-width="110px">
        <el-form-item label="业务类型" prop="bizType">
          <el-select v-model="uploadForm.bizType" placeholder="请选择业务类型" style="width: 100%">
            <el-option v-for="dict in eval_file_biz_type" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="业务前缀" prop="bizPrefix">
          <el-select v-model="uploadForm.bizPrefix" placeholder="请选择业务前缀" clearable style="width: 100%">
            <el-option v-for="dict in eval_file_prefix" :key="dict.value" :label="dict.label" :value="dict.value" />
          </el-select>
        </el-form-item>
        <!-- 业务对象ID 已隐藏：业务单据ID由各业务页保存时回填，在附件管理里手填没有意义
             （上传时还不知道单据号，填了也多半是错的）。uploadForm.bizId 保留在表单里，
             后续若由业务方带参进来仍可直接生效。
             ★ 与上游「裸ID收口为 el-select」的取舍：搜索栏那处保留下拉（可按已有对象筛），
               上传弹窗这处按用户要求保持隐藏——上传时单据尚未生成，选也无从选起。 -->
        <el-form-item label="选择文件" prop="fileId">
          <!-- 只选不传：auto-upload=false + on-change 仅把 File 暂存到 pendingFile，
               真正上传发生在点「确 定」时。原先是 :http-request 选完即传，
               用户选错文件没有反悔机会，且业务类型还没选就会白传一次。 -->
          <el-upload
            ref="uploadRef"
            drag
            :auto-upload="false"
            :show-file-list="false"
            :limit="1"
            :on-change="handleFileChange"
            :on-exceed="handleFileExceed"
          >
            <el-icon class="el-icon--upload"><upload-filled /></el-icon>
            <div class="el-upload__text">拖拽文件到此处，或<em>点击选择</em></div>
            <template #tip>
              <div class="el-upload__tip">支持 pdf、jpg、png、xlsx，单件不超过 20MB</div>
            </template>
          </el-upload>
          <div v-if="pendingFile" class="form-tip">已选择：{{ pendingFile.name }}（点「确 定」后开始上传）</div>
          <div v-if="uploadForm.fileId" class="form-tip">已上传，附件ID：{{ uploadForm.fileId }}</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button @click="closeUpload">关 闭</el-button>
          <el-button type="primary" :loading="uploading" @click="submitUpload">确 定</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script setup name="BizFile">
import { nextTick } from 'vue'
import { Folder } from '@element-plus/icons-vue'
import { listBizFile, getBizFile, uploadBizFile, downloadBizFile, delBizFile } from '@/api/sztb/support/bizFile'
import { useSztbDict } from '@/utils/sztbDict'

const { proxy } = getCurrentInstance()
const { eval_file_biz_type, eval_file_prefix } = useSztbDict('eval_file_biz_type', 'eval_file_prefix')

/* 「业务对象」下拉：从附件台账自身聚合出已出现过的 bizType+bizId 组合，
 * 与其去手填一个业务对象 ID（无法校验、易错），不如列出系统里真实存在的对象。
 */
const bizIdOptions = ref([])

function initBizIdOptions() {
  listBizFile({ pageNum: 1, pageSize: 999 }).then(res => {
    const rows = (res && res.data && res.data.rows) || res.rows || []
    const map = new Map()
    rows.forEach(f => {
      if (f.bizId === null || f.bizId === undefined) return
      const key = `${f.bizType || '-'}#${f.bizId}`
      if (map.has(key)) return
      const typeDict = (eval_file_biz_type.value || []).find(d => d.value === f.bizType)
      const typeLabel = typeDict ? typeDict.label : (f.bizType || '附件')
      map.set(key, { bizId: f.bizId, bizType: f.bizType, label: `${typeLabel} · #${f.bizId}` })
    })
    bizIdOptions.value = Array.from(map.values())
  }).catch(() => {
    bizIdOptions.value = []
  })
}

const fileList = ref([])
const uploadOpen = ref(false)
const uploadRef = ref(null)
const uploadFormRef = ref(null)
/** 已选择但尚未上传的文件（点「确 定」才真正发起上传） */
const pendingFile = ref(null)
const uploading = ref(false)
const loading = ref(true)
const showSearch = ref(true)
const ids = ref([])
const selectedRows = ref([])
const multiple = ref(true)
const total = ref(0)

const data = reactive({
  uploadForm: {},
  queryParams: {
    pageNum: 1,
    pageSize: 10,
    fileName: undefined,
    bizType: undefined,
    bizPrefix: undefined,
    bizId: undefined
  },
  uploadRules: {
    bizType: [{ required: true, message: '业务类型不能为空', trigger: 'change' }]
  }
})

const { queryParams, uploadForm, uploadRules } = toRefs(data)

/** 格式化文件大小 */
function formatFileSize(size) {
  const bytes = Number(size)
  if (!bytes) {
    return '-'
  }
  if (bytes < 1024) {
    return bytes + ' B'
  }
  if (bytes < 1024 * 1024) {
    return (bytes / 1024).toFixed(1) + ' KB'
  }
  return (bytes / 1024 / 1024).toFixed(2) + ' MB'
}

/** 查询附件列表 */
function getList() {
  loading.value = true
  listBizFile(queryParams.value).then(response => {
    // 后端返回 R<PageResult<T>>，分页主体在 data 里（取 response.rows 会恒为空）
    const page = (response && response.data) || {}
    fileList.value = page.rows || []
    total.value = page.total || 0
    loading.value = false
  }).catch(() => {
    fileList.value = []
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
  selectedRows.value = selection
  ids.value = selection.map(item => item.fileId)
  multiple.value = !selection.length
}

/** 打开上传弹窗 */
function handleUpload() {
  uploadForm.value = {
    bizType: undefined,
    bizPrefix: undefined,
    bizId: undefined,
    fileId: undefined
  }
  pendingFile.value = null
  uploading.value = false
  uploadOpen.value = true
  proxy.resetForm('uploadFormRef')
  // el-upload 内部也维护了一份文件列表，重开弹窗要一并清掉，否则 limit=1 会挡住重新选择
  nextTick(() => {
    uploadRef.value && uploadRef.value.clearFiles()
  })
}

/** 关闭上传弹窗 */
function closeUpload() {
  uploadOpen.value = false
  pendingFile.value = null
  uploading.value = false
}

/** 选择（或拖入）文件——只做校验和暂存，不发起上传 */
function handleFileChange(uploadFile) {
  if (!beforeUpload(uploadFile.raw)) {
    // 校验不过就把这次选择丢掉，避免「界面上显示已选择但实际传不上去」
    uploadRef.value && uploadRef.value.clearFiles()
    pendingFile.value = null
    return
  }
  pendingFile.value = uploadFile.raw
}

/** 超出 limit=1 时：替换为新选中的文件（比静默忽略更符合直觉） */
function handleFileExceed(files) {
  const file = files[0]
  if (!file || !beforeUpload(file)) {
    return
  }
  uploadRef.value && uploadRef.value.clearFiles()
  pendingFile.value = file
}

/** 选择前校验（扩展名 + 大小） */
function beforeUpload(file) {
  if (!file) {
    return false
  }
  const allowExt = ['pdf', 'jpg', 'png', 'xlsx']
  const ext = file.name.split('.').pop().toLowerCase()
  if (allowExt.indexOf(ext) === -1) {
    proxy.$modal.msgError('不允许的附件格式：' + ext + '，仅支持 ' + allowExt.join('、'))
    return false
  }
  if (file.size > 20 * 1024 * 1024) {
    proxy.$modal.msgError('附件大小超出上限：20MB')
    return false
  }
  return true
}

/** 点「确 定」——先校验表单，再真正上传 */
function submitUpload() {
  uploadFormRef.value.validate(valid => {
    if (!valid) {
      return
    }
    if (!pendingFile.value) {
      proxy.$modal.msgWarning('请先选择要上传的文件')
      return
    }
    uploading.value = true
    uploadBizFile(pendingFile.value, uploadForm.value.bizType, uploadForm.value.bizPrefix, uploadForm.value.bizId)
      .then(response => {
        const data = response.data || {}
        uploadForm.value.fileId = data.fileId
        proxy.$modal.msgSuccess('上传成功')
        closeUpload()
        getList()
      })
      .catch(() => {
        // 失败时保留弹窗和已选文件，用户可直接重试
        uploading.value = false
      })
  })
}

/** 下载附件 */
function handleDownload(row) {
  getBizFile(row.fileId).then(response => {
    const fileName = (response.data && response.data.fileName) || row.fileName || 'attachment'
    return downloadBizFile(row.fileId).then(blob => {
      const url = window.URL.createObjectURL(new Blob([blob]))
      const link = document.createElement('a')
      link.href = url
      link.download = fileName
      document.body.appendChild(link)
      link.click()
      document.body.removeChild(link)
      window.URL.revokeObjectURL(url)
    })
  }).catch(() => {})
}

/** 删除按钮操作 */
function handleDelete(row) {
  // 已入快照（服务端按提报册定格状态实时判定）的附件不允许删除，批量删除时先剔除并提示
  let targets = row && row.fileId ? [row] : selectedRows.value
  const locked = targets.filter(item => item.snapFlag === '1')
  if (locked.length > 0) {
    targets = targets.filter(item => item.snapFlag !== '1')
    if (!targets.length) {
      proxy.$modal.msgWarning('选中的附件均已进入快照，不可删除')
      return
    }
    proxy.$modal.msgWarning('已跳过 ' + locked.length + ' 条已进入快照的附件')
  }
  const fileIds = targets.map(item => item.fileId)
  proxy.$modal.confirm('是否确认删除附件编号为"' + fileIds + '"的数据项？').then(function () {
    return delBizFile(fileIds)
  }).then(() => {
    getList()
    proxy.$modal.msgSuccess('删除成功')
  }).catch(() => {})
}

getList()
initBizIdOptions()
</script>

<style lang="scss" scoped>
.form-tip {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
</style>
