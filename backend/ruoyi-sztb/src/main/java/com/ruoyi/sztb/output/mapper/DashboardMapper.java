package com.ruoyi.sztb.output.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 决策驾驶舱统计（模块 07 · T07-10）
 *
 * <p>出 7 项 KPI（在招专业 / 填报进度 / 行动任务 / 专家均分 / COI 锁定 / 清单版本）
 * + 三清单摘要 + 评审进度 + 当前批次状态。
 * 其中「红线预警专业数」「SLA 达成率」两张卡依赖尚未落地的 L1 红线与 SLA 链，
 * **无数据源、不实现**（由接口显式标注 {@code notInScope}）。
 *
 * <p><b>跨线只读纪律</b>：本 Mapper 会读 A 线表（`org_major` / `eval_submission` / `eval_batch` / `eval_school_year`），
 * **只 SELECT、绝不写**，也不为其建实体。
 *
 * <p><b>学年过滤</b>：学年是数据的**归属标签**（A 线模块 02「学年主时钟」，
 * {@code eval_school_year.is_current} 全局唯一为 1）。驾驶舱各接口支持可选 {@code yearId}：
 * 传则按学年收敛，不传则统计全库。
 *
 * <p>学年只是可选的收敛条件，**不是全站强制维度**：需求层面只要求
 * 「评审跨年度」「教务处新建学年任务」「新学年参考上一年度结果和决策单」，
 * 并没有要求「顶部学年切换器影响所有页面」。以下措辞与实现都按此把握。
 *
 * <p>各表的学年列口径并不统一，逐表说明：
 * <ul>
 *   <li>{@code eval_submission} → {@code year_id}（填报进度、评审进度统一由此收敛）</li>
 *   <li>{@code out_three_list} → {@code year_id}</li>
 *   <li>{@code decision_task} → {@code gen_year_id}（生成学年）；**续办任务还挂在
 *       {@code continue_year_id}**，故按年过滤必须写成二者取或，否则跨学年结转的任务会从当年视野消失</li>
 *   <li>{@code eval_review_assign} → 本表**无学年列**，经 {@code submission_id} 关联
 *       {@code eval_submission.year_id} 收敛</li>
 * </ul>
 *
 * <p><b>为什么 {@code org_major} 不参与学年过滤</b>：专业是主数据、长期存在，其
 * {@code major_status='active'} 与学年无对应关系；「在招专业数」表达的是当前专业盘子，
 * 按学年切会让口径失去意义（同一学年下该数与学年本身无关）。故 {@code countActiveMajors} 恒为全库口径。
 *
 * @author yly
 */
public interface DashboardMapper
{
    /**
     * 专家均分：已提交评分的 total_level 平均值（1~5 档位）
     *
     * <p>取 {@code eval_score.total_level}（五维按 weights.* 加权后的档位），**不是**裸小数分。
     * 只统计已提交（submit_time 非空）的评分，暂存未提交的不计入。
     * 无已评任务时返回 {@code null}（与 taskOnTimeRate 同一口径：分母为 0 不臆造值）。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @return 均分，或 null
     */
    @Select("<script>"
            + "SELECT AVG(sc.total_level) FROM eval_score sc"
            + "<if test='yearId != null'>"
            + " JOIN eval_review_assign ra ON ra.assign_id = sc.assign_id"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE sc.total_level IS NOT NULL AND sc.submit_time IS NOT NULL"
            + "</script>")
    BigDecimal avgExpertTotalLevel(@Param("yearId") Long yearId);

    /**
     * 清单版本号：取最近锁定清单的版本
     *
     * <p>「最近」按 reduced 优先级：优先已锁定（locked）的清单，再按锁定时间倒序、生成时间倒序。
     * 驾驶舱顶部展示的就是当前生效的报送版本。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @return 版本号，或 null（无已锁定清单）
     */
    @Select("<script>"
            + "SELECT list_version FROM out_three_list"
            + "<where>"
            + "<if test='yearId != null'> AND year_id = #{yearId}</if>"
            + " AND list_version IS NOT NULL"
            + "</where>"
            + " ORDER BY (list_status = 'locked') DESC, locked_at DESC, generated_at DESC, list_id DESC"
            + " LIMIT 1"
            + "</script>")
    String selectLatestListVersion(@Param("yearId") Long yearId);

