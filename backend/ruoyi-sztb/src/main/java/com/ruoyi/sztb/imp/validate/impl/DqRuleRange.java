package com.ruoyi.sztb.imp.validate.impl;

import java.math.BigDecimal;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.parse.NumberText;
import com.ruoyi.sztb.imp.validate.DqContext;
import com.ruoyi.sztb.imp.validate.DqRule;
import com.ruoyi.sztb.imp.validate.DqRuleCodes;
import com.ruoyi.sztb.imp.validate.RowRecord;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;

/**
 * ④ 区间校验（BR-DQ-02 的 range，需求验收标准里的「数值越界」）
 *
 * 需求 3.10.3 的原话是「上传含 3 行编码错误、2 行越界数据的就业模板，
 * 仅拦截 5 行」，本条规则就是拦那 2 行的。典型例子：对口就业率填了 130%。
 *
 * **上下界从 dim_indicator.unit 推导，不新增参数** —— 新增参数要改自研 schema，
 * MODULE-08-DESCRIPTION.md 写明需数据库设计者签字，不值得为模块 03 开这个口子。
 * 规则只有两条：
 * - 一律不得为负（人数、金额、比率都没有负值）；
 * - unit 是 "%" 的不超过 100，unit 是 "星" 的不超过 5（能力表按锚点量表 1-5 档）。
 *
 * 数值本身解析不出来（比如填了「约 95%」「N/A」）也算区间不通过 ——
 * 是数字才能判区间，判不了就是不合格。
 *
 * @author ocy
 */
public class DqRuleRange implements DqRule
{
    /** 百分比指标的上界 */
    private static final BigDecimal PERCENT_MAX = new BigDecimal("100");

    /** 星数（锚点量表档位）的上界 */
    private static final BigDecimal STAR_MAX = new BigDecimal("5");

    /** 指标单位：百分比 */
    private static final String UNIT_PERCENT = "%";

    /** 指标单位：星（锚点量表档位） */
    private static final String UNIT_STAR = "星";

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    @Override
    public String code()
    {
        return DqRuleCodes.RANGE;
    }

    @Override
    public String check(RowRecord row, DqContext ctx)
    {
        // 枚举规则已保证指标存在（本规则排在其后）；取不到就跳过，不越权报错。
        // 2026-11-01 起单元格里可能填的是中文名称，故优先用枚举规则翻译出的规范编码，
        // 否则拿原文去查字典会查不到，区间校验就会被静默跳过（越来越没底线地放过越界值）。
        String indicatorCode = row.getResolvedIndicatorCode();
        if (StringUtils.isEmpty(indicatorCode))indicatorCode = row.get(ImpTemplateColumns.INDICATOR_CODE);
        DimIndicator indicator = ctx.getIndicatorByCode().get(indicatorCode);
        if (indicator == null)return null;
        String unit = indicator.getUnit();

        String valueNum = row.get(ImpTemplateColumns.VALUE_NUM);
        if (!valueNum.isEmpty())
        {
            BigDecimal value = NumberText.parse(valueNum);
            if (value == null)return "数值不是合法数字：" + valueNum;
            String invalid = checkBound(value, unit, "数值");
            if (invalid != null)return invalid;
        }

        String compareValue = row.get(ImpTemplateColumns.COMPARE_VALUE);
        if (!compareValue.isEmpty())
        {
            BigDecimal value = NumberText.parse(compareValue);
            if (value == null)return "对标值不是合法数字：" + compareValue;
            String invalid = checkBound(value, unit, "对标值");
            if (invalid != null)return invalid;
        }

        return null;
    }

    /**
     * 按指标单位判数值是否落在合理区间
     *
     * @param value 待判数值
     * @param unit 指标单位（dim_indicator.unit），可为 null
     * @param label 字段名（数值 / 对标值），用于拼错误提示
     * @return 越界说明；在区间内返回 null
     */
    private String checkBound(BigDecimal value, String unit, String label)
    {
        if (value.compareTo(ZERO) < 0)
            return StringUtils.format("{}不能为负数：{}", label, value.toPlainString());

        String normalized = unit == null ? "" : unit.trim();
        if (UNIT_PERCENT.equals(normalized) && value.compareTo(PERCENT_MAX) > 0)
            return StringUtils.format("{}超出区间 [0,100]（该指标单位为 %）：{}", label, value.toPlainString());
        if (UNIT_STAR.equals(normalized) && value.compareTo(STAR_MAX) > 0)
            return StringUtils.format("{}超出区间 [0,5]（该指标单位为 星，按锚点量表 1-5 档）：{}",
                    label, value.toPlainString());

        return null;
    }
}
