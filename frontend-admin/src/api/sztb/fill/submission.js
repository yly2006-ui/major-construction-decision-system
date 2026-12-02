import request from '@/utils/request'

/**
 * 专业年度提报册子（模块 04 · T04-1 / T04-6）
 *
 * 册子是四图一表的容器，也是 A 线交给 B 线的唯一点。四张图（产业图/岗位图/招生图/就业图）
 * 与能力表都挂在册子下，**填报页进来第一件事就是拿册子**：
 *
 *   0. GET /sztb/fill/submission/myBatches        取「我能填的批次」—— 专业负责人工作台入口，
 *      先拿 batchId（该角色没有批次列表/驾驶舱权限，拿不到批次就进不了填报）
 *   1. GET /sztb/fill/submission/my/{batchId}      按 (批次, 当前用户专业) 取册子，没有则懒生成 draft
 *   2. GET /sztb/fill/submission/detail/{submissionId}  一次性拿到四图一表全集 + 进度 + 预检 + 运行时阈值
 *   3. 各子资源接口（产业图 / 岗位图 / 三级映射 / 能力表）分别保存
 *   4. GET /sztb/fill/submission/check/{submissionId}   提交前预检（不落库）
 *   5. POST /sztb/fill/submission/submit/{submissionId} 提交即锁（BR-FILL-05）
 *
 * 状态机（只有 draft 与 rejected 可编辑，其余一律只读）：
 *   draft ──submit──> college_audit ──collegePass──> locked ──(B线冻结)──> snapshot
 *     ↑                     │
 *     └──── unlock ──── rejected ──(编辑后) submit ──> college_audit
 *
 * ★ 分页信封：SubmissionController 直接返回 TableDataInfo，响应是**平铺**形态
 *   `{code,msg,rows,total}` → 取 `res.rows` / `res.total`（不是 B 线的 `res.data.rows`）。
 * ★ 聚合接口（/detail、/check、/my、/stats、/log、/package）返回 `R<Vo>` → 取 `res.data`。
 * ★ 行级权限在服务层完成（专业负责人只看本专业、学院管理员只看本院），前端不做二次过滤；
 *   2026-09-28 起 `submit` / `package` 也按同一套 visibleError 复核归属（原先只校验册子存在）。
 * ★ `openDetail` 下发的 params（挂起分钟数、证据家数下限、耗时基准线等）**前端不得硬编码**；
 *   该接口要 `sztb:submission:query`（2026-10-05 实测：102 学院管理员 / 103 专业负责人 /
 *   104 评审专家 / 107 教务处有；100 校领导与 105 系统管理员没有）→ 调用方须能降级。
 *   ⚠ 原注释写「108 校领导没有」有误：108 是 `dean`（学院管理员侧的另一 key，已删除），
 *     100 才是校领导；且 104 评审专家实际上是有的。
 */

/**
 * 查询册子台账
 *
 * @param {Object} query 查询参数
 * @param {number} [query.yearId] 学年ID（BR-ACAD-01）
 * @param {number} [query.batchId] 批次ID（精确）
 * @param {number} [query.collegeId] 学院ID（冗余列过滤）
 * @param {number} [query.majorId] 专业ID（精确）
 * @param {string} [query.status] 册子状态，字典 eval_submission_status
 * @param {string} [query.helpFlag] 超填报基准线标记（1是）
 * @param {string} [query.submissionCode] 业务编码（模糊），如 FILL-CS
 * @param {number} [query.pageNum] 页码，默认 1
 * @param {number} [query.pageSize] 每页条数，默认 10
 * @returns {Promise} 平铺分页结果，取 res.rows / res.total
 */
export function listSubmission(query) {
  return request({
    url: '/sztb/fill/submission/list',
    method: 'get',
    params: query
  })
}

/**
 * 查询填报进度统计
 *
 * 统计口径与 list 共用同一套行级收窄规则：专业负责人看到的是「本专业」完成率，
 * 教务处看到的是全校。册子总数为 0 时完成率返回 null（不返回 0）。
 *
 * @param {Object} query 同 listSubmission 的过滤字段
 * @returns {Promise} data 为 SubmissionStatsVo
 */