    /**
     * 在招专业数（A 线 org_major：在招且未逻辑删除）。**不随学年过滤**，口径见类注释。 */
    @Select("SELECT COUNT(*) FROM org_major WHERE major_status = 'active' AND del_flag = '0'")
    int countActiveMajors();

    /**
     * 提报册总数（填报进度的分母）
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_submission"
            + "<where><if test='yearId != null'> AND year_id = #{yearId}</if></where>"
            + "</script>")
    int countSubmissions(@Param("yearId") Long yearId);

    /**
     * 已提交及之后状态的提报册数（填报进度的分子）
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_submission WHERE status IN ('submitted', 'college_audit', 'locked', 'snapshot')"
            + "<if test='yearId != null'> AND year_id = #{yearId}</if>"
            + "</script>")
    int countSubmissionsSubmitted(@Param("yearId") Long yearId);

    /**
     * 行动任务总数
     *
     * <p>按年过滤用「生成学年 或 续办学年」：续办任务的 gen_year_id 停在其首次生成年，
     * 只看 gen_year_id 会让结转任务从当年视野消失（跨学年双属性）。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM decision_task"
            + "<where><if test='yearId != null'> AND (gen_year_id = #{yearId} OR continue_year_id = #{yearId})</if></where>"
            + "</script>")
    int countTasks(@Param("yearId") Long yearId);

    /**
     * 行动任务：进行中
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM decision_task WHERE task_status = 'in_progress'"
            + "<if test='yearId != null'> AND (gen_year_id = #{yearId} OR continue_year_id = #{yearId})</if>"
            + "</script>")
    int countTasksInProgress(@Param("yearId") Long yearId);

    /**
     * 行动任务：已到期总数（按期完成率的分母；分母为 0 时接口返回 null 而非 0%）
     *
     * <p><b>与「按期完成」「逾期」互补</b>：本项 = {@link #countTasksOnTime}（分子）
     * + {@link #countTasksOverdue}（逾期）。三者必须同一套判据，否则大屏会出现
     * 「完成率 3/6、逾期 4 条」这类对不上账的组合。
     *
     * <p><b>判据统一为 {@code task_status}（2026-10-13）</b>：完成 = {@code IN ('done','closed')}，
     * 逾期 = {@code NOT IN ('done','closed','cancelled')}。与行动任务列表的状态筛选同源
     * （{@code DecisionTaskServiceImpl#selectList} 的 overdue 派生条件）。
     *
     * <p><b>已取消（{@code cancelled}）整条退出统计</b>：任务作废后既不该算「按期完成」、
     * 也不该算「逾期」——它已收尾、不再跟踪。排除它三者才闭合：
     * {@code IN (done,closed)} ＋ {@code NOT IN (done,closed,cancelled)} = {@code != cancelled} = 本项。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM decision_task WHERE due_at IS NOT NULL AND due_at &lt; NOW() "
            + "AND task_status != 'cancelled'"
            + "<if test='yearId != null'> AND (gen_year_id = #{yearId} OR continue_year_id = #{yearId})</if>"
            + "</script>")
    int countTasksDue(@Param("yearId") Long yearId);

    /**
     * 行动任务：已到期且已完成（按期完成率的分子）
     *
     * <p>判据是 {@code task_status IN ('done','closed')}：已归档（{@code closed}）也算完成 ——
     * 归档的前提就是这条任务收尾了。与 {@link #countTasksDue}（分母）、
     * {@link #countTasksOverdue}（逾期）互补，详见分母方法的说明。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM decision_task WHERE due_at IS NOT NULL AND due_at &lt; NOW() "
            + "AND task_status IN ('done', 'closed')"
            + "<if test='yearId != null'> AND (gen_year_id = #{yearId} OR continue_year_id = #{yearId})</if>"
            + "</script>")
    int countTasksOnTime(@Param("yearId") Long yearId);

    /**
     * 行动任务：已到期但未完成（逾期）
     *
     * <p>判据与分母 / 分子同源（{@code task_status}），且与<b>行动任务列表的状态筛选完全一致</b>
     * （{@code DecisionTaskServiceImpl#selectList} 的 overdue 派生条件，2026-10-13 对齐）——
     * 否则用户在大屏看到「逾期 N 条」，回列表按「逾期」筛却筛出另一个数。
     *
     * <p>{@code cancelled} 也要排除：已取消的任务不算逾期（已收尾、不再跟踪），
     * 见分母方法的闭合说明。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM decision_task WHERE due_at IS NOT NULL AND due_at &lt; NOW() "
            + "AND task_status NOT IN ('done', 'closed', 'cancelled')"
            + "<if test='yearId != null'> AND (gen_year_id = #{yearId} OR continue_year_id = #{yearId})</if>"
            + "</script>")
    int countTasksOverdue(@Param("yearId") Long yearId);

    /**
     * 三清单摘要（清单头，按学年倒序 + 清单ID排序）
     *
     * <p>加了学年维度后必须排序：不加 year_id 的排序时，多个学年的同类型清单会在页面上
     * 混作一团，前端无从分辨哪张属于哪一年。
     *
     * @param yearId 学年ID，可空；为空时返回全部学年的清单（仍按学年倒序，保证可读）
     */
    @Select("<script>"
            + "SELECT list_type AS listType, list_status AS listStatus, item_count AS itemCount, "
            + "list_version AS listVersion FROM out_three_list"
            + "<where><if test='yearId != null'> AND year_id = #{yearId}</if></where>"
            + " ORDER BY year_id DESC, list_id"
            + "</script>")
    List<Map<String, Object>> selectListSummaries(@Param("yearId") Long yearId);

