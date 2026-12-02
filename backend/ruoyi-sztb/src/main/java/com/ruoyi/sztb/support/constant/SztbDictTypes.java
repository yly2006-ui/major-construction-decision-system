package com.ruoyi.sztb.support.constant;

/**
 * 字典类型常量（对应 sys_dict_type.dict_type）
 *
 * 约定：代码里不要直接写字典类型字符串，一律引用这里的常量，
 * 避免改字典时到处搜字符串。
 *
 * @author yly
 */
public class SztbDictTypes
{
    // ---- 模块 08 支撑 ----

    /** 附件业务前缀（产业图/岗位图/能力表/产业证据） */
    public static final String FILE_PREFIX = "eval_file_prefix";

    /** 附件业务类型（产业证据/岗位佐证/异议附件等） */
    public static final String FILE_BIZ_TYPE = "eval_file_biz_type";

    /** 参数组（redLine红线 / weights权重 / categoryThreshold类别分界 等） */
    public static final String PARAM_GROUP = "eval_param_group";

    /** 参数值类型（decimal/ratio/text/date/bool/json） */
    public static final String PARAM_VALUE_TYPE = "eval_param_value_type";

    /** 审计业务模块（fill/review/verdict/list/decision/import/param/file/auth） */
    public static final String BIZ_MODULE = "eval_biz_module";

    // ---- 模块 01 组织与主数据（A 线） ----

    /** 专业状态（active在招 / paused暂停 / revoked撤销） */
    public static final String MAJOR_STATUS = "eval_major_status";

    /** 授予学位类型 */
    public static final String DEGREE_TYPE = "eval_degree_type";

    /** 国标行业层级（section门类 / division大类） */
    public static final String GB_LEVEL = "eval_gb_level";

    /** 产业链属性标签（pillar支柱 / emerging新兴 / normal一般） */
    public static final String CHAIN_ATTR = "eval_chain_attr";

    /** 产业链状态（active生效 / inactive停用） */
    public static final String CHAIN_STATUS = "eval_chain_status";

    /** 产业链来源（office教务处建 / major_apply专业提报） */
    public static final String CHAIN_SOURCE = "eval_chain_source";

    /**
     * 链段层级（up上游 / mid中游 / down下游）—— 岗位图第一列按它分段
     *
     * <p>配在 dim_chain_link.stage_level 上，由教务处在环节维护界面逐环节选。
     * 各链环节数不等（3 条与 5 条都有），所以不按 link_order 硬划段。
     */
    public static final String CHAIN_STAGE = "eval_chain_stage";

    /** 链申请审批状态（pending待审 / approved已入库 / rejected已驳回） */
    public static final String APPLY_STATUS = "eval_apply_status";

    /** 企业属性（dragon链上龙头 / dragon_support龙头配套 / normal一般） */
    public static final String ENT_ATTR = "eval_ent_attr";

    /** 企业规模 */
    public static final String ENT_SCALE = "eval_ent_scale";

    /** 企业来源（office教务处维护 / import导入 / apply专业申报） */
    public static final String ENT_SOURCE = "eval_ent_source";

    /** 企业状态（active正常 / inactive注销 / pending待核验） */
    public static final String ENT_STATUS = "eval_ent_status";

    /** 课程类型（通识/学科基础/专业核心/实践） */
    public static final String COURSE_TYPE = "eval_course_type";

    /** 课程级别（国家级一流/省级一流/校级） */
    public static final String COURSE_LEVEL = "eval_course_level";

    /** 能力点类型（知识/技能/素养） */
    public static final String CAP_TYPE = "eval_cap_type";

    /** 页面/组件编码（P05产业图 P06岗位图 P07招生图 P08就业图 P09能力表） */
    public static final String COMP_CODE = "eval_comp_code";

    /** 指标方向（up越大越好 / down越小越好） */
    public static final String DIRECTION = "eval_direction";

    // ---- 模块 02 学年与批次（A 线） ----

    /** 学年状态（plan规划 / running进行 / closed已归档） */
    public static final String YEAR_STATUS = "eval_year_status";

