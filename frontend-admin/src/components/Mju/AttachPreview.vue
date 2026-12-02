<!--
  佐证附件在线预览弹窗（公共组件，2026-11-05）

  【为什么要抽成组件】评分页、企业佐证弹窗、四图一表页的能力表佐证清单
  都要「点一下能看文件」，三处各写一份必然漂移（历史上就出现过一边只支持图片、
  一边只支持 PDF 的情况）。这里一份实现，谁用谁 import：

      <AttachPreview v-model="previewOpen" :file="previewFile" />

  【支持的格式】见 utils/attachPreview.js
    image → el-image；pdf → iframe（+ 新标签兜底）
    xlsx/xls/csv → SheetJS 转表格（多工作表分页签）
    docx → mammoth 转 HTML
    其余（.doc / .zip …）→ 明确提示走下载

  【为什么不能直接甩下载地址】`/sztb/file/download/{fileId}` 需令牌，且响应恒为
    application/octet-stream，必须先 downloadBizFile() 取 Blob、再按真实 MIME 重建，
    PDF 才会走浏览器内置阅读器。后端错误也走 blob 通道，必须 blobValidate 判。
-->
<template>
  <el-dialog
    v-model="visible"
    :title="file?.fileName || '附件预览'"
    width="900px"
    top="6vh"
    append-to-body
    destroy-on-close
    class="attach-preview-dialog"
    @closed="reset"
  >
    <div v-loading="loading" class="attach-preview-body">
      <el-image
        v-if="kind === 'image' && url"
        :src="url"
        :preview-src-list="[url]"
        :z-index="3000"
        preview-teleported
        fit="contain"
        class="preview-image"
      />
      <div v-else-if="kind === 'pdf' && url" class="preview-pdf">
        <iframe :src="url" class="preview-frame" title="PDF 预览" />
        <!-- 少数环境禁用了内置 PDF 阅读器（会白屏），给一条明确出口而不是让人以为文件坏了 -->
        <p class="preview-pdf-tip">
          上方空白？
          <el-link type="primary" :href="url" target="_blank" rel="noopener">在新标签打开</el-link>
          或点右下角「下载」。
        </p>
      </div>
      <div v-else-if="kind === 'sheet' && sheets.length" class="preview-sheet">
        <el-tabs v-if="sheets.length > 1" v-model="sheetActive" class="sheet-tabs">
          <el-tab-pane v-for="s in sheets" :key="s.name" :label="s.name" :name="s.name" />
        </el-tabs>
        <div class="sheet-html" v-html="sheetHtml" />
      </div>
      <div v-else-if="kind === 'word' && wordHtml" class="preview-word">
        <div class="word-html" v-html="wordHtml" />
        <p v-if="wordNote" class="preview-word-note">{{ wordNote }}</p>
      </div>
      <div v-else-if="error" class="preview-fallback">
        <el-icon class="preview-fallback-icon"><WarningFilled /></el-icon>
        <p class="preview-fallback-title">{{ error }}</p>
        <p class="preview-fallback-sub">可点击右下角「下载」按钮保存到本地后查看</p>
      </div>
      <div v-else-if="kind === 'other'" class="preview-fallback">
        <el-icon class="preview-fallback-icon"><Document /></el-icon>
        <p class="preview-fallback-title">该格式（{{ extLabel }}）不支持在线预览</p>
        <p class="preview-fallback-sub">请点击右下角「下载」按钮保存到本地后查看</p>
        <p class="preview-fallback-sub">{{ sizeText(file?.fileSize) }}</p>
      </div>
    </div>
    <template #footer>
      <el-button @click="visible = false">关 闭</el-button>
      <el-button type="primary" :loading="downloading" :disabled="!file?.fileId" @click="onDownload">
        下 载
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup name="AttachPreview">
import { computed, getCurrentInstance, ref, watch } from 'vue'
import { Document, WarningFilled } from '@element-plus/icons-vue'
import { downloadBizFile } from '@/api/sztb/support/bizFile'
import { blobValidate } from '@/utils/ruoyi'
import { docxFromBlob, extOf, mimeOf, previewKindOf, sheetsFromBlob } from '@/utils/attachPreview'

const props = defineProps({
  /** 弹窗开关（v-model） */
  modelValue: { type: Boolean, default: false },
  /** 附件对象：{ fileId, fileName, fileExt, fileSize } */
  file: { type: Object, default: null }
})
const emit = defineEmits(['update:modelValue'])
const { proxy } = getCurrentInstance()

const visible = computed({
  get: () => props.modelValue,
  set: (v) => emit('update:modelValue', v)
})

const loading = ref(false)
const downloading = ref(false)
const url = ref('')
/** image | pdf | sheet | word | other */
const kind = ref('')
const error = ref('')
const sheets = ref([])
const sheetActive = ref('')
const wordHtml = ref('')
const wordNote = ref('')

