import request from '@/utils/request'

/**
 * 决策驾驶舱（模块 07 · T07-10 · BR-DQ-04）
 *
 * 只读统计，供校领导 / 教务处看数据大屏。数据源跨 A 线（专业 / 提报册）与 B 线（评审 / 清单 / 任务）。
 *
 * 分页信封：驾驶舱三个接口均为**聚合对象**（不是分页列表），响应体是
 * `{code, msg, data: <Vo>}` —— 取 `res.data`。**不要按 `res.data.rows` 解析。**
 *
 * 2026-09-19 起三个接口都支持按学年过滤（可选 `yearId`）：
 * - 不传 → 取「当前学年」（`eval_school_year.is_current=1`）；
 * - 传 → 按指定学年统计；
 * - ⚠ 「在招专业数」是**专业主数据口径**，不随学年变化（专业表无学年维度）。
 */

/**
 * 决策驾驶舱 · KPI 卡
 *
 * 「红线预警专业数」「SLA 达成率」依赖 1.0 已砍功能、无数据源，
 * 由返回体 `notInScope` 显式标注；无已到期任务时 `taskOnTimeRate` 返回 null，
 * 不臆造 0% 或 100%。
 *
 * @param {Object} [query] 查询参数
 * @param {number} [query.yearId] 学年ID（可选；不传取当前学年）
 * @returns {Promise} data 为 DashboardKpiVo：
 *   activeMajorCount 在招专业数（专业主数据口径，不随学年变化）；
 *   fillSubmitted / fillTotal / fillRate 填报进度（fillRate 0~1；分母为 0 时 null）；
 *   expertAvg 专家均分（已提交评分 total_level 算术平均，1~5 档；**无已评任务时为 null**）；
 *   coiLocked COI 锁定任务数（coi_status=hit，需教务处重新分配）；
 *   listVersion 清单版本号（取最近锁定清单的版本；无已锁定清单时为 null）；
 *   taskTotal / taskInProgress / taskDue / taskOnTime / taskOverdue / taskOnTimeRate 行动任务概览；
 *   notInScope 1.0 不做的卡片（redLineWarnCount 红线预警数 / slaRate SLA 达成率）
 *
 * ⚠ 本接口**不含批次状态字段**（无 batchName / stage / remainDay / 批次阶段进度）。
 *   驾驶舱「当前批次状态」卡目前用 fillRate 临时充当进度条，属**过渡方案**；
 *   待后端在 kpis 里补出批次字段后，改接真实字段并去掉该借用。
 */
export function getDashboardKpis(query) {
  return request({
    url: '/sztb/dashboard/kpis',
    method: 'get',
    params: query,
    yearScope: true
  })
}

/**
 * 决策驾驶舱 · 三清单摘要
 *
 * 三张清单的类型 / 状态 / 条目数 / 版本号。
 *
 * @param {Object} [query] 查询参数
 * @param {number} [query.yearId] 学年ID（可选；不传取当前学年）
 * @returns {Promise} data 为数组（ListSummaryVo[]）：
 *   listType 清单类型 dict:eval_list_type（key_build 重点强化 / upgrade 升级培育 / restrict 限制撤销）；
 *   listStatus 清单状态 dict:eval_list_status；itemCount 条目数；listVersion 清单版本号
 */
export function listDashboardSummaries(query) {
  return request({
    url: '/sztb/dashboard/list-summaries',
    method: 'get',
    params: query,
    yearScope: true
  })
}

