/**
 * 专业画像总览 · 五张子页入口卡片的**等距插画**资源映射
 *
 * ## 素材放哪
 * 插画放在 `src/assets/profile-btn/`，**文件名就是卡片名（去掉「图 / 表」后缀）**：
 * ```
 * 产业.png / 岗位.png / 招生.png / 就业.png / 能力.png
 * ```
 * 新增/替换素材时只要文件名对得上，本文件不用改。
 *
 * ## 为什么用 glob 而不是 5 行 import
 * 与 `dashboardArt.js` 同一套理由：中文文件名逐个 `import` 既啰嗦又容易写错路径；
 * `import.meta.glob` 由 Vite 在构建期静态分析，取值就是打包后的 hash URL。
 * ★ 新增素材后 **dev server 必须重启**（glob 是启动期预扫描，热更新不会补扫新文件）。
 *
 * ## 契约
 * `profileArt(tab)` 返回图片 URL；**没有对应素材时返回 `''`**，
 * `portrait.vue` 的卡片会照常回落到原来的「圆形图标底」样式，不会出现裂图。
 */
const ART_MODULES = import.meta.glob('../../assets/profile-btn/*.png', {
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
 * 子页 tab → 素材文件名
 *
 * ★ 用 tab 而不是 title 做映射：title（产业图/岗位图…）可能改文案，tab 与路由段落绑定，稳定。
 *   注：`enrollment`/`employment`（招生/就业）后端尚无接口，但素材已到位，先渲染插画不影响。
 */
const FILENAME_BY_TAB = {
  industry: '产业',
  post: '岗位',
  enrollment: '招生',
  employment: '就业',
  capability: '能力'
}

/**
 * 取某张子页入口卡片的插画地址
 *
 * @param {string} tab 子页 tab（`industry` / `post` / `enrollment` / `employment` / `capability`）
 * @returns {string} 图片 URL；无素材时为空串（调用方回落图标位）
 */
export function profileArt(tab) {
  const filename = FILENAME_BY_TAB[tab]
  return (filename && ART_BY_FILENAME[filename]) || ''
}
