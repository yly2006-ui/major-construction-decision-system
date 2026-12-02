package com.ruoyi.sztb.support.constant;

/**
 * 审计日志动作常量（对应 biz_audit_log.action）
 *
 * 命名约定：{资源}.{动作}，全小写下划线，如 file.upload、list.lock、param.change。
 * 动作名要能独立看懂，因为审计页面不保证能还原出业务上下文。
 *
 * @author yly
 */
public class SztbAuditAction
{
    // ---- 模块 01 组织与主数据（A 线） ----

    /** 新增学院档案 */
    public static final String COLLEGE_ADD = "college.add";

    /** 修改学院档案 */
    public static final String COLLEGE_EDIT = "college.edit";

    /** 删除学院档案（逻辑删除） */
    public static final String COLLEGE_DELETE = "college.delete";

    /** 新增专业档案 */
    public static final String MAJOR_ADD = "major.add";

    /** 修改专业档案 */
    public static final String MAJOR_EDIT = "major.edit";

    /** 删除专业档案（逻辑删除） */
    public static final String MAJOR_DELETE = "major.delete";

    /** 新增国标行业分类 */
    public static final String GB_INDUSTRY_ADD = "gbIndustry.add";

    /** 修改国标行业分类 */
    public static final String GB_INDUSTRY_EDIT = "gbIndustry.edit";

    /** 删除国标行业分类（物理删除） */
    public static final String GB_INDUSTRY_DELETE = "gbIndustry.delete";

    /** 新增产业链 */
    public static final String CHAIN_ADD = "chain.add";

    /** 修改产业链 */
    public static final String CHAIN_EDIT = "chain.edit";

    /** 删除产业链（逻辑删除） */
    public static final String CHAIN_DELETE = "chain.delete";

    /** 新增产业链环节 */
    public static final String CHAIN_LINK_ADD = "chainLink.add";

    /** 修改产业链环节 */
    public static final String CHAIN_LINK_EDIT = "chainLink.edit";

    /** 删除产业链环节（逻辑删除） */
    public static final String CHAIN_LINK_DELETE = "chainLink.delete";

    /** 新增链申请单（专业提报） */
    public static final String CHAIN_APPLY_ADD = "chainApply.add";

    /** 修改链申请单（仅待审可改） */
    public static final String CHAIN_APPLY_EDIT = "chainApply.edit";

    /** 链申请单审批（通过落地成链 / 驳回） */
    public static final String CHAIN_APPLY_AUDIT = "chainApply.audit";

    /** 删除链申请单（物理删除，仅待审可删） */
    public static final String CHAIN_APPLY_DELETE = "chainApply.delete";

    /** 新增样本企业 */
    public static final String ENTERPRISE_ADD = "enterprise.add";

    /** 修改样本企业 */
    public static final String ENTERPRISE_EDIT = "enterprise.edit";

    /** 删除样本企业（逻辑删除） */
    public static final String ENTERPRISE_DELETE = "enterprise.delete";

    /** 企业挂链（新增企业-链-环节关联） */
    public static final String ENT_CHAIN_ADD = "entChain.add";

    /** 修改企业挂链 */
    public static final String ENT_CHAIN_EDIT = "entChain.edit";

    /** 企业解链（物理删除关联） */
    public static final String ENT_CHAIN_DELETE = "entChain.delete";

    /** 新增课程 */
    public static final String COURSE_ADD = "course.add";

    /** 修改课程 */
    public static final String COURSE_EDIT = "course.edit";

    /** 删除课程（逻辑删除） */
    public static final String COURSE_DELETE = "course.delete";

    /** 新增能力点 */
    public static final String CAP_POINT_ADD = "capPoint.add";

    /** 修改能力点 */
    public static final String CAP_POINT_EDIT = "capPoint.edit";

    /** 删除能力点（逻辑删除） */
    public static final String CAP_POINT_DELETE = "capPoint.delete";

    /** 新增指标字典 */
    public static final String INDICATOR_ADD = "indicator.add";

    /** 修改指标字典 */
    public static final String INDICATOR_EDIT = "indicator.edit";

    /** 删除指标字典（逻辑删除） */
    public static final String INDICATOR_DELETE = "indicator.delete";

    /** 新增锚点量表条目（版本化，不改旧行） */
    public static final String ANCHOR_SCALE_ADD = "anchorScale.add";

    /** 停用锚点量表条目（内容不可改，仅可停用） */
    public static final String ANCHOR_SCALE_EDIT = "anchorScale.edit";

    // ---- 模块 02 学年与批次（A 线） ----

    /** 新增学年档案 */
    public static final String SCHOOL_YEAR_ADD = "schoolYear.add";

    /** 修改学年档案 */
    public static final String SCHOOL_YEAR_EDIT = "schoolYear.edit";