/**
 * 决策驾驶舱 · 评审进度摘要
 *
 * 评审任务总数 / 已评 / 未评 + COI 三态分布 + 主动申报回避数。
 *
 * ⚠ 口径（画进度环时务必照此）：
 * - `total` = **全部** `eval_review_assign` 行数；
 * - `pending = max(total - scored, 0)` —— **已包含 COI 锁定的任务**；
 * - `coiHit / coiCleared / coiUnfilled` 是按 `coi_status` 对**同一批记录**的独立分类
 *   （三者合计 = total），**不能塞进同一个进度环**（会重复计数），单列 chip 展示即可。
 * - ★ `coiAvoid`（主动回避）与 `coiHit`（四项命中判定）是**两个独立维度、互不包含**：
 *   `coiHit` 由问卷四项任一为是推导，`coiAvoid` 由专家主动勾选 `declare_avoid=1` 而来；
 *   存在「四点全否但自认有其他关系」而主动申报的情形，也存在「命中但未勾选回避」的情形。
 *   **不要相加、也不要相互替代**（2026-09-21 后端在 VO 注释中明确）。
 *
 * @param {Object} [query] 查询参数
 * @param {number} [query.yearId] 学年ID（可选；不传取当前学年）
 * @returns {Promise} data 为 ReviewProgressVo：
 *   total 评审任务总数；scored 已提交评分数；pending 未提交数（含 COI 锁定）；
 *   coiHit COI 命中（四项命中判定）/ coiCleared COI 无冲突 / coiUnfilled COI 未申报；
 *   coiAvoid 专家主动申报回避数（与 coiHit 独立）；
 *   ratio 已评占比（0~1；**分母为 0 时后端返回 null**，前端显示「—」）
 */
export function getDashboardReviewProgress(query) {
  return request({
    url: '/sztb/dashboard/review-progress-summary',
    method: 'get',
    params: query,
    yearScope: true
  })
}

/**
 * 决策驾驶舱 · 当前批次状态
 *
 * 支撑「当前批次状态」卡（批次名 + 阶段步进条 + 阶段进度 + 剩余天数）。
 * 数据取自 A 线 `eval_batch`，**只读**。
 *
 * ⚠ 三个易错点：
 * 1. **不要拿 `kpis.fillRate` 代替进度**：`stageProgress` 是「流程走到第几步」
 *    （= (stageIndex-1)/stageTotal），`fillRate` 是「册子交了几成」，语义无关。
 * 2. `stage` 只下发**字典值**（`eval_batch_stage`），中文名前端自己查字典。
 * 3. 「当前」批次 = 非归档批次中优先 `is_current` 学年、再取最近创建的一个；
 *    **无候选批次时返回 `batchId` 为 null 的空对象**（不臆造批次），前端需判空。
 * 4. `remainDays` **以 `fillDeadline`（计划填报截止）为基准** —— 2026-09-30 后端改了基准
 *    （提交 e31d735），原基准 `plannedLockAt` 已降级为**纯展示字段**，别再拿它算剩余天数。
 *    未设计划填报截止时为 null；已过期为**负数**，前端自行决定是否展示为「已逾期 n 天」。
 *    ★ 这是「计划」截止日，**真实闸门仍按 `stage === 'filling'` 判定** ——
 *      教务处手拨阶段时，数字与阶段会短暂不一致，属预期而非 bug。
 *
 * @param {Object} [query] 查询参数
 * @param {number} [query.yearId] 学年ID（可选；不传优先当前学年）
 * @returns {Promise} data 为 CurrentBatchVo：
 *   batchId 批次ID（**为空即无当前批次**）；batchCode 批次号（如 B-2026-2027）；
 *   batchName 批次规范名（如「2026-2027 学年·年度评审批次」，BR-ACAD-02）；yearId 学年ID；
 *   stage 当前阶段 dict:eval_batch_stage；stageIndex 阶段序位（1~7）；
 *   stageTotal 阶段总数（恒为 7）；stageProgress 阶段进度（0~1，保留 2 位）；
 *   stageEnteredAt 进入当前阶段时间；
 *   plannedLockAt 计划清单锁定时间（**仅展示，不再参与剩余天数计算**）；
 *   fillDeadline 计划填报截止时间（**remainDays 的基准**）；
 *   remainDays 剩余天数（距 fillDeadline 的自然日差；null 表示未设填报截止；负数表示已逾期）
 */
export function getDashboardCurrentBatch(query) {
  return request({
    url: '/sztb/dashboard/current-batch',
    method: 'get',
    params: query,
    yearScope: true
  })
}
