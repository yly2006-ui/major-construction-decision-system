/**
 * 驾驶舱 KPI 卡右上角**等距插画**的资源映射
 *
 * ## 素材放哪
 * 插画放在 `src/assets/dashboard-btn/`，**文件名就是设计稿上的卡片名**：
 * ```
 * 在招专业.png / 填报率.png / 红线预警.png / SLA 达成率.png / 专家均分.png / COI 锁定任务.png
 * ```
 * 新增/替换素材时只要文件名对得上，本文件不用改。
 * （`KpiCard.vue` 顶部注释里提到的 `src/assets/images/dashboard/` 是早期预留路径，
 *   实际素材已统一放在 `dashboard-btn/`，此处按实际目录取。）
 *
 * ## 为什么用 glob 而不是 6 行 import
 * 文件名带空格与中文（`COI 锁定任务.png`），逐个 `import` 写死路径既啰嗦又容易写错；
 * `import.meta.glob` 由 Vite 在构建期静态分析，取值就是打包后的 hash URL。
 *
 * ## 契约
 * `kpiArt(key)` 返回图片 URL；**没有对应素材时返回 `''`**，
 * `KpiCard` 会照常回落到「图标 + 低透明度渐变底」的老样子，不会出现裂图。
 */
const ART_MODULES = import.meta.glob('../../assets/dashboard-btn/*.png', {
  eager: true,
  query: '?url',
  import: 'default'
})

/** { 去扩展名的文件名: url } */
const ART_BY_FILENAME = Object.entries(ART_MODULES).reduce((acc, [filePath, url]) => {
  const name = filePath.split('/').pop().replace(/\.png$/i, '').trim()
  acc[name] = url
  return acc
}, {})

/**
 * 卡片 key → 素材文件名
 *
 * ★ 用 key 而不是 label 做映射：label 是文案、随时可能改，key 是稳定的。
 *
 * ⚠ `redLine` / `slaRate` 两张卡当前**已隐藏**（见 `views/dashboard/index.vue` 里
 *   「红线预警 / SLA 达成率已隐藏」的注释）：它们由接口 notInScope 驱动、恒显示「—」，
 *   不携带指标值。映射保留，将来后端补了数据源、卡片放回来即可直接用。
 */
const FILENAME_BY_KEY = {
  activeMajor: '在招专业',
  fillRate: '填报率',
  redLine: '红线预警',
  slaRate: 'SLA 达成率',
  expertAvg: '专家均分',
  coiLocked: 'COI 锁定任务'
}

/**
 * 取某张 KPI 卡的插画地址
 *
 * @param {string} key 卡片 key（见 `views/dashboard/index.vue` 的 `kpiCards`）
 * @returns {string} 图片 URL；无素材时为空串（调用方回落图标位）
 */
export function kpiArt(key) {
  const filename = FILENAME_BY_KEY[key]
  return (filename && ART_BY_FILENAME[filename]) || ''
}