    /** 切换当前学年主时钟 is_current（全局唯一为1） */
    public static final String SCHOOL_YEAR_SET_CURRENT = "schoolYear.setCurrent";

    /** 新增评审批次（出生即 prepare 阶段） */
    public static final String BATCH_ADD = "batch.add";

    /** 修改批次基础信息（阶段字段不通过本动作变更） */
    public static final String BATCH_EDIT = "batch.edit";

    /** 批次阶段顺向迁移（只能顺推不能跳级） */
    public static final String BATCH_STAGE_CHANGE = "batch.stageChange";

    /** 批次阶段逆向迁移（审批通过后落库，需二级审批人，属敏感操作） */
    public static final String BATCH_STAGE_REVERSE = "batch.stageReverse";

    /** 发起批次阶段逆向迁移申请（审批流制：生成待审批申请单，阶段暂不改变） */
    public static final String BATCH_STAGE_APPLY = "batch.stageApply";

    /** 审批批次阶段逆向迁移申请（通过则落库逆向迁移，驳回则阶段不变） */
    public static final String BATCH_STAGE_APPLY_AUDIT = "batch.stageApplyAudit";

    /** 新增批次参评专业范围行 */
    public static final String BATCH_MAJOR_ADD = "batchMajor.add";

    /** 修改批次参评专业范围行（含纳入/排除开关） */
    public static final String BATCH_MAJOR_EDIT = "batchMajor.edit";

    /** 生成批次参评专业范围（按专业档案的参评标记批量落范围行） */
    public static final String BATCH_MAJOR_GENERATE = "batchMajor.generate";

    /** 回填上学年五类结论（滞回带输入 结转口子） */
    public static final String BATCH_MAJOR_PREV_CATEGORY = "batchMajor.prevCategory";

    // ---- 模块 03 数据导入与质量（A 线） ----

    /** 上传并解析导入源文件（四步流程的第 1+2 步：上传 → 校验，BR-DQ-01/02） */
    public static final String IMP_UPLOAD = "impBatch.upload";

    /** 差异确认并定格入库（四步流程的第 3+4 步，BR-DQ-02） */
    public static final String IMP_CONFIRM = "impBatch.confirm";

    /** 驳回导入批次（校验结果不可用，不落 imp_row_data） */
    public static final String IMP_REJECT = "impBatch.reject";

    /** 派发脏数据工单（按失败行分组生成工单并回填 imp_error_row.ticket_id，BR-DQ-03） */
    public static final String TICKET_DISPATCH = "ticket.dispatch";

    /** 工单开始处理（责任人接单，open → processing） */
    public static final String TICKET_HANDLE = "ticket.handle";

    /** 工单闭环（结单，写闭环时间与佐证） */
    public static final String TICKET_CLOSE = "ticket.close";

    /** 工单升级（超时未闭环，提醒上级，escalate_level 置 1） */
    public static final String TICKET_ESCALATE = "ticket.escalate";

    /** 发起口径异议（专业提异议，BR-DQ-05） */
    public static final String OBJECTION_APPLY = "objection.apply";

    /** 核复口径异议（教务处出核复结论：采纳 / 不采纳） */
    public static final String OBJECTION_REPLY = "objection.reply";

    // ---- 模块 04 填报（四图一表）（A 线） ----
    // 说明：不设 submission.save —— 暂存必然走各子资源的 add/edit，
    // 再单独记一条「保存册子」是纯噪声，翻日志时只会干扰定位。

    /** 生成册子（按批次参评范围为每个专业建一份，幂等，T04-1） */
    public static final String SUBMISSION_GENERATE = "submission.generate";

    /** 提交册子（提交即锁，draft/rejected → college_audit，BR-FILL-05） */
    public static final String SUBMISSION_SUBMIT = "submission.submit";

    /** 学院初审通过（college_audit → locked，是 B 线冻结快照的前置条件） */
    public static final String SUBMISSION_COLLEGE_PASS = "submission.collegePass";

    /** 学院初审驳回（college_audit → rejected，理由必填，BR-FILL-05） */
    public static final String SUBMISSION_COLLEGE_REJECT = "submission.collegeReject";

    /** 解锁册子（locked/rejected → draft，教务处动作，敏感操作，理由必填） */
    public static final String SUBMISSION_UNLOCK = "submission.unlock";

    /** 产业图新增挂接链 */
    public static final String INDUSTRY_MAP_ADD = "industryMap.add";

    /** 产业图修改挂接链 */
    public static final String INDUSTRY_MAP_EDIT = "industryMap.edit";

    /** 产业图删除挂接链 */
    public static final String INDUSTRY_MAP_REMOVE = "industryMap.remove";

    /** 新增链上证据企业 */
    public static final String INDUSTRY_EVIDENCE_ADD = "industryEvidence.add";

    /** 修改链上证据企业 */
    public static final String INDUSTRY_EVIDENCE_EDIT = "industryEvidence.edit";