const extLabel = computed(() => (extOf(props.file) || '未知').toUpperCase())
const sheetHtml = computed(() => {
  const cur = sheets.value.find((s) => s.name === sheetActive.value)
  return cur ? cur.html : ''
})

/** 取附件二进制；后端错误也走 blob 通道，这里扒出真实 msg 而不是把 JSON 当图片渲染 */
async function fetchBlob(f) {
  const blob = await downloadBizFile(f.fileId)
  if (blobValidate(blob)) return blob
  let msg = '附件读取失败'
  try {
    const parsed = JSON.parse(await blob.text())
    msg = parsed.msg || (parsed.code === 403 ? '当前账号无附件下载权限（sztb:file:download）' : msg)
  } catch (e) {
    /* 解析不出就沿用兜底文案 */
  }
  throw new Error(msg)
}

function revoke() {
  if (url.value) {
    URL.revokeObjectURL(url.value)
    url.value = ''
  }
}

function reset() {
  revoke()
  kind.value = ''
  error.value = ''
  sheets.value = []
  sheetActive.value = ''
  wordHtml.value = ''
  wordNote.value = ''
}

async function load() {
  const f = props.file
  if (!f?.fileId) return
  reset()
  const ext = extOf(f)
  kind.value = previewKindOf(ext)
  if (kind.value === 'other') return

  loading.value = true
  try {
    const blob = await fetchBlob(f)
    if (kind.value === 'image' || kind.value === 'pdf') {
      url.value = URL.createObjectURL(new Blob([blob], { type: mimeOf(ext) }))
    } else if (kind.value === 'sheet') {
      const list = await sheetsFromBlob(blob)
      sheets.value = list
      sheetActive.value = list[0]?.name || ''
      if (!list.length) error.value = '该表格没有可显示的工作表'
    } else if (kind.value === 'word') {
      const res = await docxFromBlob(blob)
      wordHtml.value = res.html
      wordNote.value = res.messages.length
        ? '部分样式（字号 / 页边距 / 批注）未在预览中还原，需要原样版式请下载。'
        : ''
      if (!res.html) error.value = '该 Word 文档没有可显示的正文'
    }
  } catch (e) {
    error.value = e?.message || '附件加载失败'
  } finally {
    loading.value = false
  }
}

/** 打开即加载；换一份附件（弹窗不关）也重新取 */
watch(
  () => [props.modelValue, props.file?.fileId],
  ([open]) => {
    if (open) load()
    else reset()
  }
)

async function onDownload() {
  const f = props.file
  if (!f?.fileId || downloading.value) return
  downloading.value = true
  try {
    const blob = await fetchBlob(f)
    const objUrl = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = objUrl
    link.download = f.fileName || 'attachment'
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    URL.revokeObjectURL(objUrl)
  } catch (e) {
    proxy.$modal.msgError(e?.message || '附件下载失败')
  } finally {
    downloading.value = false
  }
}

function sizeText(bytes) {
  const n = Number(bytes)
  if (!Number.isFinite(n) || n <= 0) return ''
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  return (n / 1024 / 1024).toFixed(1) + ' MB'
}
</script>

<style lang="scss" scoped>
.attach-preview-body {
  min-height: 320px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.preview-image {
  width: 100%;
  max-height: 70vh;
  cursor: zoom-in;
}

.preview-frame {
  width: 100%;
  height: 70vh;
  border: 0;
}

/* PDF：iframe 占满，下面留一条「白屏怎么办」的出口 */
.preview-pdf {
  width: 100%;
  align-self: stretch;
}

.preview-pdf-tip {
  margin: 6px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
  text-align: right;
}

/* Excel：多工作表页签 + 可横向滚动的表格 */
.preview-sheet {
  width: 100%;
  max-height: 70vh;
  overflow: auto;
  align-self: stretch;
}

.sheet-tabs {
  position: sticky;
  top: 0;
  z-index: 1;
  background: #fff;
}

.sheet-html {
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

/* Word：mammoth 转出的结构（标题 / 段落 / 表格），保留基本排版 */
.preview-word {
  width: 100%;
  max-height: 70vh;
  overflow: auto;
  align-self: stretch;
  padding: 4px 8px;
}

.word-html {
  font-size: 14px;
  line-height: 1.8;
  color: var(--mju-text-primary);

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

.preview-word-note {
  margin: 8px 0 0;
  font-size: 12px;
  color: var(--mju-text-muted);
}

.preview-fallback {
  text-align: center;
  padding: 48px 16px;
  color: var(--mju-text-muted);
}

.preview-fallback-icon {
  font-size: 42px;
  color: var(--el-color-warning);
}

.preview-fallback-title {
  margin: 10px 0 4px;
  font-size: 14px;
  color: var(--mju-text-primary);
}

.preview-fallback-sub {
  margin: 2px 0 0;
  font-size: 12px;
}
</style>