    /**
     * 评审任务总数
     *
     * <p>本表无学年列，经 submission_id 关联 eval_submission 收敛。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + "</script>")
    int countAssigns(@Param("yearId") Long yearId);

    /**
     * 评审任务：已提交
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE ra.assign_status = 'submitted'"
            + "</script>")
    int countAssignsSubmitted(@Param("yearId") Long yearId);

    /**
     * 驾驶舱 KPI 卡·COI 锁定任务数（coi_status=hit，需教务处重新分配）
     *
     * <p>与 {@link #countAssignsCoiHit} 同一条口径，单独命名是因为两个消费方语义侧重不同：
     * 评审进度摘要用 {@code coiHit}，KPI 卡用 {@code coiLocked}。
     * ⚠️ 卡名沿用设计稿「COI 锁定」，但口径实为 COI 命中判定数（含已提交任务的命中），
     * 任务级锁定请用 {@link #countAssignsCoiLocked}。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE ra.coi_status = 'hit'"
            + "</script>")
    int countCoiLocked(@Param("yearId") Long yearId);

    /**
     * 评审任务：COI 命中（四项判定任一为是，coi_status=hit）
     *
     * <p>注意：命中≠锁定——已提交评分的任务同样可能命中（现网即有），
     * 任务级锁定数见 {@link #countAssignsCoiLocked}。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE ra.coi_status = 'hit'"
            + "</script>")
    int countAssignsCoiHit(@Param("yearId") Long yearId);
    /**
     * 评审任务：**冲突锁定**（{@code assign_status='coi_locked'}）
     *
     * <p>⚠️ 与 {@link #countAssignsCoiHit}（{@code coi_status='hit'}）**不是一回事**，别互相替代：
     * <ul>
     *   <li>本项是**任务被实际锁定**——等待教务处重派/豁免，不能评分；</li>
     *   <li>{@code coi_status='hit'} 是 **COI 判定结果**——命中只改状态不改任务状态，
     *       命中的已提交任务也不算锁定。</li>
     * </ul>
     * 锁定有两个写入源（见 {@code EvalCoiSurveyServiceImpl#submitSurvey} 与
     * {@code EvalConflictLogServiceImpl}）：① 专家问卷 {@code declare_avoid=1}（此时四项可能全否，
     * 即锁定但未 hit）；② 管理端冲突日志确认（必伴随 hit）。二者由
     * {@link #countAssignsCoiLockedAvoid} 与本项的差值区分。
     * 用于驾驶舱「评审任务进度分布」的 blocked 进度条。
     *
     * <p>本表无学年列，经 submission_id 关联 eval_submission 收敛。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @return 冲突锁定的任务数
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE ra.assign_status = 'coi_locked'"
            + "</script>")
    int countAssignsCoiLocked(@Param("yearId") Long yearId);

    /**
     * 评审任务：**主动回避导致的锁定**（{@code assign_status='coi_locked'} 且关联问卷
     * {@code declare_avoid='1'} 已提交）
     *
     * <p>锁定的两个来源之一：专家在 COI 问卷中主动勾选申报回避。与另一来源
     * （管理端冲突日志确认，见 {@code EvalConflictLogServiceImpl}）共用同一个锁定状态，
     * 库里无来源字段，故用 EXISTS 子查询以「该任务存在已提交的回避申报问卷」判定。
     * <b>冲突确认锁定数 = {@link #countAssignsCoiLocked} - 本项</b>（Service 层做减法，
     * 四段互斥可加和：scored + pending + 本项的补集 + 本项 = total）。
     *
     * <p>一个任务可能存在多份问卷（重派后重填），任一份申报回避即视为回避源。
     *
     * <p>本表无学年列，经 submission_id 关联 eval_submission 收敛。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @return 主动回避导致的锁定任务数
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE ra.assign_status = 'coi_locked'"
            + " AND EXISTS (SELECT 1 FROM eval_coi_survey cv"
            + "   WHERE cv.assign_id = ra.assign_id"
            + "   AND cv.declare_avoid = '1' AND cv.submit_time IS NOT NULL)"
            + "</script>")
    int countAssignsCoiLockedAvoid(@Param("yearId") Long yearId);

    /**
     * 评审任务：COI 无冲突（可正常评分）
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE ra.coi_status = 'cleared'"
            + "</script>")
    int countAssignsCoiCleared(@Param("yearId") Long yearId);

    /**
     * 评审任务：COI 未申报
     *
     * @param yearId 学年ID，可空；为空时不限学年
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_review_assign ra"
            + "<if test='yearId != null'>"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE ra.coi_status = 'unfilled'"
            + "</script>")
    int countAssignsCoiUnfilled(@Param("yearId") Long yearId);

    /**
     * 评审任务：专家**主动申报回避**数（问卷 declare_avoid=1 且已提交）
     *
     * <p>与 {@link #countAssignsCoiHit} 是两个独立维度，**不是包含关系**：
     * <ul>
     *   <li>{@code coi_status='hit'} 是「四项命中判定」——问卷四项（本校毕业/合作企业任职/近三年横向课题/师生关系）任一为是；</li>
     *   <li>本项是「专家主动勾选申请回避」（{@code eval_coi_survey.declare_avoid='1'}）——
     *       四项全否但自认另有关系时也会申报，反之四项报是却未勾选主动回避也存在。</li>
     * </ul>
     * 代码事实：提交问卷时 {@code declare_avoid=1} 会把任务置为 {@code assign_status='coi_locked'}，
     * 而 {@code hit_flag=1} 才改 {@code coi_status}（见 EvalCoiSurveyServiceImpl#submitSurvey）。
     * 故两者必须分别统计，前端才能画出两条互不重叠的进度条。
     *
     * <p>只统计**已提交**的问卷：草稿态的申报尚未生效，不该计入大屏。
     * 本表无学年列，经 assign → submission 收敛。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @return 主动申报回避的问卷数
     */
    @Select("<script>"
            + "SELECT COUNT(*) FROM eval_coi_survey cv"
            + "<if test='yearId != null'>"
            + " JOIN eval_review_assign ra ON ra.assign_id = cv.assign_id"
            + " JOIN eval_submission s ON s.submission_id = ra.submission_id AND s.year_id = #{yearId}"
            + "</if>"
            + " WHERE cv.declare_avoid = '1' AND cv.submit_time IS NOT NULL"
            + "</script>")
    int countCoiAvoid(@Param("yearId") Long yearId);

