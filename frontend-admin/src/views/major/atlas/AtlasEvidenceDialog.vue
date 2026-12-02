<!--
  企业佐证弹窗（产业图 / 岗位图共用）

  ★ 入口：表格「典型企业」列每条右侧的回形针按钮。为什么不把「点企业名」做成弹窗：
    企业名本身要能直接改（手册录入几十家，每家都开弹窗改名会慢一倍），
    所以编辑留在格子里，附件单独给一个明确入口。

  ★ 附件存在 payload 条目上：`{ id, name, files: [{ fileId, fileName, fileSize }] }`。
    表格没有「证据企业行 id」这一层（数据整表存 JSON），所以上传不传 bizId ——
    后端 `BizFileController#upload` 允许 bizId 为空，台账里留空，
    只靠 files 里的 fileId 关联。删附件走 `delBizFile`，台账与 payload 两边一起收。

  ★ 上传后**不自动保存**：与页面口径一致，附件只是改了当前表格，点「保存」才落库。
-->
<template>
  <el-dialog
    :model-value="modelValue"
    :title="title"
    width="620px"
    append-to-body
    class="atlas-ev-dialog"
    @update:model-value="(v) => emit('update:modelValue', v)"
  >
    <div class="ev-target">
      <span class="ev-target-label">企业</span>
      <span class="ev-target-name">{{ item?.text || '（未填写企业名称）' }}</span>
      <span class="ev-target-count">{{ files.length }} 份佐证</span>
    </div>

    <div v-if="files.length" class="ev-list">
      <div v-for="f in files" :key="f.fileId" class="ev-item">
        <el-icon class="ev-icon"><Document /></el-icon>
        <span class="ev-file-name" :title="f.fileName">{{ f.fileName || '未命名附件' }}</span>
        <span class="ev-file-size">{{ sizeText(f.fileSize) }}</span>
        <el-button link type="primary" :disabled="!f.fileId" @click="onPreview(f)">预览</el-button>
        <el-button link type="primary" :disabled="!f.fileId" @click="onDownload(f)">下载</el-button>
        <el-button
          v-if="editable"
          link
          type="danger"
          :loading="removingId === f.fileId"
          @click="onRemove(f)"
        >
          删除
        </el-button>
      </div>
    </div>
    <el-empty v-else :image-size="60" description="尚未上传佐证文件" />

    <div v-if="editable" class="ev-upload">
      <el-upload
        :show-file-list="false"
        :http-request="onUpload"
        :before-upload="beforeUpload"
        :disabled="uploading"
        multiple
      >
        <el-button type="primary" :icon="Upload" :loading="uploading">上传佐证文件</el-button>
      </el-upload>
      <span class="ev-tip">支持 PDF / 图片（jpg、png）/ Excel（xlsx），单份不超过 20MB</span>
    </div>
    <div v-else class="ev-tip ev-tip-readonly">当前册子只读，可下载已有附件，不能新增或删除。</div>

    <template #footer>
      <el-button @click="emit('update:modelValue', false)">关闭</el-button>
    </template>

    <!--
      附件预览（点每行的「预览」）
      ★ 受控下载 `/sztb/file/download/{fileId}` 恒返回 application/octet-stream、且要带令牌，
        所以不能把地址直接塞进 img/iframe：必须先 downloadBizFile() 取 Blob，
        再按扩展名补真实 MIME 后 createObjectURL（PDF 靠 MIME 才会走浏览器内置阅读器）。
      ★ 嵌在本弹窗内部 + append-to-body，预览层会盖在清单之上，关掉即回到清单。
    -->
    <el-dialog
      v-model="previewOpen"
      :title="previewFile?.fileName || '附件预览'"
      width="880px"
      top="6vh"
      append-to-body
      destroy-on-close
      class="ev-preview-dialog"
      @closed="closePreview"
    >
      <div v-loading="previewLoading" class="ev-preview-body">
        <el-image
          v-if="previewKind === 'image' && previewUrl"
          :src="previewUrl"
          :preview-src-list="[previewUrl]"
          :z-index="3000"
          preview-teleported
          fit="contain"
          class="ev-preview-image"
        />
        <div v-else-if="previewKind === 'pdf' && previewUrl" class="ev-preview-pdf">
          <iframe :src="previewUrl" class="ev-preview-frame" title="PDF 预览" />
          <p class="ev-preview-pdf-tip">
            上方空白？
            <el-link type="primary" :href="previewUrl" target="_blank" rel="noopener">在新标签打开</el-link>
            或点下方「下载」。
          </p>
        </div>
        <div v-else-if="previewKind === 'sheet' && previewSheets.length" class="ev-preview-sheet">
          <el-tabs v-if="previewSheets.length > 1" v-model="sheetActive" class="ev-sheet-tabs">
            <el-tab-pane v-for="s in previewSheets" :key="s.name" :label="s.name" :name="s.name" />
          </el-tabs>
          <div class="ev-sheet-html" v-html="previewSheetHtml" />
        </div>
        <div v-else-if="previewKind === 'word' && previewWordHtml" class="ev-preview-word">
          <div class="ev-word-html" v-html="previewWordHtml" />
          <p v-if="previewWordNote" class="ev-preview-word-note">{{ previewWordNote }}</p>
        </div>
        <div v-else-if="previewError" class="ev-preview-fallback">
          <el-icon class="ev-preview-icon"><WarningFilled /></el-icon>
          <p class="ev-preview-title">{{ previewError }}</p>
          <p class="ev-preview-sub">可点下方「下载」保存到本地后查看</p>
        </div>
        <div v-else-if="previewKind === 'other'" class="ev-preview-fallback">
          <el-icon class="ev-preview-icon"><Document /></el-icon>
          <p class="ev-preview-title">该格式（{{ extOf(previewFile).toUpperCase() || '未知' }}）不支持在线预览</p>
          <p class="ev-preview-sub">请点下方「下载」保存到本地后查看</p>
          <p class="ev-preview-sub">{{ sizeText(previewFile?.fileSize) }}</p>
        </div>
      </div>
      <template #footer>
        <el-button @click="previewOpen = false">关 闭</el-button>
        <el-button type="primary" :disabled="!previewFile?.fileId" @click="onDownload(previewFile)">下 载</el-button>
      </template>
    </el-dialog>
  </el-dialog>
