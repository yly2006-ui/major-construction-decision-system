package com.ruoyi.sztb.imp.validate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.ruoyi.sztb.imp.validate.impl.DqRuleCrossTable;
import com.ruoyi.sztb.imp.validate.impl.DqRuleEnum;
import com.ruoyi.sztb.imp.validate.impl.DqRuleFormat;
import com.ruoyi.sztb.imp.validate.impl.DqRuleRange;
import com.ruoyi.sztb.imp.validate.impl.DqRuleRequired;
import com.ruoyi.sztb.imp.validate.impl.DqRuleTimeliness;

/**
 * 数据质量校验引擎（模块 03 / T03-2，BR-DQ-02 的六类校验）
 *
 * 两个阶段：
 * 1. **逐行**跑 5 条行级规则，顺序即优先级，**一行只在第一条命中的规则上短路** ——
 *    因为 imp_error_row 只有一个 rule_code 列，一行踩多条时全记下来也落不进库；
 * 2. **批级**跑跨表一致规则，它要跨行比对同专业同年的招生三件套，
 *    只能等所有行都有了初步结论之后再做，命中就把那一行改判为不通过。
 *
 * 本类无状态、线程安全，规则实现都是单例，可以放心被并发导入共用。
 * 规则实例里**没有任何可变字段**，所以不需要每次新建。
 *
 * 关于「六类校验」的口径：BR-DQ-02 列的六类与实现类的对应关系是
 * <pre>
 *   专业编码匹配        → DqRuleEnum
 *   数值域校验          → DqRuleRange
 *   缺失行报告          → DqRuleRequired
 *   环比突变 &gt; 15%      → DqMutationCheck（**不在这条链上**，见下）
 *   跨表一致性          → DqRuleCrossTable
 *   时效性（数据年份）  → DqRuleTimeliness
 * </pre>
 * 另有 DqRuleFormat 打底（编码非空、年份 4 位），不属六类之列但排在链路最前。
 *
 * **六类至此全部落地**（环比突变 2026-09-29 补齐，口径见 DqMutationCheck 的类注释）。
 * 但切记 **DqMutationCheck 不在这条规则链上、也不由本类调用**：它命中之后
 * 行仍然算通过、照常落 imp_row_data，只是往差异报告里多记一条提醒。
 * 硬塞进 rowRules 会顺着本类「一行只在第一条命中的规则上短路」的规矩
 * 把 verdict 改写成失败 —— 真实的大幅波动就被挡在门外了。
 * 它由 ImpBatchServiceImpl#upload 在所有行都判完之后单独调用。
 *
 * @author ocy
 */
public class DqRuleEngine
{
    /** 行级规则，**顺序即优先级**：格式 → 必填 → 枚举 → 区间 → 时效 */
    private final List<DqRule> rowRules;

    /** 批级规则：跨表一致 */
    private final DqRuleCrossTable crossTableRule = new DqRuleCrossTable();

    /**
     * 构造引擎，装配默认的行级规则链
     */
    public DqRuleEngine()
    {
        this.rowRules = Collections.unmodifiableList(Arrays.asList(
                new DqRuleFormat(),
                new DqRuleRequired(),
                new DqRuleEnum(),
                new DqRuleRange(),
                new DqRuleTimeliness()));
    }

    /**
     * 校验整份模板
     *
     * @param rows 解析出的数据行（不含表头、不含空行）
     * @param ctx 参照数据（专业 / 指标 / 参数），由服务层预取
     * @return 与 rows 一一对应、同序的结论列表
     */
    public List<RowVerdict> validate(List<RowRecord> rows, DqContext ctx)
    {
        List<RowVerdict> verdicts = new ArrayList<>(rows.size());
        for (RowRecord row : rows)
        {
            verdicts.add(firstFailure(row, ctx));
        }
        crossTableRule.checkBatch(rows, verdicts, ctx);
        return verdicts;
    }

    /**
     * 逐行跑规则链，返回第一条命中的失败；全过则返回通过
     *
     * @param row 待校验的行
     * @param ctx 参照数据
     * @return 结论
     */
    private RowVerdict firstFailure(RowRecord row, DqContext ctx)
    {
        for (DqRule rule : rowRules)
        {
            String invalid = rule.check(row, ctx);
            if (invalid != null)return RowVerdict.fail(row, rule.code(), invalid);
        }
        return RowVerdict.pass(row);
    }
}