    /**
     * 当前批次状态（A 线模块 02 {@code eval_batch}，**只读**）
     *
     * <p><b>「当前」的判定口径</b>（本方法自行定义，A 线暂无同名语义接口）：
     * <ol>
     *   <li>先排除已归档批次（{@code stage='archived'}）——归档即本期流程走完，不再是「当前」；</li>
     *   <li>若有 {@code is_current=1} 的学年，该学年的批次优先；</li>
     *   <li>同优先级内取 {@code batch_id} 最大者（最近创建的一个）。</li>
     * </ol>
     * 传 {@code yearId} 时第 2 条失效（已锁定该学年），仅在第 3 条内比较。
     *
     * <p><b>剩余天数口径</b>：距 {@code fill_deadline}（填报截止）的自然日差，
     * 由 SQL 的 {@code DATEDIFF} 直接算出（**以数据库时区为准**，理由见
     * {@code DashboardServiceImpl#selectCurrentBatch}）。未填填报截止时为 {@code null}，
     * 已过期为负数——**不臆造 0**。
     *
     * <p>⚠️ 这是「**计划**填报截止」，不是系统实际关门时刻：所有真实的填报闸门都是
     * **按阶段**判的（{@code stage='filling'}），与 {@code fill_deadline} 无关。
     * 操作人手拨阶段晚了时，本列的数字会与实际能否提交短暂不一致，属预期。
     *
     * <p>返回不超过 1 行；**无候选批次时返回 {@code null}**，由 Service 下发空值而不臆造。
     *
     * @param yearId 学年ID，可空；为空时优先取当前学年的批次
     * @return 批次行（列别名为 camelCase），或 null
     */
    @Select("<script>"
            + "SELECT b.batch_id AS batchId, b.batch_code AS batchCode, b.batch_name AS batchName, "
            + "b.year_id AS yearId, b.stage AS stage, b.stage_entered_at AS stageEnteredAt, "
            + "b.fill_deadline AS fillDeadline, b.planned_lock_at AS plannedLockAt, "
            + "DATEDIFF(b.fill_deadline, CURDATE()) AS remainDays "
            + "FROM eval_batch b "
            + "WHERE b.stage != 'archived'"
            + "<if test='yearId != null'> AND b.year_id = #{yearId}</if>"
            + " ORDER BY (b.year_id = (SELECT y.year_id FROM eval_school_year y WHERE y.is_current = '1' LIMIT 1)) DESC, "
            + "b.batch_id DESC LIMIT 1"
            + "</script>")
    Map<String, Object> selectCurrentBatch(@Param("yearId") Long yearId);

