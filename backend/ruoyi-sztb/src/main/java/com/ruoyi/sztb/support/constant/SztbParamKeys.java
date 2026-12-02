package com.ruoyi.sztb.support.constant;

/**
 * 08 支撑模块参数键常量（对应 eval_param_def.param_key）
 *
 * 约定：阈值、权重、时限、白名单一律走参数表，不允许在代码里硬编码。
 *
 * @author yly
 */
public class SztbParamKeys
{
    /** 附件单件大小上限（MB） */
    public static final String FILE_MAX_SIZE_MB = "file.maxSizeMb";

    /** 允许的附件扩展名（逗号分隔） */
    public static final String FILE_ALLOW_EXT = "file.allowExt";

    /** 文件名前缀强制开关（1 强制） */
    public static final String FILE_NAME_PREFIX_REQUIRED = "file.namePrefixRequired";

    /** 字典类型：附件业务前缀 */
    public static final String DICT_FILE_PREFIX = SztbDictTypes.FILE_PREFIX;

    /** 字典类型：附件业务类型 */
    public static final String DICT_FILE_BIZ_TYPE = SztbDictTypes.FILE_BIZ_TYPE;

    /** 字典类型：参数组 */
    public static final String DICT_PARAM_GROUP = SztbDictTypes.PARAM_GROUP;

    /** 字典类型：参数值类型 */
    public static final String DICT_PARAM_VALUE_TYPE = SztbDictTypes.PARAM_VALUE_TYPE;

    /** 快照定格日（月-日，模块 06 冻结用） */
    public static final String SNAPSHOT_DATE = "snapshot.date";

    /** 快照自动定格开关（模块 06） */
    public static final String SNAPSHOT_AUTO_FREEZE_ENABLED = "snapshot.autoFreezeEnabled";

    /** 专家评语最小字数（模块 05 评分） */
    public static final String SCORE_COMMENT_MIN_LENGTH = "score.commentMinLength";

    /** 自评与校评档位差提醒阈值（模块 07 差异说明任务用） */
    public static final String SCORE_DIM_GAP_WARN = "score.dimGapWarn";

    /**
     * 导入跨表一致校验的容差（模块 03 数据导入，BR-DQ-02 的 cross_table 规则）
     *
     * 单位「百分点」：招生三件套 completeRate 与 actualCount/planCount 的差额
     * 在容差内即视为一致。默认 1。库中无该参数行时回退默认值，不影响导入。
     */
    public static final String IMP_CROSS_TABLE_TOLERANCE = "imp.crossTableTolerance";

    /**
     * 环比突变提醒阈值（模块 03 数据导入，BR-DQ-02 六类校验之六，单位「%」）
     *
     * 本期值与上一数据年份的值变动超过它，就往差异报告里记一条提醒
     * （只提醒、不拦人，行照常入库）。需求原文为 15%。库中无该参数行时回退默认值。
     */
    public static final String IMP_MUTATION_THRESHOLD = "imp.mutationThreshold";

    /**
     * 脏数据工单的整改时限（单位「工作日」，BR-DQ-03「有时限」）
     *
     * 派单时按它算出 dq_ticket.sla_due_at（跳过周六周日）。
     * 库中暂无该参数行，代码回退默认值 5；要改时限在参数管理里加一行即可，不必发版。
     */
    public static final String SLA_DQ_TICKET_WORKDAYS = "slaHours.dqTicketWorkdays";

    /**
     * 口径异议的核复时限（单位「工作日」，BR-DQ-05「教务处 5 个工作日核复」）
     *
     * 共享库中**已有该参数行**（slaHours 组，默认值 5），代码仍走「取不到回退 5」的写法。
     */
    public static final String SLA_OBJECTION_REPLY_WORKDAYS = "slaHours.objectionReplyWorkdays";

    // ---- 模块 04 填报（四图一表） ----
    // 以下 7 项在共享库 eval_param_def 中**均已有参数行**（evidenceFloor / ability 组），
    // 代码统一按「取不到回退默认值」写，改阈值不必发版。

    /** 每条链的链上证据企业数下限（BR-FILL-02，默认 3） */
    public static final String FILL_CHAIN_EVIDENCE_MIN = "evidenceFloor.chainEvidence";

    /** 每条链的龙头（或其配套）企业数下限（BR-FILL-02，默认 1） */
    public static final String FILL_CHAIN_DRAGON_MIN = "evidenceFloor.chainDragonMin";

    /** 每个岗位的样本企业数达标线（BR-FILL-03，默认 3；不足只黄标不阻断） */
    public static final String FILL_POST_SAMPLE_MIN = "evidenceFloor.postSample";

    /** 岗位数据来源「证据充分」所需类别数（BR-FILL-03，默认 2） */
    public static final String FILL_POST_SOURCE_KINDS = "evidenceFloor.postSourceKinds";

    /**
     * 耗时埋点剔除挂起阈值，单位「分钟」（BR-FILL-07，默认 10）
     *
     * 前端按它判定「多久无操作算挂起」，值由服务端随填报详情下发，前端不得硬编码。
     */
    public static final String FILL_IDLE_MINUTES = "ability.idleMinutes";

    /** 能力表低星提醒档位线，低于它置 sys_tip_flag（BR-FILL-04，默认 3） */
    public static final String FILL_TIP_BELOW_STAR = "ability.tipBelowStar";

