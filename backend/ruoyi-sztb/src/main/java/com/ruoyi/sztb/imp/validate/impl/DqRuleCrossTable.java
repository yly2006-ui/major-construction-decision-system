package com.ruoyi.sztb.imp.validate.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.parse.NumberText;
import com.ruoyi.sztb.imp.validate.DqContext;
import com.ruoyi.sztb.imp.validate.DqRuleCodes;
import com.ruoyi.sztb.imp.validate.RowRecord;
import com.ruoyi.sztb.imp.validate.RowVerdict;

/**
 * ⑥ 跨表一致性校验（BR-DQ-02 的 cross_table）
 *
 * **这是唯一的批级规则** —— 它要比较同一专业同一年份的多个指标，单看一行判不出来，
 * 所以不走 DqRule 接口，由 DqRuleEngine 在逐行校验跑完之后单独调用。
 *
 * 校验的是招生三件套（BR-GEN-01）：
 * <pre>
 *   completeRate ≈ actualCount / planCount × 100
 * </pre>
 * 数据库中这三个指标由 sql/sztb-seed-a-line-m01-indicator.sql 预置为
 * enroll.planCount(8007) / enroll.actualCount(8008) / enroll.completeRate(8009)。
 * 就业侧六个维度之间没有这种可互相印证的恒等式，故不校验 ——
 * 这不是「漏做就业」，是确实没有可校验的关系。
 *
 * 容差走参数 imp.crossTableTolerance（单位：百分点，默认 1），
 * 因为「差多少算对不上」是校方可调的口径，不该写死在代码里。
 * 三个指标没同时出现在同一 (专业, 年份) 分组里时**不校验** ——
 * 分批导入时三件套本来就可能不全，判不了就不判。
 *
 * 命中时判 **completeRate 那一行**不通过（它是被推导出来的结果值），
 * planCount / actualCount 视为原始录入值予以保留。
 *
 * @author ocy
 */
public class DqRuleCrossTable
{
    /** 招生计划数指标编码 */
    private static final String CODE_PLAN_COUNT = "enroll.planCount";

    /** 实际录取数指标编码 */
    private static final String CODE_ACTUAL_COUNT = "enroll.actualCount";

    /** 计划完成率指标编码 */
    private static final String CODE_COMPLETE_RATE = "enroll.completeRate";

    /** 兜底容差（百分点）：库中未配 imp.crossTableTolerance 时使用 */
    private static final BigDecimal DEFAULT_TOLERANCE = new BigDecimal("1");

    /** 百分比基数 */
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /**
     * 规则编码（字典 eval_dq_rule 取值）
     *
     * @return cross_table
     */
    public String code()
    {
        return DqRuleCodes.CROSS_TABLE;
    }

    /**
     * 批级校验：跑完之后，已通过的行里凡是在三件套上对不上的，改判为不通过
     *
     * @param rows 本批解析出的全部行（与 verdicts 一一对应、同序）
     * @param verdicts 逐行校验结论；本方法就地改写其中的通过项
     * @param ctx 参照数据（提供容差参数）
     */
    public void checkBatch(List<RowRecord> rows, List<RowVerdict> verdicts, DqContext ctx)
    {
        if (rows == null || rows.isEmpty() || verdicts == null)return;

        BigDecimal tolerance = ctx.getCrossTableTolerance() == null
                ? DEFAULT_TOLERANCE
                : ctx.getCrossTableTolerance();

        // (专业编码|数据年份) → {指标编码 → 行下标}
        Map<String, Map<String, Integer>> groups = new HashMap<>();
        for (int i = 0; i < rows.size(); i++)
        {
            // 只看已经通过的行：没通过的行本身就要进 imp_error_row，
            // 再给它叠一条跨表错误只会让差异报告更难读（一行只记一条规则）
            if (!verdicts.get(i).isOk())continue;

            RowRecord row = rows.get(i);
            // 用枚举规则翻译出的规范编码 / 专业ID 分组：单元格里可能填的是中文名称，
            // 直接拿原文分组会把「软件工程」与「080902」当成两个专业，三件套就永远对不上
            String indicatorCode = row.getResolvedIndicatorCode();
            if (StringUtils.isEmpty(indicatorCode))indicatorCode = row.get(ImpTemplateColumns.INDICATOR_CODE);
            if (!isCrossTableIndicator(indicatorCode))continue;

            String groupKey = (row.getResolvedMajorId() == null
                    ? row.get(ImpTemplateColumns.MAJOR_CODE)
                    : String.valueOf(row.getResolvedMajorId())) + "|"
                    + row.get(ImpTemplateColumns.DATA_YEAR);
            groups.computeIfAbsent(groupKey, k -> new HashMap<>()).put(indicatorCode, i);
        }

        for (Map.Entry<String, Map<String, Integer>> group : groups.entrySet())
        {
            Map<String, Integer> byIndicator = group.getValue();
            Integer planIdx = byIndicator.get(CODE_PLAN_COUNT);
            Integer actualIdx = byIndicator.get(CODE_ACTUAL_COUNT);
            Integer rateIdx = byIndicator.get(CODE_COMPLETE_RATE);
            if (planIdx == null || actualIdx == null || rateIdx == null)continue;

            BigDecimal plan = NumberText.parse(rows.get(planIdx).get(ImpTemplateColumns.VALUE_NUM));
            BigDecimal actual = NumberText.parse(rows.get(actualIdx).get(ImpTemplateColumns.VALUE_NUM));
            BigDecimal rate = NumberText.parse(rows.get(rateIdx).get(ImpTemplateColumns.VALUE_NUM));
            if (plan == null || actual == null || rate == null)continue;

            // 计划数为 0 时完成率无意义（除零），不判
            if (plan.signum() == 0)continue;

            BigDecimal expected = actual.multiply(HUNDRED).divide(plan, 4, RoundingMode.HALF_UP);
            BigDecimal diff = rate.subtract(expected).abs();
            if (diff.compareTo(tolerance) <= 0)continue;

            RowRecord rateRow = rows.get(rateIdx);
            verdicts.set(rateIdx, RowVerdict.fail(rateRow, code(), StringUtils.format(
                    "跨表不一致：计划完成率 {} 与「实际录取数 {} ÷ 招生计划数 {}」算出的 {} 相差 {} 个百分点，"
                            + "超过容差 {}（参数 imp.crossTableTolerance）",
                    strip(rate), strip(actual), strip(plan), strip(expected), strip(diff), strip(tolerance))));
        }
    }

    /**
     * 是否属于参与跨表比对的指标
     *
     * @param indicatorCode 指标编码
     * @return true 表示属于招生三件套
     */
    private boolean isCrossTableIndicator(String indicatorCode)
    {
        return CODE_PLAN_COUNT.equals(indicatorCode)
                || CODE_ACTUAL_COUNT.equals(indicatorCode)
                || CODE_COMPLETE_RATE.equals(indicatorCode);
    }

    /**
     * 去掉数值尾部多余的 0，让错误提示里的数字好读（1.000000 → 1）
     *
     * @param value 数值
     * @return 展示用字符串
     */
    private String strip(BigDecimal value)
    {
        return value.stripTrailingZeros().toPlainString();
    }
}