    // ==================================================================================
    // 下钻明细（2026-10-25 新增，模块 07 下钻 T07-11）
    //
    // 统一的约束：**每条明细 SQL 的 FROM / JOIN / WHERE 与它对应的 count 方法逐字一致**，
    // 只换 SELECT 的列。这不是洁癖 —— 甲方会拿「卡片写 11、点进去几行」来验收，
    // 一旦两处条件走偏（比如一个用 INNER JOIN 一个用 LEFT JOIN、一个算 archived 一个不算），
    // 对不上账就要重新排查一遍。改动任一条 count 时，务必同步改这里。
    //
    // 为什么明细要按 yearId 而不是 batchId：驾驶舱是学年口径，业务台账页是批次口径，
    // 自 2026-10-25 放开「同学年多批次并行」后两者不再等价（见 EvalBatchServiceImpl
    // 的 batch.parallelEnabled 参数）。拿 yearId 去查批次列表必然对不上账，
    // 故下钻明细只能由驾驶舱自己出。
    // ==================================================================================

    /**
     * 下钻：在招专业明细
     *
     * <p>与 {@link #countActiveMajors()} 同源（{@code major_status='active' AND del_flag='0'}），
     * 且**同样不随学年过滤** —— 专业是主数据，与学年无对应关系，见类注释。
     */
    @Select("SELECT m.major_id AS majorId, m.major_code AS majorCode, m.major_name AS majorName, "
            + "m.college_id AS collegeId, c.college_name AS collegeName, "
            + "m.major_status AS majorStatus, m.degree_type AS degreeType, "
            + "m.setup_year AS setupYear, m.eval_flag AS evalFlag "
            + "FROM org_major m LEFT JOIN org_college c ON c.college_id = m.college_id "
            + "WHERE m.major_status = 'active' AND m.del_flag = '0' "
            + "ORDER BY m.sort_no, m.major_id")
    List<Map<String, Object>> selectDrilldownMajors();