    /** 删除链上证据企业 */
    public static final String INDUSTRY_EVIDENCE_REMOVE = "industryEvidence.remove";

    /** 产业图/岗位图表格整表保存（2026-11-01 甲方需求，独立于卡片填报的老表） */
    public static final String CHART_SHEET_SAVE = "chartSheet.save";

    /** 岗位图新增岗位 */
    public static final String POST_MAP_ADD = "postMap.add";

    /** 岗位图修改岗位 */
    public static final String POST_MAP_EDIT = "postMap.edit";

    /** 岗位图删除岗位 */
    public static final String POST_MAP_REMOVE = "postMap.remove";

    /** 岗位图新增样本企业（批量替换） */
    public static final String POST_ENTERPRISE_ADD = "postEnterprise.add";

    /** 岗位图删除样本企业 */
    public static final String POST_ENTERPRISE_REMOVE = "postEnterprise.remove";

    /** 三级映射新增（岗位 → 能力点 → 课程） */
    public static final String POST_COURSE_MAP_ADD = "postCourseMap.add";

    /** 三级映射修改 */
    public static final String POST_COURSE_MAP_EDIT = "postCourseMap.edit";

    /** 三级映射删除 */
    public static final String POST_COURSE_MAP_REMOVE = "postCourseMap.remove";

    /** 能力表五维自评保存（一次存五维，BR-FILL-04） */
    public static final String ABILITY_SELF_SAVE = "abilitySelf.save";

    /** 专业负责人确认系统差距诊断（BR-FILL-04） */
    public static final String ABILITY_SELF_CONFIRM = "abilitySelf.confirm";

    /** 附件上传（新增台账） */
    public static final String FILE_UPLOAD = "file.upload";

    /** 附件删除（逻辑删除） */
    public static final String FILE_DELETE = "file.delete";

    /** 参数值变更（含版本化，敏感参数需二级审批） */
    public static final String PARAM_CHANGE = "param.change";

    /** 新增参数定义 */
    public static final String PARAM_DEF_ADD = "param.def_add";

    /** 修改参数定义 */
    public static final String PARAM_DEF_EDIT = "param.def_edit";

    /** 删除参数定义 */
    public static final String PARAM_DEF_DELETE = "param.def_delete";

    /** 新增专家档案 */
    public static final String EXPERT_ADD = "expert.add";

    /** 修改专家档案 */
    public static final String EXPERT_EDIT = "expert.edit";

    /** 删除专家档案（逻辑删除） */
    public static final String EXPERT_DELETE = "expert.delete";

    /** 新增专家企业关系 */
    public static final String EXPERT_RELATION_ADD = "expertRelation.add";

    /** 修改专家企业关系 */
    public static final String EXPERT_RELATION_EDIT = "expertRelation.edit";

    /** 删除专家企业关系（物理删除） */
    public static final String EXPERT_RELATION_DELETE = "expertRelation.delete";

    /** 新增专家账号 */
    public static final String EXPERT_ACCOUNT_ADD = "expertAccount.add";

    /** 修改专家账号 */
    public static final String EXPERT_ACCOUNT_EDIT = "expertAccount.edit";

    /** 删除专家账号（物理删除） */
    public static final String EXPERT_ACCOUNT_DELETE = "expertAccount.delete";

    /** 专家账号到期自动停用（定时任务，无登录上下文，操作人记为 system） */
    public static final String EXPERT_ACCOUNT_EXPIRE = "expertAccount.expire";

    /** 新增评审任务分配 */
    public static final String ASSIGN_ADD = "assign.add";

    /** 修改评审任务分配 */
    public static final String ASSIGN_EDIT = "assign.edit";

    /** 删除评审任务分配（物理删除，有佐证引用时拒绝） */
    public static final String ASSIGN_DELETE = "assign.delete";

    /** 分配单的 COI 状态被联动修改（问卷提交 / 冲突处置触发） */
    public static final String ASSIGN_COI_SYNC = "assign.coi_sync";

    /** 分配单被评分提交联动（任务状态置已提交） */
    public static final String ASSIGN_SCORE_SUBMIT = "assign.score_submit";

    /** 撤销评审任务（任务退出终评汇总，专家不再需要评分；2026-11-01 新增） */
    public static final String ASSIGN_CANCEL = "assign.cancel";

    /** 冻结年度数据快照（只 INSERT，永不 UPDATE） */
    public static final String SNAPSHOT_FREEZE = "snapshot.freeze";

    /** 解除快照冻结（教务回退，高危操作记敏感） */
    public static final String SNAPSHOT_UNFREEZE = "snapshot.unfreeze";

    /** 生成规则分（以快照为输入） */
    public static final String RULE_SCORE_CALC = "ruleScore.calc";