</template>

<script setup>
import { computed, getCurrentInstance, ref } from 'vue'
import { Document, Upload, WarningFilled } from '@element-plus/icons-vue'
import { saveAs } from 'file-saver'

import { delBizFile, downloadBizFile, getBizFile, uploadBizFile } from '@/api/sztb/support/bizFile'
import { blobValidate } from '@/utils/ruoyi'
import { docxFromBlob, extOf, mimeOf, previewKindOf, sheetsFromBlob } from '@/utils/attachPreview'

const props = defineProps({
  /** 弹窗开关（v-model） */
  modelValue: { type: Boolean, default: false },
  /** 企业条目 `{ id, text, files }` —— 直接是 rows 里的对象，改它即改表格 */
  item: { type: Object, default: null },
  /** 所属图：决定附件业务类型 / 前缀（字典 eval_file_biz_type / eval_file_prefix） */
  type: { type: String, default: 'industry' },
  /** 只读：只能下载，不能上传/删除 */
  editable: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue'])
const { proxy } = getCurrentInstance()

/**
 * 附件台账的业务口径
 * ★ bizType 必须命中字典 eval_file_biz_type，bizPrefix 必须命中 eval_file_prefix，
 *   写错后端直接拒；bizPrefix 字典值是**中文**（产业图 / 岗位图），不是英文码。
 */
const BIZ = {
  industry: { type: 'industry_map_evidence', prefix: '产业图', label: '产业图' },
  post: { type: 'post_evidence', prefix: '岗位图', label: '岗位图' }
}

const uploading = ref(false)
const removingId = ref(null)

const biz = computed(() => BIZ[props.type] || BIZ.industry)
const title = computed(() => `${biz.value.label} · 企业佐证`)
const files = computed(() => (Array.isArray(props.item?.files) ? props.item.files : []))

/** 空文件不谈；大小 / 格式交给后端按参数判（前端不复制一份规则，免得两边不一致） */
function beforeUpload(file) {
  if (!file || !file.size) {
    proxy.$modal.msgError('不能上传空文件')
    return false
  }
  return true
}

async function onUpload(opt) {
  if (!props.item) return
  uploading.value = true
  try {
    const res = await uploadBizFile(opt.file, biz.value.type, biz.value.prefix)
    const d = res.data || {}
    if (!d.fileId) throw new Error('上传未返回附件ID')
    // 同一 bizId + 同内容会幂等复用；这里 bizId 为空不会复用，仍按 fileId 去重兜底
    if (!files.value.some((f) => String(f.fileId) === String(d.fileId))) {
      props.item.files = files.value.concat([
        {
          fileId: d.fileId,
          fileName: d.fileName || opt.file.name,
          fileSize: d.fileSize,
          uploadTime: d.uploadTime
        }
      ])
    }
    proxy.$modal.msgSuccess('佐证已上传，点页面底部「保存」后生效')
    opt.onSuccess && opt.onSuccess(res)
  } catch (e) {
    opt.onError && opt.onError(e)
  } finally {
    uploading.value = false
  }
}

async function onRemove(f) {
  if (!props.item) return
  try {
    await proxy.$modal.confirm('删除后该附件不再随册子提交，确定删除？')
  } catch (e) {
    return
  }
  removingId.value = f.fileId
  try {
    if (f.fileId) await delBizFile(f.fileId)
    props.item.files = files.value.filter((x) => String(x.fileId) !== String(f.fileId))
    proxy.$modal.msgSuccess('已删除，点「保存」后生效')
  } catch (e) {
    /* 拦截器已提示（如进入快照后禁止删除） */
  } finally {
    removingId.value = null
  }
}

async function onDownload(f) {
  if (!f?.fileId) return
  try {
    const meta = await getBizFile(f.fileId).catch(() => null)
    const blob = await downloadBizFile(f.fileId)
    saveAs(blob, meta?.data?.fileName || f.fileName || `企业佐证_${f.fileId}`)
  } catch (e) {
    proxy.$modal.msgError('附件下载失败')
  }
}

/* ---------------- 在线预览 ----------------
 * 图片 / PDF 直读；xlsx 等其它格式不给空壳，明确提示走下载。
 * 与 review/score.vue 的附件预览同一套做法（那边是评审端，这边是填报端）。
 */
const previewOpen = ref(false)
const previewLoading = ref(false)
const previewFile = ref(null)
const previewUrl = ref('')
/** image | pdf | sheet | word | other */
const previewKind = ref('')
const previewError = ref('')
/** Excel：多工作表 → 页签切换 */
const previewSheets = ref([])
const sheetActive = ref('')
const previewSheetHtml = computed(() => {
  const cur = previewSheets.value.find((s) => s.name === sheetActive.value)
  return cur ? cur.html : ''
})
/** Word：mammoth 转出来的 HTML */
const previewWordHtml = ref('')
const previewWordNote = ref('')

function revokePreviewUrl() {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
    previewUrl.value = ''
  }
}

async function onPreview(f) {
  if (!f?.fileId) return
  revokePreviewUrl()
  previewFile.value = f
  previewError.value = ''
  previewSheets.value = []
  sheetActive.value = ''
  previewWordHtml.value = ''
  previewWordNote.value = ''

  const ext = extOf(f)
  const kind = previewKindOf(ext)
  previewKind.value = kind
  previewOpen.value = true
  if (kind === 'other') return

  previewLoading.value = true
  try {
    const blob = await downloadBizFile(f.fileId)
    // 后端错误（无权限 / 已删除）也走 blob 通道，必须自己判，否则把 JSON 当图片渲染
    if (!blobValidate(blob)) {
      let msg = '附件读取失败'
      try {
        const parsed = JSON.parse(await blob.text())
        msg = parsed.msg || (parsed.code === 403 ? '当前账号无附件下载权限（sztb:file:download）' : msg)
      } catch (e) {
        /* 解析不出就沿用兜底文案 */
      }
      throw new Error(msg)
    }
    if (kind === 'image' || kind === 'pdf') {
      previewUrl.value = URL.createObjectURL(new Blob([blob], { type: mimeOf(ext) }))
    } else if (kind === 'sheet') {
      const sheets = await sheetsFromBlob(blob)
      previewSheets.value = sheets
      sheetActive.value = sheets[0]?.name || ''
      if (!sheets.length) previewError.value = '该表格没有可显示的工作表'
    } else if (kind === 'word') {
      const res = await docxFromBlob(blob)
      previewWordHtml.value = res.html
      previewWordNote.value = res.messages.length
        ? '部分样式（字号 / 页边距 / 批注）未在预览中还原，需要原样版式请下载。'
        : ''
      if (!res.html) previewError.value = '该 Word 文档没有可显示的正文'
    }
  } catch (e) {
    previewError.value = e?.message || '附件加载失败'
  } finally {
    previewLoading.value = false
  }
}

function closePreview() {
  revokePreviewUrl()
  previewFile.value = null
  previewKind.value = ''
  previewError.value = ''
  previewSheets.value = []
  sheetActive.value = ''
  previewWordHtml.value = ''
  previewWordNote.value = ''
}

/** 字节 → 可读大小（后端只给字节数） */
function sizeText(bytes) {
  const n = Number(bytes)
  if (!Number.isFinite(n) || n <= 0) return ''
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(0) + ' KB'
  return (n / 1024 / 1024).toFixed(1) + ' MB'
}
</script>

<style lang="scss" scoped>
.ev-target {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  margin-bottom: 12px;
  border-radius: 6px;
  background: #f5f8ff;
}

.ev-target-label {
  font-size: 12px;
  color: var(--mju-text-muted, #909399);
}

.ev-target-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--mju-text-primary, #303133);
}

.ev-target-count {
  margin-left: auto;
  font-size: 12px;
  color: var(--mju-text-muted, #909399);
}

.ev-list {
  border: 1px solid var(--el-border-color-lighter, #ebeef5);
  border-radius: 6px;
  overflow: hidden;
}

.ev-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  font-size: 13px;

  & + .ev-item {
    border-top: 1px solid var(--el-border-color-lighter, #ebeef5);
  }
}

.ev-icon {
  flex: none;
  color: var(--mju-primary, #0a57f0);
}

.ev-file-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ev-file-size {
  flex: none;
  font-size: 12px;
  color: var(--mju-text-muted, #909399);
}

.ev-upload {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 14px;
}

.ev-tip {
  font-size: 12px;
  color: var(--mju-text-muted, #909399);
}

.ev-tip-readonly {
  margin-top: 12px;
}

/* 附件预览（内层弹窗） */
.ev-preview-body {
  min-height: 320px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.ev-preview-image {
  width: 100%;
  max-height: 70vh;
  cursor: zoom-in;
}

.ev-preview-frame {
  width: 100%;
  height: 70vh;
  border: 0;
}

/* PDF：iframe 占满，下面留一条「白屏怎么办」的出口 */
.ev-preview-pdf {
  width: 100%;
  align-self: stretch;
}

.ev-preview-pdf-tip {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted, #909399);
  text-align: right;
}

/* Excel：多工作表页签 + 可滚动表格 */
.ev-preview-sheet {
  width: 100%;
  max-height: 70vh;
  overflow: auto;
  align-self: stretch;
}

.ev-sheet-tabs {
  position: sticky;
  top: 0;
  z-index: 1;
  background: #fff;
}

.ev-sheet-html {
  padding-bottom: 4px;

  :deep(table) {
    border-collapse: collapse;
    font-size: 12px;
    white-space: nowrap;

    td,
    th {
      border: 1px solid var(--el-border-color-lighter, #ebeef5);
      padding: 3px 6px;
    }

    tr:nth-child(1) td {
      background: #f5f8ff;
      font-weight: 600;
    }
  }
}

/* Word：mammoth 转出的结构（标题 / 段落 / 表格） */
.ev-preview-word {
  width: 100%;
  max-height: 70vh;
  overflow: auto;
  align-self: stretch;
  padding: 4px 8px;
}

.ev-word-html {
  font-size: 14px;
  line-height: 1.8;
  color: var(--mju-text-primary, #303133);

  :deep(h1),
  :deep(h2),
  :deep(h3) {
    margin: 12px 0 8px;
    line-height: 1.4;
  }

  :deep(p) {
    margin: 6px 0;
  }

  :deep(table) {
    border-collapse: collapse;
    margin: 8px 0;

    td,
    th {
      border: 1px solid var(--el-border-color-lighter, #ebeef5);
      padding: 4px 8px;
    }
  }

  :deep(img) {
    max-width: 100%;
  }
}

.ev-preview-word-note {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted, #909399);
}

.ev-preview-fallback {
  text-align: center;
  padding: 48px 16px;
  color: var(--mju-text-muted, #909399);
}

.ev-preview-icon {
  font-size: 40px;
  color: var(--el-color-warning);
  margin-bottom: 8px;
}

.ev-preview-title {
  margin: 0 0 6px;
  font-size: 14px;
  color: var(--mju-text-primary, #303133);
}

.ev-preview-sub {
  margin: 2px 0 0;
  font-size: 12px;
}

/* el-dialog footer 默认右对齐，这里让按钮居中于右 */
:deep(.el-dialog__footer) {
  display: flex;
  align-items: center;
  justify-content: flex-end;
}
</style>