export function getSubmissionStats(query) {
  return request({
    url: '/sztb/fill/submission/stats',
    method: 'get',
    params: query
  })
}

/**
 * 取我在指定批次的册子（专业负责人工作台入口）
 *
 * ★ 没有册子会**按需生成一条 draft 落库**（设计成懒生成，否则专业负责人打开页面只会空白）。
 *   幂等：重复调用不会产生第二份（uk_sub_batch_major 兜底）。
 * ★ 当前用户既不是该专业负责人、该专业也不在其学院范围内时返回失败。
 * ★ **本接口会建册子，调用前必须先过工作台准入双闸**（`views/prof/my-major.vue`
 *   `applyWorkbenchGate()`：批次处于填报期 且 本专业在本批次参评范围内）。
 *   后端**不做**这道闸 —— 服务层只校验批次存在与专业归属，不看阶段、也不看参评范围；
 *   谁调它谁就得自己先过滤，否则会给没被派活的批次凭空建出一份 draft 册子。
 * ★ 返回的 majorId 必须与页面当前专业核对 —— 别把「我的册子」当成「这个专业的册子」渲染。
 *
 * @param {number} batchId 批次ID
 * @returns {Promise} data 为 SubmissionVo
 */
export function mySubmission(batchId) {
  return request({
    url: '/sztb/fill/submission/my/' + batchId,
    method: 'get'
  })
}

/**
 * 取「我能填的批次」（专业负责人工作台的**入口**）
 *
 * ★ 为什么必须有这个接口：`/my/{batchId}` 必须带 batchId，而专业负责人既没有
 *   `sztb:batch:list`（批次列表）、也没有 `sztb:dashboard:query`（驾驶舱），
 *   菜单里也没有批次页 —— 缺本接口就拿不到 batchId，整条填报链路走不通。
 * ★ **本接口只做粗筛**：按账号绑定的专业 + 排除已归档（stage = archived）。
 *   它**不认参评范围、也不认批次阶段** —— 筹备期批次、没圈进参评范围的专业都会照常列出。
 *   ⚠ 所以**不能直接把它的返回当"我的待办"渲染**：工作台准入双闸
 *   （① 批次处于填报期 ② 本专业在 `eval_batch_major` 中 `in_scope_flag='1'`）
 *   **由前端施加**，见 `views/prof/my-major.vue#applyWorkbenchGate()`；
 *   必须在调 `/my/{batchId}`（会懒生成册子）之前完成过滤。
 * ★ 册子字段（submissionId / submissionStatus）为 null 是**正常态**而非异常：
 *   册子由 `/my/{batchId}` 懒生成，「没打开过就没有」，前端应据此引导进入填报。
 * ★ 按当前账号绑定的专业收窄；账号未绑定专业时返回失败（中文 msg 可直接提示）。
 * ★ 空数组是正常态（没有进行中的批次），不是错误。
 *
 * @returns {Promise} data 为 SubmissionBatchVo 数组（按 batchId 倒序）
 *   { batchId, batchCode, batchName, batchType, stage, fillDeadline, snapshotDate,
 *     submissionId, submissionStatus, submissionStatusLabel }
 */
export function myBatches() {
  return request({
    url: '/sztb/fill/submission/myBatches',
    method: 'get'
  })
}

/**
 * 查询册子详情（只含册子基础信息，不含四图一表内容）
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise} data 为 SubmissionVo
 */
export function getSubmission(submissionId) {
  return request({
    url: '/sztb/fill/submission/' + submissionId,
    method: 'get'
  })
}

/**
 * 打开填报（主接口）
 *
 * 一次返回：册子头 + 四图一表全部明细行 + 进度 + 预检报告 + 运行时阈值。
 * 副作用：owner_user_id 为空且当前用户正是该专业负责人时懒认领为当前用户。
 * 已提交锁定的册子照常返回内容，但 editableFlag=false → 前端转只读渲染。
 *
 * ★ 需要 `sztb:submission:query`（专业负责人/教务处/学院管理员有，院长与校领导没有）
 *   → 调用方应捕获失败并降级到 industryMap 接口取数。
 * ★ 专家端**不要再用它读评审材料**：`review_expert` 角色未授 `sztb:submission:query`，
 *   2026-09-30 起专家评分页改用 `/sztb/expert/material/{submissionId}`
 *   （见 api/sztb/expert/material.js：权限 sztb:expert:query，四图 + 能力表 + 佐证一次给全）。
 *
 * @param {number} submissionId 册子ID
 * @param {boolean} [silent] 置 true 时失败不弹全局提示，由调用方自行降级
 * @returns {Promise} data 为 SubmissionDetailVo（submission / industryMaps / posts / courseMaps / abilities / checkReport / params）
 */