    /** 生成审定记录（判定树 + 滞回带） */
    public static final String VERDICT_GENERATE = "verdict.generate";

    /** 双闸门审核（学院初审 / 兄弟学院交叉 / 教务处审定） */
    public static final String GATE_AUDIT = "verdict.gate_audit";

    /** 教务处审定采纳/调整（调整须填理由） */
    public static final String VERDICT_ADOPT = "verdict.adopt";

    /** 新增 COI 问卷 */
    public static final String COI_SURVEY_ADD = "coi.survey_add";

    /** 修改 COI 问卷 */
    public static final String COI_SURVEY_EDIT = "coi.survey_edit";

    /** 提交 COI 问卷（提交后锁定，不可再改） */
    public static final String COI_SURVEY_SUBMIT = "coi.survey_submit";

    /** 删除 COI 问卷（级联删除命中明细） */
    public static final String COI_SURVEY_DELETE = "coi.survey_delete";

    /** 新增冲突处置记录（会联动分配单状态，属敏感操作） */
    public static final String COI_CONFLICT_ADD = "coi.conflict_add";

    /** 新增专家评分（暂存态） */
    public static final String SCORE_ADD = "score.add";

    /** 修改专家评分（仅暂存态可改） */
    public static final String SCORE_EDIT = "score.edit";

    /** 提交专家评分（提交后锁定，同时联动分配单状态） */
    public static final String SCORE_SUBMIT = "score.submit";

    /** 删除专家评分（连带删除五维明细） */
    public static final String SCORE_DELETE = "score.delete";

    private SztbAuditAction()
    {
    }

    // ---- 模块 07 输出与决策执行 ----

    /** 生成三张清单 */
    public static final String LIST_GENERATE = "list.generate";

    /** 锁定清单（锁定后不可改） */
    public static final String LIST_LOCK = "list.lock";



    /** 清单报送导出登记 */
    public static final String LIST_EXPORT = "list.export";

    /** 修改清单条目（补录方向/措施/处置等，锁定后不可改） */
    public static final String LIST_ITEM_UPDATE = "list.itemUpdate";

    /** 生成决策单 */
    public static final String ORDER_GENERATE = "order.generate";

    /** 教务处调整决策单结论 */
    public static final String ORDER_ADJUST = "order.adjust";

    /** 决策单闭环 */
    public static final String ORDER_CLOSE = "order.close";

    /** 新增行动任务 */
    public static final String TASK_ADD = "task.add";

    /** 更新任务进度（含佐证） */
    public static final String TASK_PROGRESS = "task.progress";

    /**
     * 归档行动任务（人工终态：这条任务收尾了、不再跟踪）
     *
     * <p>与 {@link #TASK_PROGRESS} 分开记（2026-10-13）：归档此前复用 {@code task.progress}，
     * 审计流水里表现为「progress=100→100」这样一条空转记录，翻日志时看不出这是归档动作。
     */
    public static final String TASK_ARCHIVE = "task.archive";

    /**
     * 取消行动任务（人工终态：任务作废、不再执行）
     *
     * <p>单独记一条而不是复用 {@code task.progress}：它是降级方向的动作，安全审计上更值得关注。
     */
    public static final String TASK_CANCEL = "task.cancel";

    // ---- 系统支撑：用户绑定（跨模块，模块 03/04 判权的输入） ----

    /**
     * 给账号绑定/改绑专业（专业负责人）
     *
     * <p>记在 {@link SztbAuditModule#AUTH} 下：这是一次行级权限归属的变更，
     * 不是专业档案本身的编辑（那是 {@link #MAJOR_EDIT}）。
     */
    public static final String USER_MAJOR_BIND = "userMajor.bind";

    /**
     * 给账号绑定/改绑学院（学院管理员）
     *
     * <p>同样记在 {@link SztbAuditModule#AUTH} 下。与 {@link #USER_MAJOR_BIND} 分开记：
     * 这条动作除了写 {@code sys_user_ext.college_id}，还联动改了 {@code sys_user.dept_id}，
     * 翻日志时要能一眼区分「绑了学院」与「绑了专业」。
     */
    public static final String USER_COLLEGE_BIND = "userCollege.bind";

    /**
     * 解除账号的学院管理员绑定（2026-10-11 新增，与 {@link #USER_COLLEGE_BIND} 配对）
     *
     * <p>同样记在 {@link SztbAuditModule#AUTH} 下。解绑是<b>三处联动</b>：
     * {@code sys_user_ext.college_id / user_type} 置空 + 回收 {@code college_admin} 角色 +
     * 清掉 {@code org_college.dean_user_id} 上的残留引用，翻日志时要能与绑定动作一一配对。
     * 单独记一条而不是复用 bind：它是降权方向的动作，安全审计上更值得关注。
     */
    public static final String USER_COLLEGE_UNBIND = "userCollege.unbind";
}