    /** 批次类型（annual年度评审 / special专项） */
    public static final String BATCH_TYPE = "eval_batch_type";

    /** 批次阶段（prepare筹备 / filling填报期 / snapshot快照定格 / reviewing评审期 / verdict审定 / list_lock清单锁定 / archived归档） */
    public static final String BATCH_STAGE = "eval_batch_stage";

    /** 五类结论（focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整） */
    public static final String VERDICT_CATEGORY = "eval_verdict_category";

    // ---- 模块 03 数据导入与质量（A 线） ----

    /** 导入数据类型（enroll招生 / employ就业 / third_party三方评价 / hr人事基础 / course课程 / faculty师资 / equipment实训设备 / fund经费） */
    public static final String IMP_DATA_TYPE = "eval_imp_data_type";

    /** 导入批次状态（uploaded已上传 / validating校验中 / diff_confirm待差异确认 / stored已入库 / rejected已驳回） */
    public static final String IMP_STATUS = "eval_imp_status";

    /** 数据质量标签（auto_verified系统直取已校验 / manual人工填报 / suspect存疑待核），BR-GEN-04 */
    public static final String QUALITY_TAG = "eval_quality_tag";

    /** 导入行状态（ok通过 / fail失败） */
    public static final String ROW_STATUS = "eval_row_status";

    /**
     * 校验规则编码（format格式 / required必填 / enum枚举 / range区间 /
     * cross_table跨表一致 / duplicate重复 / timeliness时效），落 imp_error_row.rule_code
     */
    public static final String DQ_RULE = "eval_dq_rule";

    /** 脏数据工单状态（open待处理 / processing处理中 / closed已闭环 / escalated已升级），BR-DQ-03 */
    public static final String TICKET_STATUS = "eval_ticket_status";

    /** 工单优先级（high高 / normal中 / low低） */
    public static final String TICKET_PRIORITY = "eval_priority";

    /** 口径异议核复状态（pending待核复 / accepted采纳 / rejected不采纳），BR-DQ-05 */
    public static final String OBJECTION_STATUS = "eval_objection_status";

    // ---- 模块 04 填报（四图一表）（A 线） ----

    /**
     * 册子状态（draft草稿 / submitted已提交 / college_audit学院审核中 /
     * rejected已驳回 / locked已锁定 / snapshot已快照）
     *
     * <p>本模块只写 draft / college_audit / rejected / locked 四值：
     * {@code submit} 直落 college_audit（BR-FILL-05「提交后进入学院审核中」）；
     * {@code submitted} 是 briefing 遗留值，读取时按「尚未过院审」处理，不再写入；
     * {@code snapshot} 由 B 线冻结快照时写入。
     */
    public static final String SUBMISSION_STATUS = "eval_submission_status";

    /**
     * 册子流转动作（save暂存 / submit提交 / college_pass初审通过 / college_reject初审驳回 /
     * lock锁定 / snapshot快照 / unlock解锁）
     *
     * <p>落 eval_submission_log.action。本模块写 save / submit / college_pass / college_reject / unlock；
     * lock 与 snapshot 本轮不做（lock 无需求归属且会绕过院审，snapshot 由 B 线写）。
     */
    public static final String SUBMISSION_ACTION = "eval_submission_action";

    /** 学校切入位置六分类（product_design产品设计 / intelligent_mfg智能制造 / industrial_ctrl工业控制 / industrial_software工业软件 / digital_ops数字化运营 / tech_service技术服务与人才培训） */
    public static final String SCHOOL_POSITION = "eval_school_position";

    /** 趋势研判信息来源（industry_report产业报告 / policy政策文件 / enterprise_survey企业调研 / alumni校友访谈 / other其他） */
    public static final String TREND_SOURCE = "eval_trend_source";

    /** 岗位学历需求（high_school高中及以下 / college专科 / bachelor本科 / master硕士 / doctor博士） */
    public static final String POST_EDU_REQ = "eval_post_edu_req";

    /** 岗位数据来源，多选逗号分隔（enterprise_survey企业调研 / job_platform招聘平台 / alumni校友访谈） */
    public static final String POST_SOURCE = "eval_post_source";