export function openSubmissionDetail(submissionId, silent = false) {
  return request({
    url: '/sztb/fill/submission/detail/' + submissionId,
    method: 'get',
    headers: silent ? { silent: true } : {}
  })
}

/**
 * 提交前预检
 *
 * 全量跑硬校验 + 软提醒，**不落库、不改状态**。硬校验不过时整体不通过；软提醒只黄标不阻断。
 * 可对任意状态的册子调用——已锁定的册子也能回看「当时是否达标」。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise} data 为 FillCheckReportVo（passed / blocks / warns）
 */
export function checkSubmission(submissionId) {
  return request({
    url: '/sztb/fill/submission/check/' + submissionId,
    method: 'get'
  })
}

/**
 * 查询册子流转留痕（只读）
 *
 * 按操作时间升序返回：生成、提交、学院通过/驳回、解锁。驳回与解锁带理由与定位字段路径。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise} data 为 SubmissionLogVo 数组
 */
export function listSubmissionLog(submissionId) {
  return request({
    url: '/sztb/fill/submission/log/' + submissionId,
    method: 'get'
  })
}

/**
 * 打包四图一表（四图一表整包对外出口）
 *
 * ★ 行级收窄（后端 7571583 / 2026-09-28 补齐）：服务层先过 `visibleError` 复核归属再取整包 ——
 *   专业负责人限本专业、学院管理员限本院、教务处与校领导不受限（sys_user_ext 无绑定）；
 *   越权时返回失败响应 `{code:500, msg:'打包失败，无权查看其他专业的册子'}`。
 *   （订正：本注释原称「无行级收窄」，该说法已随 7571583 失效）
 * ★ 前端当前无调用方，业务页面取数走 /detail；本接口供快照联调与调试使用。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise} data 为 FillPackageVo
 */
export function packSubmission(submissionId) {
  return request({
    url: '/sztb/fill/submission/package/' + submissionId,
    method: 'get'
  })
}

/**
 * 渲染四图（甲方 2026-09-29 需求 · 填报完成后的只读输出）
 *
 * GET /sztb/fill/submission/chart/{submissionId} → R<ChartVo>，取 res.data：
 *   { submissionId, majorId, majorName,
 *     industry: ChartRowVo[]（一个**环节**一行，7 列：链/企业/岗位/任务/知识/技能/课程，
 *                             另有 literacyModules 素养列，样例图没有但后端单独给）,
 *     post:     ChartStageVo[]（一个**链段**一行，按 上游→中游→下游→未配置 排序）,
 *     enroll:   ImpTrendVo[]（P07 指标趋势，挂**专业**不挂册子）,
 *     employ:   ImpTrendVo[]（P08 指标趋势，refParamValue 是政策红线阈值，画警戒线别写死 60%）,
 *     hasUnstagedLinks: boolean（有环节没配链段时置 true，要提示去补分段而不是渲染空分组）,
 *     tips:     string[]（数据缺失类提示，**要展示给用户而不是当错误**） }
 *
 * ★ 两图同源：产业图/岗位图都来自本册子填报内容（同一份 assemble），数字天然自洽；
 *   招生/就业来自导入的 imp_row_data，同一个专业换批次看这两张图不变。
 * ★ 权限 sztb:submission:query（实测 102/103/104/107 有，100 校领导 / 105 系统管理员没有），
 *   行级收窄与 /detail 同一套
 *   —— 越权拉别专业册子的图会返回失败响应。
 * ★ 已锁定/已快照的册子照常可渲染。
 *
 * @param {number} submissionId 册子ID
 * @param {string} [type] 图类型，逗号分隔：industry / post / enroll / employ；不传返回四张全部
 * @param {boolean} [silent] 置 true 时失败不弹全局提示，由调用方自行降级
 * @returns {Promise} data 为 ChartVo
 */
