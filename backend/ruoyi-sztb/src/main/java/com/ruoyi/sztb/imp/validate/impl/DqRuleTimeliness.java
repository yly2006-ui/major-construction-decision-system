package com.ruoyi.sztb.imp.validate.impl;

import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.parse.NumberText;
import com.ruoyi.sztb.imp.validate.DqContext;
import com.ruoyi.sztb.imp.validate.DqRule;
import com.ruoyi.sztb.imp.validate.DqRuleCodes;
import com.ruoyi.sztb.imp.validate.RowRecord;

/**
 * ⑤ 时效性校验（BR-DQ-02 的 timeliness）
 *
 * 数据年份要落在本学年说得通的区间里：
 * - **下界**：学年起始年往前 5 年 —— 招生图要画近 5 年趋势（BR-GEN-01），
 *   比这更早的数据画不进图，进来也是死数据；
 * - **上界**：学年起始年 —— 2026-2027 学年的批次里出现 2030 年的招生数，
 *   几乎可以断定是年份填错了。
 *
 * 学年起始年从学年的 year_code（如 "2026-2027"）取前 4 位，
 * **取不到时本规则直接跳过**（返回 null）而不是报错：宁可放过，
 * 也不要因为学年档案格式异常把整批数据拦下来，用户会无从下手。
 *
 * @author ocy
 */
public class DqRuleTimeliness implements DqRule
{
    /** 招生图近 5 年趋势所需的最早年份跨度（BR-GEN-01） */
    private static final int TREND_YEARS_BACK = 5;

    @Override
    public String code()
    {
        return DqRuleCodes.TIMELINESS;
    }

    @Override
    public String check(RowRecord row, DqContext ctx)
    {
        Integer startYear = ctx.getYearStartYear();
        if (startYear == null)return null;

        // 格式规则已保证是 4 位数字；这里仍走 NumberText 防御性解析，解析不动就交回给格式规则报错
        java.math.BigDecimal parsed = NumberText.parse(row.get(ImpTemplateColumns.DATA_YEAR));
        if (parsed == null)return null;
        int dataYear = parsed.intValue();

        int minYear = startYear - TREND_YEARS_BACK;
        if (dataYear < minYear)
            return StringUtils.format("数据年份过旧（本学年 {} 可接受的最早年份为 {}）：{}",
                    startYear + "-" + (startYear + 1), minYear, dataYear);
        if (dataYear > startYear)
            return StringUtils.format("数据年份晚于本学年起始年 {}，请检查是否填错：{}", startYear, dataYear);

        return null;
    }
}
