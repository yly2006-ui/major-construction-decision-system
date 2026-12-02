package com.ruoyi.sztb.fill.validate;

import java.util.List;

/**
 * 填报校验规则（模块 04）
 *
 * <p>实现类一律是无状态单例（Spring {@code @Component}），只读上下文、不写库、不改上下文，
 * 因此同一份 {@link FillCheckContext} 可以被全部规则安全共享。
 *
 * <p><b>为什么不复用模块 03 的 DqRuleEngine</b>：那个引擎的契约是「一行一结论、遇错即返」
 * （{@code RowVerdict} 与 Excel 行 1:1，{@code imp_error_row.rule_code} 只存得下一个码）。
 * 填报校验要的是「一次报全部不通过项」且「硬校验与软提醒并存」，契约对不上，
 * 复用只会把两边都拧变形。这里沿用它的<b>模式</b>（code 常量类 + 无状态规则 + 引擎装配链），
 * 但接口各写各的。
 *
 * @author ocy
 */
public interface FillCheck
{
    /**
     * 校验码，见 {@link CheckCodes}
     *
     * @return 校验码
     */
    String code();

    /**
     * 结论级别——决定本规则被归入 blocks 还是 warns
     *
     * @return 级别
     */
    FillCheckLevel level();

    /**
     * 执行校验
     *
     * <p>返回空列表表示通过。可以返回多条——同一条规则在多个对象上失败时
     * （比如 3 个岗位都没填学历）要逐个报出来，让前端能把黄标贴到每一行上。
     *
     * @param ctx 已装配的上下文
     * @return 未通过项，通过则返回空列表（不要返回 null）
     */
    List<FillCheckItem> check(FillCheckContext ctx);
}
