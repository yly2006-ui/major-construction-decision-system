/**
 * 佐证附件在线预览的公共口径（2026-11-05）
 *
 * 【为什么抽出来】原来评审评分页（review/score.vue）与企业佐证弹窗
 *   （major/atlas/AtlasEvidenceDialog.vue）各写一份「扩展名 → 预览方式」，
 *   结果两边能力不一致（一边只有图片能看，一边连 PDF 都提示不支持）。
 *   预览类型判定、MIME 补全、Excel / Word 解析统一收在这里，谁用谁 import。
 *
 * 【为什么不能直接把下载地址塞进 img/iframe】
 *   受控下载 `/sztb/file/download/{fileId}` 需要登录令牌，且响应恒为
 *   `application/octet-stream`。必须先 downloadBizFile() 取回 Blob，
 *   再按真实类型重建 Blob（PDF 尤其依赖 MIME 才会走浏览器内置阅读器）。
 *
 * 【各格式的预览方式】
 *   image（jpg/png/gif/bmp/webp/svg）→ el-image
 *   pdf                             → iframe（Chromium 内置阅读器）+ 新窗口兜底
 *   xlsx / xls / csv                → SheetJS 解析成 HTML 表格（多 sheet 分页签）
 *   docx                            → mammoth 转 HTML（保留标题/段落/表格）
 *   doc（97-2003 二进制）、zip 等    → 不支持在线预览，只给下载出口
 */

/** 图片：浏览器原生能渲染的格式 */
export const IMAGE_EXTS = ['jpg', 'jpeg', 'png', 'gif', 'bmp', 'webp', 'svg']

/** PDF：Chromium 自带阅读器 */
export const PDF_EXTS = ['pdf']

/** 表格：SheetJS 能解析的格式（csv 也走同一个解析器） */
export const SHEET_EXTS = ['xlsx', 'xls', 'csv']

/**
 * Word：mammoth 只认 OOXML（.docx）。
 * ★ 老的 `.doc` 是二进制复合文档，mammoth 明确不支持，别误加进来。
 */
export const WORD_EXTS = ['docx']

/**
 * 取附件扩展名（小写、不带点）
 *
 * ★ 先看台账字段 `fileExt`，为空时从文件名尾部推断 —— 历史数据里
 *   `file_ext` 有没回填的行，只认字段会把 PDF 误判成「不支持预览」。
 */
export function extOf(f) {
  const fromField = String(f?.fileExt || '').trim().toLowerCase().replace(/^\./, '')
  if (fromField) return fromField
  const m = String(f?.fileName || '').match(/\.([^.]+)$/)
  return m ? m[1].toLowerCase() : ''
}

/** 扩展名 → 重建 Blob 用的 MIME（PDF 必须准，否则浏览器不肯内置渲染） */
export function mimeOf(ext) {
  if (IMAGE_EXTS.includes(ext)) return ext === 'jpg' ? 'image/jpeg' : `image/${ext}`
  if (PDF_EXTS.includes(ext)) return 'application/pdf'
  if (ext === 'csv') return 'text/csv'
  if (SHEET_EXTS.includes(ext)) return 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
  if (WORD_EXTS.includes(ext)) return 'application/vnd.openxmlformats-officedocument.wordprocessingml.document'
  return 'application/octet-stream'
}

/**
 * 预览方式判定
 * @returns {'image'|'pdf'|'sheet'|'word'|'other'}
 */
export function previewKindOf(ext) {
  if (IMAGE_EXTS.includes(ext)) return 'image'
  if (PDF_EXTS.includes(ext)) return 'pdf'
  if (SHEET_EXTS.includes(ext)) return 'sheet'
  if (WORD_EXTS.includes(ext)) return 'word'
  return 'other'
}

/**
 * Excel / CSV → 多张 HTML 表格
 *
 * ★ 用 `sheet_to_html` 而不是自己遍历单元格：合并单元格、日期格式、列宽
 *   这些坑它都处理好了；这里只负责在弹窗里给个能读的预览。
 * ★ 空 sheet 也给出来（SheetNames 里有、内容为空），否则用户以为丢了页签。
 *
 * @param {Blob} blob
 * @returns {Promise<Array<{ name: string, html: string }>>}
 */
export async function sheetsFromBlob(blob) {
  const { read, utils } = await import('xlsx')
  const buf = await blob.arrayBuffer()
  const wb = read(buf, { type: 'array' })
  return (wb.SheetNames || []).map((name) => {
    const raw = utils.sheet_to_html(wb.Sheets[name], { editable: false })
    // ★ sheet_to_html 返回的是**整份 HTML 文档**（含 <html><head><title>SheetJS…</title>），
    //   直接 v-html 到 div 里会多出 head 结构 ⇒ 只截出 <table> 片段。
    const m = raw.match(/<table[\s\S]*<\/table>/i)
    return { name, html: m ? m[0] : '' }
  })
}

/**
 * Word(.docx) → HTML
 *
 * `convertToHtml` 只转结构（标题 / 段落 / 表格 / 列表 / 图片），
 * 字号、页边距这类版式信息不会 1:1 还原 —— 预览目的是「看清写了什么」，
 * 需要原样版式请下载。
 *
 * @param {Blob} blob
 * @returns {Promise<{ html: string, messages: string[] }>}
 */
export async function docxFromBlob(blob) {
  // mammoth 是 CJS：打包后 `default` 与命名导出可能同时存在，两种形态都兼容
  const mod = await import('mammoth')
  const api = mod.default && mod.default.convertToHtml ? mod.default : mod
  const arrayBuffer = await blob.arrayBuffer()
  const result = await api.convertToHtml({ arrayBuffer })
  return { html: result.value || '', messages: (result.messages || []).map((m) => m.message) }
}
