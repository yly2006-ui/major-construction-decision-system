package com.ruoyi.sztb.support.constant;

/**
 * 审计日志业务模块常量（对应 biz_audit_log.biz_module，字典 eval_biz_module）
 *
 * 取值必须与字典 eval_biz_module 的 dict_value 保持一致，否则前端按模块筛选时
 * 会取不到标签。
 *
 * @author yly
 */
public class SztbAuditModule
{
    /** 组织与主数据（A 线） */
    public static final String ORG = "org";

    /** 填报（A 线） */
    public static final String FILL = "fill";

    /** 学年与批次（A 线） */
    public static final String BATCH = "batch";

    /** 评审 */
    public static final String REVIEW = "review";

    /** 审定 */
    public static final String VERDICT = "verdict";

    /** 清单 */
    public static final String LIST = "list";

    /** 决策单 */
    public static final String DECISION = "decision";

    /** 导入（A 线） */
    public static final String IMPORT = "import";

    /** 参数 */
    public static final String PARAM = "param";

    /** 附件 */
    public static final String FILE = "file";

    /** 权限 */
    public static final String AUTH = "auth";

    private SztbAuditModule()
    {
    }
}
