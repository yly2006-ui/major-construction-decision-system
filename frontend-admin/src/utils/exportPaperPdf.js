/**
 * 四图一表 → PDF：html2canvas 截图 + jsPDF 拼页
 *
 * 为什么不再用 `window.print()`：原生打印要用户在对话框里自己把「目标」改成
 * 「另存为 PDF」、自己选目录，甲方反馈找不到「另存为」。改成这套之后点一下直接下载。
 *
 * 排版思路（**逐模块截图**，不是整页截一张）：
 * 1. 把 `.print-header` / `.map-banner` / 每个 `.map-block` 当作一个「单元」，各自截图；
 * 2. 单元按 A4 横向内容区（281mm × 190mm）顺排：放不下就换页；
 * 3. 图 1 / 图 2 是**表格**，行数多时会比一页还高 —— 按**行边界**切片，
 *    续页顶部把表头那一条从原图里裁出来重贴（等价于打印时的 table-header-group）；
 * 4. 图 3 / 图 4 / 表 1 高度稳定，正常整块落一页。
 *
 * ⚠ 截图必须在 `body.mju-pdf-mode` 下进行：html2canvas 只读**屏幕样式**，
 *   不会评估 `@media print`，纸张版式（抬头、字号、列宽、KPI 一行排开）靠这个类触发，
 *   见 charts.vue / atlas.scss 里的 `paper-layout`、`atlas-paper-layout` mixin。
 * ⚠ 两个库都用**动态 import**：只有真的点导出才加载，不进首屏包（约 +500KB）。
 */

/** A4 横向 + 纸张边距（与打印样式的 `@page { margin: 10mm 8mm }` 保持一致） */
const PAGE = { w: 297, h: 210, top: 10, right: 8, bottom: 10, left: 8 }

/** 纸张内容区（mm） */
export const PAPER_CONTENT_W = PAGE.w - PAGE.left - PAGE.right // 281
export const PAPER_CONTENT_H = PAGE.h - PAGE.top - PAGE.bottom // 190

/** 纸张内容区对应的 CSS 像素宽（96dpi）：1062px，与 mju-pdf-mode 里锁的宽度同一个数 */
export const PAPER_WIDTH_PX = Math.round((PAPER_CONTENT_W * 96) / 25.4)

/** 截图倍率：2 倍 ≈ 192dpi，正文清晰且文件不至于太大 */
const SCALE = 2
/** 截图用 JPEG，PNG 在同样清晰度下体积是它的 3~5 倍 */
const JPEG_QUALITY = 0.95
/** 模块之间的垂直间距（mm） */
const GAP = 3
/** 当前页剩余高度不足这个值就不再硬塞（否则只放得下一条窄缝） */
const MIN_FIRST_GAP_MM = 40

const nextFrames = () => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)))

/**
 * 量一个单元的行结构（CSS px，相对单元左上角）
 * 行元素：表格内的 `.atlas-row`、老看板的 `.map-row`
 */
function measure(el) {
  const base = el.getBoundingClientRect()
  const rows = []
  el.querySelectorAll('.atlas-row, .map-row').forEach((r) => {
    const b = r.getBoundingClientRect()
    rows.push({
      top: b.top - base.top,
      h: b.height,
      head: r.classList.contains('atlas-head-row') || r.classList.contains('map-head-row')
    })
  })
  const head = rows.find((r) => r.head)
  return {
    width: base.width,
    height: base.height,
    rows,
    headTop: head ? head.top : 0,
    headH: head ? head.h : 0
  }
}

/**
 * 把单元拆成「不可再分的竖直块」：标题区 / 每一行 / 尾部留白。
 * 分页只在这些边界上切，行不会被拦腰切断。
 */
function buildAtoms(geo) {
  const atoms = []
  let prev = 0
  for (const r of geo.rows) {
    if (r.top > prev + 0.5) atoms.push({ top: prev, h: r.top - prev })
    atoms.push({ top: r.top, h: r.h })
    prev = r.top + r.h
  }
  if (geo.height > prev + 0.5) atoms.push({ top: prev, h: geo.height - prev })
  return atoms.length ? atoms : [{ top: 0, h: geo.height }]
}

/**
 * 按行把单元切成若干页片段
 * @param {object} geo measure() 的结果
 * @param {number} firstCapPx 当前页还能用的高度（px）
 * @param {number} fullCapPx 整页可用高度（px）
 * @param {boolean} keepRows 是否按行切（表格类）；false 时等高均分
 */
function packFragments(geo, firstCapPx, fullCapPx, keepRows) {
  const frags = []
  if (!keepRows) {
    let y = 0
    let cap = firstCapPx
    while (y < geo.height - 0.5) {
      const h = Math.min(cap, geo.height - y)
      frags.push({ sy: y, sh: h, header: false })
      y += h
      cap = fullCapPx
    }
    return frags
  }

  const atoms = buildAtoms(geo)
  let cur = null
  let cap = firstCapPx
  const close = () => {
    if (!cur) return
    frags.push(cur)
    cur = null
    // 续页顶部要贴表头，可用高度要扣掉表头
    cap = fullCapPx - (geo.headH || 0)
  }
  for (const a of atoms) {
    if (cur && cur.sh + a.h <= cap + 0.5) {
      cur.sh += a.h
      continue
    }
    close()
    cur = { sy: a.top, sh: a.h, header: frags.length > 0 }
  }
  close()
  return frags
}

/**
 * 从一个页片段生成位图：续页先画表头条，再画本页内容
 */