    /**
     * 填报耗时基准线，单位「分钟」（BR-FILL-08「人工部分合计 ≤2 人·天/专业」，默认 480）
     *
     * ⚠️ 默认值 480 分钟 = 1 人·天，与 BR-FILL-08 的「2 人·天」（=960）差一倍，
     * 阈值偏松会使帮扶工单漏派。已记入模块 04 package-info 待甲方给准数。
     */
    public static final String FILL_ELAPSED_BASELINE = "ability.elapsedBaseline";


    /** 规则分权重（加权汇总，模块 06） */
    public static final String WEIGHT_RULE_SCORE = "weights.ruleScoreWeight";

    /** 专家均分权重（加权汇总，模块 06） */
    public static final String WEIGHT_EXPERT_SCORE = "weights.expertScoreWeight";

    /** 五维权重：师资 */
    public static final String WEIGHT_FACULTY_DIM = "weights.facultyDim";

    /** 五维权重：课程 */
    public static final String WEIGHT_COURSE_DIM = "weights.courseDim";

    /** 五维权重：实训 */
    public static final String WEIGHT_TRAINING_DIM = "weights.trainingDim";

    /** 五维权重：企业合作 */
    public static final String WEIGHT_ENTERPRISE_DIM = "weights.enterpriseDim";

    /** 五维权重：办学成本 */
    public static final String WEIGHT_COST_DIM = "weights.costDim";

    /**
     * 同一学年允许多个同类型批次并行（1 允许，模块 02 批次）
     *
     * <p>BR-ACAD-03 原本规定「同一学年同类型批次只能有一个进行中」，甲方在
     * 「建设评审批次不支持多个年度评审批次同时进行」的反馈（2026-10-25）中要求放开。
     * 这条规则当初是写死在代码里的软校验（库里无唯一约束），现改为参数开关：
     * <ul>
     *   <li>{@code 0}（默认）—— 维持 BR-ACAD-03 原语义，同学年同类型至多一个进行中；</li>
     *   <li>{@code 1} —— 放开，同一学年可同时存在多个未归档的同类型批次。</li>
     * </ul>
     * 库中无该参数行时代码回退 {@code false}，即与改动前行为完全一致。
     *
     * <p>⚠️ 放开后「当前批次」不再唯一：驾驶舱「当前批次状态」卡仍按原口径只展示
     * 当前学年 batch_id 最大的那一个，同学年并行时会看不到其余批次，属已知限制。
     */
    public static final String BATCH_PARALLEL_ENABLED = "batch.parallelEnabled";

    /**
     * 同一专业在同一条产业链上允许多个切入环节挂接（1 允许，模块 04 填报）
     *
     * <p>原口径是「同一份册子里一条产业链只能挂一次」（代码层查重 + 唯一键
     * {@code uk_fim_sub_chain (submission_id, chain_id)} 双重拦截）。甲方在
     * 「系统不支持同一个专业产业链填报中相同产业链挂链多次」的反馈（2026-10-25）中提出：
     * 一个专业可能需要在同一条产业链的<b>不同环节</b>分别切入（例如既切「EDA工具与IP」
     * 又切「芯片设计」），应允许各挂一行、各自举证。
     * <ul>
     *   <li>{@code 0}（默认）—— 维持原口径，一条链在本册子里只能挂一次；</li>
     *   <li>{@code 1} —— 放宽为「同链 + 同切入环节」才判重，不同环节可各挂一行。</li>
     * </ul>
     *
     * <p>库中无该参数行时代码回退 {@code false}，与改动前行为完全一致。
     *
     * <p>⚠️ 打开后「产业图至少 2 条产业链」按<b>不同链</b>去重计数（见
     * {@code IndustryChainCountCheck}）：同一条链挂两行不算两条链，否则红线可被绕过。
     */
    public static final String FILL_CHAIN_MULTI_LINK_ENABLED = "fill.chainMultiLinkEnabled";

    /**
     * 表格填报接管后，产业图 / 岗位图的硬校验是否降级为提醒（模块 04，2026-11-01 甲方需求）
     *
     * <p>产业图与岗位图改为「独立表格填报」后，新数据落在 {@code fill_chart_sheet}（JSON），
     * 老表 {@code fill_industry_map} / {@code fill_post_map} 不再写入。但提交校验
     * （{@code FillCheckEngine}）读的仍是老表，会因「没有挂接链」「没有岗位」把册子卡在红标上，
     * 甲方填得再满也提交不了。
     * <ul>
     *   <li>{@code 1}（默认）—— 该册子已有表格数据时，把 {@code industry.*} / {@code post.*}
     *       的 BLOCK 降为 WARN，其余校验（能力表、册子本身）不受影响；</li>
     *   <li>{@code 0} —— 完全维持改动前口径，表格数据存在与否都照老表判。</li>
     * </ul>
     *
     * <p>库中无该参数行时回退 {@code true}：新模块上线即应可用，不必依赖先刷数据。
     * 这是「让位」而非「删除校验」——老规则一行未改，关掉开关即可回到原状。
     */
    public static final String FILL_CHART_SHEET_RELAX = "fill.chartSheet.relaxIndustryPost";

    private SztbParamKeys()
    {
    }
}
