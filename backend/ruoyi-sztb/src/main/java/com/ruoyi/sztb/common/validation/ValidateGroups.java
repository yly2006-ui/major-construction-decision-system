package com.ruoyi.sztb.common.validation;

import jakarta.validation.groups.Default;

/**
 * 校验分组标记（Bean Validation groups）
 *
 * <p><b>为什么需要分组</b>：一个 Bo 同时服务新增与修改时，两类请求的必填项不同。
 * 典型是「归属字段」——{@code assignId} / {@code expertId} / {@code majorId} / {@code batchId}
 * 在新增时必传（用来定位归属），但在修改时由服务端从库回填并禁止改动，
 * 前端只需传主键与要改的业务字段。
 *
 * <p>若在 Bo 上把这些字段一律标 {@code @NotNull}，{@code @Valid} 会先于 Service 执行并拦截，
 * 于是「服务端本来要丢弃的字段」变成了「前端必须传的字段」——
 * 前端只传主键 + 业务字段时必返 500，即「必传但被丢弃」的契约矛盾。
 *
 * <p><b>用法</b>：
 * <pre>{@code
 * // Bo：只对新增生效
 * @NotNull(message = "评审任务ID不能为空", groups = ValidateGroups.Create.class)
 * private Long assignId;
 *
 * // Controller：新增走 Create 组，修改走 Update 组
 * public R<...> add(@RequestBody @Validated(ValidateGroups.Create.class) XxxBo bo)
 * public R<...> edit(@RequestBody @Validated(ValidateGroups.Update.class) XxxBo bo)
 * }</pre>
 *
 * <p><b>为什么要 {@code extends Default}</b>：Bean Validation 里「不写 groups 的约束」
 * 属于 {@code Default} 组。{@code @Validated(Create.class)} 只会校验 {@code Create} 组，
 * {@code Default} 组的约束（如各处 {@code @Size} 长度上限）会被<b>整体跳过</b>——
 * 这样一来只标了归属字段的必填分组，反而把长度校验弄丢了。
 * 让 {@link Create} / {@link Update} 继承 {@code Default}，两个分组就都覆盖到：
 * 走 {@code @Validated(Create.class)} 时实际校验 {@code Create + Default}。
 *
 * <p>注意用 {@code @Validated(组.class)} 而非 {@code @Valid}：
 * 不指定组时只校验 {@code Default}，标了 {@code Create}/{@code Update} 的约束会被跳过，等于没写。
 *
 * @author yly
 */
public final class ValidateGroups
{
    private ValidateGroups()
    {
    }

    /** 新增场景：主键留空、归属字段必传（同时覆盖 Default 组，保留长度等通用约束） */
    public interface Create extends Default
    {
    }

    /** 修改场景：主键必传、归属字段不接受传值（同时覆盖 Default 组，保留长度等通用约束） */
    public interface Update extends Default
    {
    }
}