export function getSubmissionChart(submissionId, type, silent = false) {
  return request({
    url: '/sztb/fill/submission/chart/' + submissionId,
    method: 'get',
    params: type ? { type } : {},
    headers: silent ? { silent: true } : {}
  })
}

/**
 * 按批次批量生成册子（T04-1）
 *
 * 取 eval_batch_major 中 in_scope_flag='1' 的专业逐条建 draft；**幂等**，
 * 已存在的 (batch_id, major_id) 直接跳过。仅专业负责人有该权限（sztb:submission:add）。
 *
 * @param {number} batchId 批次ID
 * @returns {Promise} data 为 SubmissionGenerateVo（新增数 / 跳过数 / 当前总数）
 */
export function generateSubmission(batchId) {
  return request({
    url: '/sztb/fill/submission/generate/' + batchId,
    method: 'post'
  })
}

/**
 * 提交册子（提交即锁 · BR-FILL-05）
 *
 * 先跑全量硬校验，不过即拒（且拒在写库之前）；过了才落 college_audit 并写留痕，内容随即只读。
 * ★ 提交 ≠ 学校审核通过：college_audit 是学院初审待办，要等 collegePass 才进入 locked。
 * ★ 返回值是软提醒清单；硬校验失败时返回失败响应（走全局错误提示）。
 * ★ 行级收窄（后端 7571583 / 2026-09-28 补齐）：服务层**先复核归属、再校验状态**，
 *   顺序刻意如此 —— 反了就能靠两种状态的报错文案差异，探出别人册子处于 draft 还是 locked。
 *   越权返回 `提交失败，无权查看其他专业的册子`。
 * ★ 仅专业负责人有该权限（sztb:submission:submit）。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise} data 为 FillCheckReportVo（warns 供提交成功后贴黄标）
 */
export function submitSubmission(submissionId) {
  return request({
    url: '/sztb/fill/submission/submit/' + submissionId,
    method: 'post'
  })
}

/**
 * 学院初审通过（college_audit → locked）
 *
 * ★ locked 是 B 线冻结快照的前置条件。只接受 college_audit 状态。
 * ★ 权限 sztb:submission:audit：教务处 / 学院管理员。
 *
 * @param {number} submissionId 册子ID
 * @returns {Promise}
 */
export function collegePassSubmission(submissionId) {
  return request({
    url: '/sztb/fill/submission/collegePass/' + submissionId,
    method: 'post'
  })
}

/**
 * 学院初审驳回（college_audit → rejected）
 *
 * ★ 驳回理由必填（BR-FILL-05）。
 * ★ 后端仍接受可选的 `fieldPath`（落 `eval_submission_log.field_path`），但**前端已不再传**
 *   （2026-10-29 去掉驳回弹窗里的「定位字段」输入框）：该字段从头到尾只做文字展示，
 *   没有任何滚动/高亮实现，留着入口会让人误以为能自动定位。
 * ★ 驳回后册子回到可编辑，专业负责人改完再提交即可。
 *
 * @param {Object} data 驳回参数（SubmissionCollegeReject）
 * @param {number} data.submissionId 册子ID
 * @param {string} data.reason 驳回理由（必填）
 * @returns {Promise}
 */
export function collegeRejectSubmission(data) {
  return request({
    url: '/sztb/fill/submission/collegeReject',
    method: 'post',
    data: data
  })
}

/**
 * 解锁册子（locked / rejected → draft）
 *
 * ★ **教务处动作，敏感**：理由必填并落留痕；解锁后册子重新可编辑，但已生成的 B 线快照
 *   不会随之失效（那要 B 线自己重算）→ 前端应二次确认。
 * ★ 仅教务处有该权限（sztb:submission:unlock）。
 *
 * @param {Object} data 解锁参数（SubmissionUnlock）
 * @param {number} data.submissionId 册子ID
 * @param {string} data.reason 解锁理由（必填）
 * @returns {Promise}
 */
export function unlockSubmission(data) {
  return request({
    url: '/sztb/fill/submission/unlock',
    method: 'post',
    data: data
  })
}
