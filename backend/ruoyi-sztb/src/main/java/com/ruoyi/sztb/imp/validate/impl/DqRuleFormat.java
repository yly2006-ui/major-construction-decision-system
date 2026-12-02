package com.ruoyi.sztb.imp.validate.impl;

import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.validate.DqContext;
import com.ruoyi.sztb.imp.validate.DqRule;
import com.ruoyi.sztb.imp.validate.DqRuleCodes;
import com.ruoyi.sztb.imp.validate.RowRecord;

/**
 * ① 格式校验（BR-DQ-02 的 format）
 *
 * 只管「有没有填、长得像不像」，不管「值对不对」—— 编码存不存在交给
 * 枚举规则、数值合不合理交给区间规则。校验顺序上本规则排第一，
 * 因为后面几条规则都假定这三个字段非空且格式合法。
 *
 * 年份要求是**纯 4 位数字**（如 2025），不接受 "2025-01-01" 这类日期格式：
 * 模板里年份列就该填年份，放宽反而会让 DataFormatter 的日期渲染结果悄悄混进来。
 *
 * @author ocy
 */
public class DqRuleFormat implements DqRule
{
    /** 4 位年份 */
    private static final String YEAR_PATTERN = "\\d{4}";

    @Override
    public String code()
    {
        return DqRuleCodes.FORMAT;
    }

    @Override
    public String check(RowRecord row, DqContext ctx)
    {
        String majorCode = row.get(ImpTemplateColumns.MAJOR_CODE);
        if (majorCode.isEmpty())return "专业编码不能为空";

        String indicatorCode = row.get(ImpTemplateColumns.INDICATOR_CODE);
        if (indicatorCode.isEmpty())return "指标编码不能为空";

        String dataYear = row.get(ImpTemplateColumns.DATA_YEAR);
        if (dataYear.isEmpty())return "数据年份不能为空";
        if (!dataYear.matches(YEAR_PATTERN))return "数据年份必须是 4 位年份（如 2025）：" + dataYear;

        // 对标年份是选填的，填了才校验格式
        String compareYear = row.get(ImpTemplateColumns.COMPARE_YEAR);
        if (!compareYear.isEmpty() && !compareYear.matches(YEAR_PATTERN))
            return "对标年份必须是 4 位年份（如 2025）：" + compareYear;

        return null;
    }
}