    /** 三级映射支撑程度（strong强 / medium中 / gap缺） */
    public static final String SUPPORT_LEVEL = "fill_support_level";

    // ---- 模块 05 专家与评审 ----

    /** 专家类型（academic校内学术 / industry产业 / peer兄弟院校） */
    public static final String EXPERT_TYPE = "eval_expert_type";

    /** 专家状态（active启用 / inactive停用 / blacklist黑名单） */
    public static final String EXPERT_STATUS = "eval_expert_status";

    /** 专家企业关系类型（employment任职 / parttime兼职 / shareholding持股 / cooperation合作） */
    public static final String EXPERT_ENT_REL = "eval_expert_ent_rel";

    /** 数据来源（manual人工填报 / import导入 / auto系统直取） */
    public static final String DATA_SOURCE = "eval_data_source";

    /** 专家登录方式（sms_code验证码登录 / password密码登录） */
    public static final String LOGIN_MODE = "eval_login_mode";

    /** 专家账号状态（created已建号 / enabled已启用 / disabled已停用 / expired已过期） */
    public static final String EXPERT_ACCOUNT_STATUS = "eval_expert_account_status";

    /** 评审任务分配状态（assigned待接收 / accepted已接收 / scoring评分中 / submitted已提交 / coi_locked冲突锁定 / exempted人工豁免 / re_assigned已重派 / timeout逾期） */
    public static final String ASSIGN_STATUS = "eval_assign_status";

    /** 任务分配的 COI 状态（unfilled未申报 / cleared无冲突 / hit命中回避） */
    public static final String COI_STATUS = "eval_coi_status";

    /** COI 问卷命中项（graduate本校任职 / enterprise合作企业任职 / project近三年横向课题 / student师生关系） */
    public static final String COI_ITEM = "eval_coi_item";

    /** 冲突命中来源（auto_assign分配时自动匹配 / coi_survey问卷申报 / manual人工发现） */
    public static final String COI_SOURCE = "eval_coi_source";

    /** 冲突匹配方式（uscc 同一家企业 ent_id 相等 / name 名称完全相同 / alias 曾用名完全相同；均精确比对） */
    public static final String MATCH_TYPE = "eval_match_type";

    /** 冲突处置动作（locked锁定分配 / re_assigned重派任务 / exempted人工豁免） */
    public static final String CONFLICT_ACTION = "eval_conflict_action";

    /** 能力表五维（faculty师资 / course课程 / training实训 / enterprise企业合作 / cost成本） */
    public static final String ABILITY_DIM = "eval_ability_dim";

    /** 评分状态（draft暂存 / submitted已提交 / withdrawn已撤回 / locked已锁定） */
    public static final String SCORE_STATUS = "eval_score_status";

    /** 审定类别（focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整） */
//    public static final String VERDICT_CATEGORY = "eval_verdict_category";

    /** 双闸门类型（当前只用 college 学院初审 / office 教务处审定；college_cross 字典值留作后续版本） */
    public static final String GATE_TYPE = "eval_gate_type";

    /** 闸门审核结果（pass 通过 / reject 退回） */
    public static final String AUDIT_RESULT = "eval_audit_result";

    /**
     * 行动任务状态（pending 待启动 / in_progress 进行中 / done 已完成 /
     * overdue 逾期 / closed 已归档 / cancelled 已取消）
     *
     * <p>后三个（overdue / closed / cancelled）在设计稿里标注为「字典预留」：
     * 1.0 后端不写入、也没有任何自动流转（无定时任务、无批次级联），仅作为可传入的合法值存在。
     * 后端除字典校验外不判断状态迁移是否合法，也不与进度联动。
     */
    public static final String TASK_STATUS = "eval_task_status";

    /** 行动任务动作（create 新增 / update 编辑 / progress 进度更新 / escalate 升级 / review 复盘 / confirm 专业确认 / finish 完成 / archive 归档） */
    public static final String TASK_ACTION = "eval_task_action";

    private SztbDictTypes()
    {
    }
}
