package com.ruoyi.sztb.imp.validate;

/**
 * 数据质量校验规则编码（对应字典 eval_dq_rule，落 imp_error_row.rule_code）
 *
 * 取值必须与字典 eval_dq_rule 的 dict_value 逐字一致，否则前端按规则筛选时
 * 取不到标签。共享开发库里该字典已存在（7 条，2026-09-21 核对）：
 * format / required / enum / range / cross_table / duplicate / timeliness。
 *
 * @author ocy
 */
public class DqRuleCodes
{
    /** 格式：专业编码 / 指标编码 / 年份 非空且格式合法 */
    public static final String FORMAT = "format";

    /** 必填：数值与文本值至少填一个；对标值与对标年份成对出现 */
    public static final String REQUIRED = "required";

    /** 枚举：专业编码命中 org_major、指标编码命中 dim_indicator */
    public static final String ENUM = "enum";

    /** 区间：数值域校验（比例类 ≤100、星数 ≤5、不得为负） */
    public static final String RANGE = "range";

    /** 跨表一致：招生三件套 completeRate 与 actualCount / planCount 相互印证 */
    public static final String CROSS_TABLE = "cross_table";

    /**
     * 时效：数据年份落在本学年可接受区间内
     */
    public static final String TIMELINESS = "timeliness";

    /**
     * 重复：字典里有这个值，但**本轮不用它做行级规则**
     *
     * BR-DQ-02 的「不覆盖既有数据」在本模块按「整批拒绝」处理（同键重复即
     * return R.fail，不产生半成品批次），不给重复行生成 imp_error_row ——
     * 用户传了一份重复文件却收到 5000 条工单，不如直接告诉他「这批数据已经导过了」。
     * 该常量保留是为对齐字典取值，不要当成漏用。
     */
    public static final String DUPLICATE = "duplicate";

    private DqRuleCodes()
    {
    }
}