    /**
     * 下钻：提报册明细（填报进度）
     *
     * <p>与 {@link #countSubmissions}（分母）和 {@link #countSubmissionsSubmitted}（分子）同源：
     * <ul>
     *   <li>{@code pendingOnly=false} —— 全部册子（分母口径）；</li>
     *   <li>{@code pendingOnly=true} —— 只出「未提交」的（分母减分子），即卡片上
     *       「未填报 N 份」点进去该看到的那 N 行。</li>
     * </ul>
     * 「已提交」的判据严格复用分子的 {@code IN ('submitted','college_audit','locked','snapshot')}，
     * 取反得未提交，两处不能各写一套。
     *
     * @param yearId      学年ID，可空；为空时不限学年
     * @param pendingOnly 是否只取未提交的册子
     */
    @Select("<script>"
            + "SELECT s.submission_id AS submissionId, s.submission_code AS submissionCode, "
            + "s.major_id AS majorId, m.major_name AS majorName, "
            + "s.college_id AS collegeId, c.college_name AS collegeName, "
            + "b.batch_name AS batchName, s.status AS status, s.help_flag AS helpFlag, "
            + "s.submit_time AS submitTime, s.elapsed_minutes AS elapsedMinutes "
            + "FROM eval_submission s "
            + "LEFT JOIN org_major m ON m.major_id = s.major_id "
            + "LEFT JOIN org_college c ON c.college_id = s.college_id "
            + "LEFT JOIN eval_batch b ON b.batch_id = s.batch_id "
            + "WHERE 1 = 1"
            + "<if test='yearId != null'> AND s.year_id = #{yearId}</if>"
            + "<if test='pendingOnly'> AND s.status NOT IN ('submitted', 'college_audit', 'locked', 'snapshot')</if>"
            + " ORDER BY c.college_name, m.major_name, s.submission_id"
            + "</script>")
    List<Map<String, Object>> selectDrilldownSubmissions(@Param("yearId") Long yearId,
            @Param("pendingOnly") boolean pendingOnly);

    /**
     * 下钻：专家评分明细（专家均分卡）
     *
     * <p>与 {@link #avgExpertTotalLevel} 同源：{@code total_level IS NOT NULL AND submit_time IS NOT NULL}
     * —— 均分只由「已提交且有总分」的评分算出，明细也不能多出草稿态的行，
     * 否则用户自己一平均会发现对不上卡片。
     *
     * <p>学院从专业主数据取（{@code eval_score} 本身没有 college_id）。
     */
    @Select("<script>"
            + "SELECT sc.score_id AS scoreId, sc.major_id AS majorId, m.major_name AS majorName, "
            + "c.college_name AS collegeName, sc.expert_id AS expertId, e.expert_name AS expertName, "
            + "sc.total_level AS totalLevel, sc.overall_judge AS overallJudge, "
            + "sc.score_status AS scoreStatus, sc.submit_time AS submitTime "
            + "FROM eval_score sc "
            + "LEFT JOIN eval_review_assign ra ON ra.assign_id = sc.assign_id "
            + "LEFT JOIN eval_submission s ON s.submission_id = ra.submission_id "
            + "LEFT JOIN org_major m ON m.major_id = sc.major_id "
            + "LEFT JOIN org_college c ON c.college_id = m.college_id "
            + "LEFT JOIN eval_expert e ON e.expert_id = sc.expert_id "
            + "WHERE sc.total_level IS NOT NULL AND sc.submit_time IS NOT NULL"
            + "<if test='yearId != null'> AND s.year_id = #{yearId}</if>"
            + " ORDER BY c.college_name, m.major_name, sc.score_id"
            + "</script>")
    List<Map<String, Object>> selectDrilldownScores(@Param("yearId") Long yearId);

