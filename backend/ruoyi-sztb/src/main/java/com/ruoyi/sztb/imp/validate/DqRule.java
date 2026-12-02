package com.ruoyi.sztb.imp.validate;

/**
 * 行级数据质量校验规则（模块 03 / T03-2、BR-DQ-02）
 *
 * 一条规则只回答「这一行为什么不行」，不做落库、不记状态、不互相调用。
 * 批级规则（跨表一致）不是本接口的实现，见 DqRuleCrossTable。
 *
 * 实现类必须**无状态**且线程安全：引擎把它们当单例复用，整份模板共用同一批实例。
 *
 * @author ocy
 */
public interface DqRule
{
    /**
     * 规则编码（字典 eval_dq_rule 取值，见 DqRuleCodes）
     *
     * @return 规则编码
     */
    String code();

    /**
     * 校验一行
     *
     * @param row 待校验的行
     * @param ctx 参照数据（专业 / 指标 / 参数），只读
     * @return 不通过的原因（中文，可直接展示给用户）；通过返回 null
     */
    String check(RowRecord row, DqContext ctx);
}
