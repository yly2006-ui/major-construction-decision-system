package com.ruoyi.sztb.imp.validate.impl;

import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.validate.DqContext;
import com.ruoyi.sztb.imp.validate.DqRule;
import com.ruoyi.sztb.imp.validate.DqRuleCodes;
import com.ruoyi.sztb.imp.validate.RowRecord;

/**
 * ② 必填校验（BR-DQ-02 的 required）
 *
 * 两件事：
 * 1. 数值与文本值**至少要有一个** —— 一个指标值既没数字也没说明，这行就没有意义；
 * 2. 对标值与对标年份**成对出现** —— 填了省均值却不注明是哪一年的省均，
 *    评审时无法解释（BR-GEN-02 原文要求「须注明来源年份」）。
 *
 * @author ocy
 */
public class DqRuleRequired implements DqRule
{
    @Override
    public String code()
    {
        return DqRuleCodes.REQUIRED;
    }

    @Override
    public String check(RowRecord row, DqContext ctx)
    {
        String valueNum = row.get(ImpTemplateColumns.VALUE_NUM);
        String valueText = row.get(ImpTemplateColumns.VALUE_TEXT);
        if (valueNum.isEmpty() && valueText.isEmpty())return "数值与文本值不能同时为空，请至少填一个";

        String compareValue = row.get(ImpTemplateColumns.COMPARE_VALUE);
        String compareYear = row.get(ImpTemplateColumns.COMPARE_YEAR);
        if (!compareValue.isEmpty() && compareYear.isEmpty())
            return "填了对标值就必须填对标年份";

        return null;
    }
}
