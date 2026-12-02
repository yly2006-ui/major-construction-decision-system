package com.ruoyi.sztb.imp.validate.impl;

import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.validate.DqContext;
import com.ruoyi.sztb.imp.validate.DqRule;
import com.ruoyi.sztb.imp.validate.DqRuleCodes;
import com.ruoyi.sztb.imp.validate.RowRecord;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;

/**
 * ③ 枚举校验（BR-DQ-02 的 enum，含原文要求的「专业编码匹配」）
 *
 * 把 Excel 里的**专业 / 指标**翻译成专业档案与指标字典里的记录 —— 模板里写的是编码或名称，
 * 不是 ID；这一步既做校验、也顺手把结果翻译成 ID，落 imp_row_data 时直接用。
 *
 * 2026-11-01 起本规则同时接受**中文名称**：甲方反馈模板里只剩 employ.matchRate 这类点号码，
 * 填表人看不出对应哪个指标。翻译规则集中在 {@link DqContext#matchMajor} /
 * {@link DqContext#matchIndicator}，本类只负责把结果写回行上、把失败说明抛出去。
 *
 * 三个刻意的判定：
 * 1. 已删除的专业 / 指标算「不存在」—— 不能往已逻辑删除的档案上挂数据；
 * 2. 名称**精确匹配**，不做模糊；重名时要求写成「名称（学院）」或在报错里列候选；
 * 3. 编码仍然优先，老模板一行都不用改。
 *
 * 识别结果写回 RowRecord 的 resolvedXxx 三个字段，供服务层落库取用。
 *
 * @author ocy
 */
public class DqRuleEnum implements DqRule
{
    @Override
    public String code()
    {
        return DqRuleCodes.ENUM;
    }

    @Override
    public String check(RowRecord row, DqContext ctx)
    {
        DqContext.Match major =
                ctx.matchMajor(row.get(ImpTemplateColumns.MAJOR_CODE));
        if (!major.isOk())return major.getMessage();

        DqContext.Match indicator =
                ctx.matchIndicator(row.get(ImpTemplateColumns.INDICATOR_CODE));
        if (!indicator.isOk())return indicator.getMessage();

        DimIndicator entity = ctx.getIndicatorByCode().get(indicator.getCode());
        if (entity == null)
            return "指标编码在指标字典中不存在或已删除：" + row.get(ImpTemplateColumns.INDICATOR_CODE);

        // 校验通过即回填识别结果：服务层落库时不再查库
        row.setResolvedMajorId(major.getId());
        row.setResolvedIndicatorId(entity.getIndicatorId());
        // 冗余列取库里的规范写法，而不是用户填的原文（中文名 / 大小写 / 空格差异在这里被抹平）
        row.setResolvedIndicatorCode(entity.getIndicatorCode());

        return null;
    }
}
