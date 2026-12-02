package com.ruoyi.sztb.fill.validate;

/**
 * 填报校验码常量（模块 04）
 *
 * <p><b>故意不建字典</b>：模块 03 的校验码落 {@code imp_error_row.rule_code} 且要建
 * {@code eval_dq_rule} 字典，是因为它要下发到前端的筛选下拉里让用户按规则类型筛失败行。
 * 填报校验码只是响应体的一个字段、前端按码匹配文案，没有任何字典驱动的下拉用到它，
 * 建字典反而多一处要同步维护的地方。
 *
 * <p>命名沿用模块 03 的点分层级风格（{@code 资源.校验项}），前缀即被校验的资源。
 *
 * @author ocy
 */
public class CheckCodes
{
    // ---- 资源前缀（供「按图让位」等批量判断使用，避免各处硬编码字符串） ----

    /** 产业图相关校验码前缀（含链上证据企业） */
    public static final String INDUSTRY_PREFIX = "industry.";

    /** 岗位图相关校验码前缀 */
    public static final String POST_PREFIX = "post.";

    /** 三级映射相关校验码前缀（表格填报模式下课程也是岗位表格里的一列） */
    public static final String COURSE_MAP_PREFIX = "courseMap.";

    /** 能力表相关校验码前缀 */
    public static final String ABILITY_PREFIX = "ability.";

    // ---- 产业图（BR-FILL-01 / BR-FILL-02） ----

    /** 挂接链数量：至少 2 条、不设上限 */
    public static final String INDUSTRY_CHAIN_COUNT = "industry.chain.count";

    /** 产业图必填项：切入位置、趋势研判、信息来源 */
    public static final String INDUSTRY_REQUIRED = "industry.required";

    /** 挂接链有效性：链存在且生效、环节属于该链 */
    public static final String INDUSTRY_CHAIN_VALID = "industry.chain.valid";

    /** 链上证据企业：数量达标且含龙头/龙头配套 ≥1 */
    public static final String INDUSTRY_EVIDENCE = "industry.evidence";

    // ---- 岗位图（BR-FILL-03） ----

    /** 岗位清单非空 */
    public static final String POST_EXISTS = "post.exists";

    /** 岗位必填项：名称、所属链、环节、学历、典型工作任务；且所属链必须是已挂接链 */
    public static final String POST_REQUIRED = "post.required";

    /** 岗位数据来源类别数达标（「证据充分」） */
    public static final String POST_SOURCE = "post.source";

    /** 岗位样本企业数不足（软提醒，不阻断） */
    public static final String POST_SAMPLE = "post.sample";

    /** 学历定位偏差：全部岗位学历均为高中及以下或专科（软提醒） */
    public static final String POST_EDU_WARN = "post.eduWarn";

    /** 岗位环节偏离：既不等于切入环节也不等于增长环节（软提醒） */
    public static final String POST_BIAS_WARN = "post.biasWarn";

    // ---- 三级映射（BR-FILL-03） ----

    /** 支撑程度为「缺」时缺口动作必填 */
    public static final String COURSE_MAP_GAP = "courseMap.gap";

    // ---- 能力表（BR-FILL-04） ----

    /** 能力表五维完整性：五维齐全、档位 1-5、量表版本与说明非空 */
    public static final String ABILITY_COMPLETE = "ability.complete";

    /** 能力表低星（软提醒，不阻断） */
    public static final String ABILITY_LOW_STAR = "ability.lowStar";

    private CheckCodes()
    {
    }
}
