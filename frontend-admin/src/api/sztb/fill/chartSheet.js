import request from '@/utils/request'

/**
 * 产业图 / 岗位图 —— 表格填报（后端 2026-11-01 新增，模块 04）
 *
 * 口径与老的四图卡片填报**完全不同**：老的是一条链一行、按行增删改；
 * 这里是**整张表一次读写**，内容以 JSON 原样落库（`fill_chart_sheet.payload_json`），
 * 服务端不重排、不做业务校验，只校验「能解析成对象、rows 是数组」。
 *
 * 三个接口三种权限（后端有意拆开，不是一个权限打天下）：
 *   · list  —— 打开自己的表（专业负责人，`sztb:chartSheet:list`）
 *   · edit  —— 保存（专业负责人，`sztb:chartSheet:edit`）
 *   · query —— 只读查看（学院管理员 / 校领导 / 教务处 / 评审专家，`sztb:chartSheet:query`）
 * 专家没有填报菜单，所以不能要求他们持有 list —— 只读角色请一律走 view。
 *
 * ★ 响应信封：三个接口都返回 `R<T>`，业务数据在 `res.data`（`ChartSheetVo`）。
 * ★ 乐观锁：`version` 必须回传**打开时拿到的值**。不一致后端返回失败（code=500），
 *   文案形如「保存失败，数据已被他人修改，请刷新后重试」——调用方按文案分流到「重新加载」。
 * ★ 内容没变时后端直接返回现有行、**不推进版本号**，所以「打开就自动保存一次」是安全的。
 * ★ 保存上限 2MB（字符数），超了后端拒绝；前端在序列化后先自检，避免白跑一趟。
 *
 * 数据形状（后端实体注释里的样例，前端序列化层见 views/major/atlas/atlasPayload.js）：
 *   { columns: [{key,label}],
 *     rows: [{ rowId, stage, name,
 *              cells: { enterprise:[{id,name,files:[]}], post:[], task:[], knowledge:[],
 *                       skill:[], course:[] } }] }
 *   ⚠ `cells` 的键是**后端口径**（单数 enterprise/post/task/...），
 *     与前端列键（companies/posts/tasks/...）不同，转换只发生在 atlasPayload.js 一处。
 */

/**
 * 打开表格（填报端）
 *
 * 未填过时**也返回对象**：`sheetId=null`、`version=0`、`payloadJson=null`，
 * 前端据此判断「新建」还是「续填」，不需要再捕 404。
 * 册子已提交锁定后仍能读（要改必须先退回或解锁），因此本接口不能当编辑可行性的判据，
 * 编辑与否由 `sztb:submission:query` 拿到的册子状态 + `sztb:chartSheet:edit` 权限共同决定。
 *
 * @param {number} submissionId 册子ID
 * @param {'industry'|'post'} sheetType 表格类型
 * @returns {Promise} data 为 ChartSheetVo
 */
export function getChartSheet(submissionId, sheetType) {
  return request({
    url: `/sztb/fill/chartSheet/${submissionId}/${sheetType}`,
    method: 'get'
  })
}

/**
 * 只读查看表格（院长 / 校领导 / 专家）
 *
 * 与 `getChartSheet` 返回同一结构，区别只在权限串与**不过编辑守卫**：
 * 册子锁定后仍要能看，这是「院长能审、专家能看到图」的前提。
 *
 * @param {number} submissionId 册子ID
 * @param {'industry'|'post'} sheetType 表格类型
 * @param {boolean} [silent] 置 true 时失败不弹全局提示，由调用方降级
 * @returns {Promise} data 为 ChartSheetVo
 */
export function viewChartSheet(submissionId, sheetType, silent = false) {
  return request({
    url: `/sztb/fill/chartSheet/view/${submissionId}/${sheetType}`,
    method: 'get',
    headers: silent ? { silent: true } : {}
  })
}

/**
 * 整表保存
 *
 * **整表覆盖**语义，不是增量：`payloadJson` 就是用户看到的这一整张表。
 * `version` 传打开时拿到的版本号；首次保存传 0。
 *
 * ★ 默认 `silent=true`：保存失败要由页面区分「冲突」与「其它错误」，
 *   交给全局拦截器只会弹一条分不清原因的红条。页面自己给文案。
 *
 * @param {Object} data 保存入参
 * @param {number} data.submissionId 册子ID
 * @param {'industry'|'post'} data.sheetType 表格类型
 * @param {string} data.payloadJson 整表 JSON 字符串
 * @param {number} data.version 乐观锁版本（0=首次保存）
 * @param {boolean} [silent] 是否静默（默认 true）
 * @returns {Promise} data 为保存后的 ChartSheetVo（含新版本号）
 */
export function saveChartSheet(data, silent = true) {
  return request({
    url: '/sztb/fill/chartSheet/save',
    method: 'post',
    data,
    headers: silent ? { silent: true } : {}
  })
}