    /**
     * 下钻：评审任务明细（评审进度环 + COI 锁定卡共用）
     *
     * <p><b>filter 与 count 方法的对应关系</b>（改一处必须同步另一处）：
     * <table border="1">
     *   <caption>filter 与计数口径对照</caption>
     *   <tr><th>filter</th><th>对应 count</th><th>判据</th></tr>
     *   <tr><td>scored</td><td>{@link #countAssignsSubmitted}</td><td>{@code assign_status='submitted'}</td></tr>
     *   <tr><td>pending</td><td>pending = total - scored - blocked</td>
     *       <td>{@code assign_status NOT IN ('submitted','coi_locked')}</td></tr>
     *   <tr><td>blocked</td><td>blocked - avoid</td>
     *       <td>{@code assign_status='coi_locked'} 且**无**已提交的回避问卷</td></tr>
     *   <tr><td>avoid</td><td>{@link #countAssignsCoiLockedAvoid}</td>
     *       <td>{@code assign_status='coi_locked'} 且**有**已提交的回避问卷</td></tr>
     *   <tr><td>coiHit</td><td>{@link #countCoiLocked} / {@link #countAssignsCoiHit}</td>
     *       <td>{@code coi_status='hit'}（判定命中，含已提交任务）</td></tr>
     * </table>
     *
     * <p>{@code scored} / {@code pending} / {@code blocked} / {@code avoid} 四段互斥、
     * 加和恒等于 total —— 与 {@code ReviewProgressVo} 的四段闭合关系严格一致。
     * ⚠️ 不要用 {@code pending = 除 submitted 外全部}：那样会把 coi_locked 也算进待评，
     * 而卡片明确把锁定剔除在待评之外（锁定任务既不能评、也不该催办）。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @param filter 分段标识，见上表；传 null 或空则返回全部任务
     */
    @Select("<script>"
            + "SELECT ra.assign_id AS assignId, ra.assign_code AS assignCode, ra.round_no AS roundNo, "
            + "ra.major_id AS majorId, m.major_name AS majorName, "
            + "ra.college_id AS collegeId, c.college_name AS collegeName, "
            + "ra.expert_id AS expertId, e.expert_name AS expertName, "
            + "ra.assign_status AS assignStatus, ra.coi_status AS coiStatus, "
            + "ra.deadline_at AS deadlineAt, ra.submit_time AS submitTime "
            + "FROM eval_review_assign ra "
            + "LEFT JOIN eval_submission s ON s.submission_id = ra.submission_id "
            + "LEFT JOIN org_major m ON m.major_id = ra.major_id "
            + "LEFT JOIN org_college c ON c.college_id = ra.college_id "
            + "LEFT JOIN eval_expert e ON e.expert_id = ra.expert_id "
            + "WHERE 1 = 1"
            + "<if test='yearId != null'> AND s.year_id = #{yearId}</if>"
            + "<choose>"
            + "<when test=\"filter == 'scored'\"> AND ra.assign_status = 'submitted'</when>"
            + "<when test=\"filter == 'pending'\">"
            + " AND ra.assign_status NOT IN ('submitted', 'coi_locked')</when>"
            + "<when test=\"filter == 'blocked'\">"
            + " AND ra.assign_status = 'coi_locked'"
            + " AND NOT EXISTS (SELECT 1 FROM eval_coi_survey cv WHERE cv.assign_id = ra.assign_id"
            + "   AND cv.declare_avoid = '1' AND cv.submit_time IS NOT NULL)</when>"
            + "<when test=\"filter == 'avoid'\">"
            + " AND ra.assign_status = 'coi_locked'"
            + " AND EXISTS (SELECT 1 FROM eval_coi_survey cv WHERE cv.assign_id = ra.assign_id"
            + "   AND cv.declare_avoid = '1' AND cv.submit_time IS NOT NULL)</when>"
            + "<when test=\"filter == 'coiHit'\"> AND ra.coi_status = 'hit'</when>"
            + "</choose>"
            + " ORDER BY c.college_name, m.major_name, ra.assign_id"
            + "</script>")
    List<Map<String, Object>> selectDrilldownAssigns(@Param("yearId") Long yearId,
            @Param("filter") String filter);

    /**
     * 下钻：行动任务明细
     *
     * <p>与 {@link #countTasks} 同源：按年过滤用「生成学年 或 续办学年」（续办任务的
     * gen_year_id 停在其首次生成年，只看它会漏）。{@code overdueFlag} 的派生条件
     * 与 {@link #countTasksOverdue} 逐字一致（{@code cancelled} 不算逾期）。
     */
    @Select("<script>"
            + "SELECT t.task_id AS taskId, t.task_code AS taskCode, t.title AS title, "
            + "t.task_category AS taskCategory, t.task_status AS taskStatus, "
            + "t.owner_type AS ownerType, t.due_at AS dueAt, t.progress AS progress, "
            + "t.finish_time AS finishTime, t.major_id AS majorId, m.major_name AS majorName, "
            + "t.college_id AS collegeId, c.college_name AS collegeName, "
            + "CASE WHEN t.due_at IS NOT NULL AND t.due_at &lt; NOW() "
            + "  AND t.task_status NOT IN ('done', 'closed', 'cancelled') THEN 1 ELSE 0 END AS overdueFlag "
            + "FROM decision_task t "
            + "LEFT JOIN org_major m ON m.major_id = t.major_id "
            + "LEFT JOIN org_college c ON c.college_id = t.college_id "
            + "<where><if test='yearId != null'>"
            + " AND (t.gen_year_id = #{yearId} OR t.continue_year_id = #{yearId})"
            + "</if></where>"
            + " ORDER BY t.task_id"
            + "</script>")
    List<Map<String, Object>> selectDrilldownTasks(@Param("yearId") Long yearId);
}
