package com.ruoyi.sztb.imp.validate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.domain.vo.ImpMutationWarnVo;
import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.parse.NumberText;

/**
 * ④ 环比突变校验（BR-DQ-02 的「环比突变 &gt; 15% 人工复核勾选」，六类校验之六）
 *
 * <b>这是六类里唯一「命中不算失败」的一条。</b>招生计划、就业率这类指标一年掉 15%
 * 可能正是要报的事实，把它判成失败行会把真数据挡在门外。所以它刻意
 * <b>不实现 {@link DqRule}</b>（那条链的产物是 imp_error_row，行不进库），
 * 也不改写 {@link RowVerdict} —— 它只往差异报告塞一块提醒，行照常落 imp_row_data，
 * 由教务处看完提醒自己决定确认入库还是驳回重传。需求里的「人工复核勾选」
 * 就落在这一步：勾的是差异确认，不是行级状态。
 *
 * <b>基准取「同专业 + 同指标 + 同维度 + 上一数据年份」的值</b>（口径 2026-09-29 拍板）：
 * <ul>
 *   <li><b>本批自己的行也算基准</b> —— 招生 5 年 / 就业 3 年是同一份模板一次传上来的，
 *       2025 的上一期 2024 通常就在本批里，不查库也能判；</li>
 *   <li>本批没有的（最早那个年份、或分批导入）再取库里<b>已入库</b>（status='stored'）的行，
 *       由服务层预先取好传进来。</li>
 * </ul>
 * 基准<b>不按学年 / 数据类型过滤</b>：data_year 是绝对年份（2025 就是 2025 年），
 * 上一期数据哪怕是上一学年导进来的，也仍是上一期。这与 BR-DQ-02 的查重口径不同 ——
 * 查重问的是「这批数据进没进过库」，这里问的是「这个值上一年是多少」。
 *
 * <b>判不了就不判</b>（宁可漏报不可误报）：上一期取不到、上一期为 0（除零无意义）、
 * 本期只有文本值没有数值、专业或指标没识别出来 —— 任一情况都跳过。
 * 上一期为负数时按绝对值当分母，避免变动方向被符号吃掉。
 *
 * 与 {@link DqRuleCrossTable} 一样是批级规则：本类无状态、线程安全，
 * 每次导入 new 一个即可，基准在内存里比对，不逐行查库。
 *
 * @author ocy
 */
public class DqMutationCheck
{
    /**
     * 兜底阈值（%）：库中未配 imp.mutationThreshold 时使用
     *
     * 需求原文就是 15%，这里与 {@link DqRuleCrossTable} 的容差一样
     * 做成「取不到参数回退默认值」，改阈值不必发版。
     */
    public static final BigDecimal DEFAULT_THRESHOLD = new BigDecimal("15");

    /** 百分比基数 */
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /** 变动幅度的展示精度（百分数小数位） */
    private static final int RATE_SCALE = 2;

    /**
     * 拼基准键（与 uk_imp_row 去掉 import_id 后的四元组一致）
     *
     * 服务层取库里的基准值时也要用同一套拼法，故公开。
     *
     * @param majorId 专业ID
     * @param indicatorId 指标ID
     * @param dataYear 数据年份
     * @param dimKey 维度键，可为 null
     * @return 比对用字符串键
     */
    public static String keyOf(Long majorId, Long indicatorId, Integer dataYear, String dimKey)
    {
        return majorId + "|" + indicatorId + "|" + dataYear + "|"
                + (StringUtils.isEmpty(dimKey) ? "" : dimKey);
    }

