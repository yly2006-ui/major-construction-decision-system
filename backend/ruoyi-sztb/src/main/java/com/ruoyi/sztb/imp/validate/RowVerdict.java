package com.ruoyi.sztb.imp.validate;

/**
 * 一行的校验结论
 *
 * 通过的行落 imp_row_data；失败的行落 imp_error_row，且**只带一条** ruleCode ——
 * 因为 imp_error_row 只有一列 rule_code，一行踩多条规则时先命中哪条就记哪条
 * （规则按 engines 里的顺序短路，见 DqRuleEngine#validate）。
 *
 * @author ocy
 */
public class RowVerdict
{
    /** 被校验的行 */
    private final RowRecord row;

    /** 是否通过 */
    private final boolean ok;

    /** 命中的规则编码（字典 eval_dq_rule）；通过时为空 */
    private final String ruleCode;

    /** 错误说明（中文，可直接展示）；通过时为空 */
    private final String errorMsg;

    private RowVerdict(RowRecord row, boolean ok, String ruleCode, String errorMsg)
    {
        this.row = row;
        this.ok = ok;
        this.ruleCode = ruleCode;
        this.errorMsg = errorMsg;
    }

    /**
     * 构造一条通过的结论
     *
     * @param row 被校验的行
     * @return 结论
     */
    public static RowVerdict pass(RowRecord row)
    {
        return new RowVerdict(row, true, null, null);
    }

    /**
     * 构造一条失败的结论
     *
     * @param row 被校验的行
     * @param ruleCode 命中的规则编码
     * @param errorMsg 错误说明
     * @return 结论
     */
    public static RowVerdict fail(RowRecord row, String ruleCode, String errorMsg)
    {
        return new RowVerdict(row, false, ruleCode, errorMsg);
    }

    public RowRecord getRow()
    {
        return row;
    }

    public boolean isOk()
    {
        return ok;
    }

    public String getRuleCode()
    {
        return ruleCode;
    }

    public String getErrorMsg()
    {
        return errorMsg;
    }
}