function renderFragment(src, frag, geo) {
  // html2canvas 的位图宽度是 `CSS 宽 × scale` 取整后的值，别拿常量硬算，用实际比例
  const ratio = geo.width > 0 ? src.width / geo.width : SCALE
  const headPx = frag.header ? Math.round(geo.headH * ratio) : 0
  const sy = Math.round(frag.sy * ratio)
  const sh = Math.round(frag.sh * ratio)
  const canvas = document.createElement('canvas')
  canvas.width = src.width
  canvas.height = headPx + sh
  const ctx = canvas.getContext('2d')
  ctx.fillStyle = '#ffffff'
  ctx.fillRect(0, 0, canvas.width, canvas.height)
  if (headPx) {
    ctx.drawImage(src, 0, Math.round(geo.headTop * ratio), src.width, headPx, 0, 0, src.width, headPx)
  }
  ctx.drawImage(src, 0, sy, src.width, sh, 0, headPx, src.width, sh)
  return canvas
}

/**
 * 导出四图一表 PDF
 *
 * @param {object}   opts
 * @param {HTMLElement} opts.root      导出范围（`.print-area`），调用前应已加 `body.mju-pdf-mode`
 * @param {string}   opts.fileName     文件名（不含扩展名）
 * @param {Function} [opts.onProgress] 进度回调 (done, total, 单元标题)
 * @returns {Promise<{ pages: number, size: number }>}
 */
export async function exportPaperPdf({ root, fileName = '四图一表', onProgress }) {
  if (!root) throw new Error('没有可导出的内容')

  const [{ default: html2canvas }, { jsPDF }] = await Promise.all([
    import('html2canvas'),
    import('jspdf')
  ])

  const units = Array.from(root.querySelectorAll('.print-header, .map-banner, .map-block'))
    .filter((el) => el.getBoundingClientRect().height > 0)
  if (!units.length) throw new Error('没有可导出的内容')

  const doc = new jsPDF({ orientation: 'landscape', unit: 'mm', format: 'a4', compress: true })
  const bottom = PAGE.h - PAGE.bottom
  let cursorY = PAGE.top

  const newPage = () => {
    doc.addPage()
    cursorY = PAGE.top
  }

  for (let i = 0; i < units.length; i++) {
    const el = units[i]
    const title = (el.querySelector?.('.map-block-title')?.textContent || '').trim() || '材料'
    onProgress?.(i + 1, units.length, title)

    await nextFrames()
    const geo = measure(el)
    if (!geo.width || !geo.height) continue

    const canvas = await html2canvas(el, {
      scale: SCALE,
      backgroundColor: '#ffffff',
      useCORS: true,
      logging: false,
      // 视口给足宽度，避免窄屏下内容被外层 overflow 裁掉
      windowWidth: Math.max(document.documentElement.clientWidth, PAPER_WIDTH_PX + 200)
    })

    // ⚠ 这里有两套「每毫米多少像素」，别混：
    //   canvasPxPerMm —— 位图像素 / mm，用来把截图高度换算成毫米；
    //   cssPxPerMm    —— CSS 像素 / mm，分页切片（geo 全是 CSS px）必须用它。
    //   混用会差一个 scale 倍（2 倍），容量算大一倍 ⇒ 一行被切在页底。
    const canvasPxPerMm = canvas.width / PAPER_CONTENT_W
    const cssPxPerMm = geo.width / PAPER_CONTENT_W
    const hMm = canvas.height / canvasPxPerMm
    const remainMm = bottom - cursorY
    const wholeFitsPage = hMm <= PAPER_CONTENT_H + 0.5

    // ① 整块能放下：直接贴
    if (wholeFitsPage && hMm <= remainMm + 0.5) {
      doc.addImage(canvas.toDataURL('image/jpeg', JPEG_QUALITY), 'JPEG', PAGE.left, cursorY, PAPER_CONTENT_W, hMm)
      cursorY += hMm + GAP
      continue
    }

    // ② 整块能放下一页、但本页塞不下：换页（图 3 / 图 4 / 表 1 走这里，保证不被拆）
    const hasRows = geo.rows.length > 0
    if (wholeFitsPage && !hasRows) {
      newPage()
      doc.addImage(canvas.toDataURL('image/jpeg', JPEG_QUALITY), 'JPEG', PAGE.left, cursorY, PAPER_CONTENT_W, hMm)
      cursorY += hMm + GAP
      continue
    }

    // ③ 需要跨页：表格按行切（续页重贴表头），非表格等高均分
    if (remainMm < MIN_FIRST_GAP_MM && wholeFitsPage) newPage()

    const firstCapPx = Math.max(1, bottom - cursorY) * cssPxPerMm
    const frags = packFragments(geo, firstCapPx, PAPER_CONTENT_H * cssPxPerMm, hasRows)

    frags.forEach((frag, fi) => {
      if (fi > 0) newPage()
      const pageCanvas = renderFragment(canvas, frag, geo)
      const pageHMm = pageCanvas.height / canvasPxPerMm
      doc.addImage(pageCanvas.toDataURL('image/jpeg', JPEG_QUALITY), 'JPEG', PAGE.left, cursorY, PAPER_CONTENT_W, pageHMm)
      cursorY += pageHMm + GAP
    })
  }

  const blob = doc.output('blob')
  doc.save(fileName.toLowerCase().endsWith('.pdf') ? fileName : `${fileName}.pdf`)
  return { pages: doc.getNumberOfPages(), size: blob.size }
}