    /**
     * 逐行比对上一数据年份，收集超阈值提醒
     *
     * @param passed 本批**通过**的行（没通过的行不进 imp_row_data，谈不上本期值）
     * @param storedBaseline 库中已入库的基准值：{@link #keyOf} → 数值（服务层预先取好，可为空）
     * @param threshold 突变阈值（%）；null 时用 {@link #DEFAULT_THRESHOLD}
     * @return 提醒列表，按源文件行号顺序；无命中返回空列表
     */
    public List<ImpMutationWarnVo> check(List<RowVerdict> passed, Map<String, BigDecimal> storedBaseline,
            BigDecimal threshold)
    {
        if (passed == null || passed.isEmpty())return Collections.emptyList();

        BigDecimal limit = threshold == null ? DEFAULT_THRESHOLD : threshold;

        // 基准 = 库中已入库的值 + 本批自己的行。两者不会撞键：撞了的话
        // findKeyConflicts 已经按 BR-DQ-02 把整批拒掉了，走不到这里。
        Map<String, BigDecimal> baseline = new LinkedHashMap<>();
        if (storedBaseline != null)baseline.putAll(storedBaseline);
        for (RowVerdict verdict : passed)
        {
            RowRecord row = verdict.getRow();
            Integer dataYear = dataYear(row);
            if (row.getResolvedMajorId() == null || row.getResolvedIndicatorId() == null
                    || dataYear == null)
                continue;
            baseline.putIfAbsent(keyOf(row.getResolvedMajorId(), row.getResolvedIndicatorId(), dataYear,
                    row.get(ImpTemplateColumns.DIM_KEY)), NumberText.parse(row.get(ImpTemplateColumns.VALUE_NUM)));
        }

        List<ImpMutationWarnVo> warnings = new ArrayList<>();
        for (RowVerdict verdict : passed)
        {
            ImpMutationWarnVo warning = checkRow(verdict.getRow(), baseline, limit);
            if (warning != null)warnings.add(warning);
        }
        return warnings;
    }

    /**
     * 判一行是否环比突变
     *
     * @param row 本期的行
     * @param baseline 基准表
     * @param limit 阈值（%）
     * @return 命中返回提醒，否则返回 null
     */
    private ImpMutationWarnVo checkRow(RowRecord row, Map<String, BigDecimal> baseline, BigDecimal limit)
    {
        Long majorId = row.getResolvedMajorId();
        Long indicatorId = row.getResolvedIndicatorId();
        Integer dataYear = dataYear(row);
        if (majorId == null || indicatorId == null || dataYear == null)return null;

        BigDecimal current = NumberText.parse(row.get(ImpTemplateColumns.VALUE_NUM));
        if (current == null)return null;

        Integer baselineYear = dataYear - 1;
        String dimKey = row.get(ImpTemplateColumns.DIM_KEY);
        BigDecimal previous = baseline.get(keyOf(majorId, indicatorId, baselineYear, dimKey));
        // 上一期取不到（最早那个年份 / 分批导入还没传上一期）就不判
        if (previous == null)return null;
        // 上一期为 0 时变动率无意义（除零），不判
        if (previous.signum() == 0)return null;

        BigDecimal changeRate = current.subtract(previous).abs()
                .multiply(HUNDRED)
                .divide(previous.abs(), RATE_SCALE, RoundingMode.HALF_UP);
        if (changeRate.compareTo(limit) <= 0)return null;

        ImpMutationWarnVo warning = new ImpMutationWarnVo();
        warning.setSourceRowNo(row.getRowNo());
        warning.setMajorCode(row.get(ImpTemplateColumns.MAJOR_CODE));
        warning.setMajorId(majorId);
        warning.setIndicatorCode(row.getResolvedIndicatorCode());
        warning.setDataYear(dataYear);
        warning.setDimKey(StringUtils.isEmpty(dimKey) ? "" : dimKey);
        warning.setValueNum(current);
        warning.setBaselineYear(baselineYear);
        warning.setBaselineValue(previous);
        warning.setChangeRate(changeRate);
        warning.setThreshold(limit);
        warning.setMessage(StringUtils.format(
                "第 {} 行：专业 {} 指标 {} 的 {} 年为 {}，较 {} 年的 {} 变动 {}%（超过阈值 {}%），请人工复核",
                row.getRowNo(), row.get(ImpTemplateColumns.MAJOR_CODE),
                row.getResolvedIndicatorCode(), dataYear, strip(current), baselineYear,
                strip(previous), strip(changeRate), strip(limit)));
        return warning;
    }

    /**
     * 取行的数据年份
     *
     * @param row 行
     * @return 年份；缺失或非数字返回 null（此时跳过，不误杀）
     */
    private Integer dataYear(RowRecord row)
    {
        String text = row.get(ImpTemplateColumns.DATA_YEAR);
        if (StringUtils.isEmpty(text))return null;
        try
        {
            return Integer.valueOf(text);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    /**
     * 去掉数值尾部多余的 0，让提醒里的数字好读（1.000000 → 1）
     *
     * @param value 数值
     * @return 展示用字符串
     */
    private String strip(BigDecimal value)
    {
        return value.stripTrailingZeros().toPlainString();
    }
}
