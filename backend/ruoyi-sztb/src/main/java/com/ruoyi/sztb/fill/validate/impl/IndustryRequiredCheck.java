package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;
import com.ruoyi.sztb.support.util.SchoolPositionUtils;

/**
 * 产业图必填项校验（BR-FILL-01，硬校验）
 *
 * <p>逐条挂接链检查：学校切入位置（六分类<b>多选</b>，至少选一个且每一项都须命中字典）、
 * 三年趋势研判（非空且 ≤500 字）、信息来源类型（非空且须命中字典）。
 *
 * <p>500 字上限与 {@code fill_industry_map.trend_text varchar(500)} 对齐——
 * 校验不放行超过列长，否则落库时会被 MySQL 截断或报错，用户看到的是数据莫名丢失。
 *
 * @author ocy
 */
@Component
public class IndustryRequiredCheck implements FillCheck
{
    /** 与 trend_text 列长对齐（BR-FILL-01「≤500 字」） */
    private static final int TREND_TEXT_MAX = 500;

    @Override
    public String code()
    {
        return CheckCodes.INDUSTRY_REQUIRED;
    }

    @Override
    public FillCheckLevel level()
    {
        return FillCheckLevel.BLOCK;
    }

    @Override
    public List<FillCheckItem> check(FillCheckContext ctx)
    {
        List<FillCheckItem> items = new ArrayList<>();
        if (ctx.getIndustryMaps() == null)
        {
            return items;
        }
        for (FillIndustryMap map : ctx.getIndustryMaps())
        {
            String target = "industry:" + map.getSeqNo();
            String chainName = chainLabel(ctx, map);

            // 切入位置是多选（逗号串）：拆分后逐项判空、逐项命中字典，
            // 只判整串会导致「intelligent_mfg,bogus」这种半合法值蒙混过关
            List<String> positions = SchoolPositionUtils.split(map.getSchoolPosition());
            if (positions.isEmpty())
            {
                items.add(item(StringUtils.format("{}：学校切入位置未选择", chainName), target));
            }
            else
            {
                List<String> illegal = positions.stream()
                        .filter(position -> !ctx.getSchoolPositions().contains(position))
                        .collect(Collectors.toList());
                if (!illegal.isEmpty())
                {
                    items.add(item(StringUtils.format("{}：学校切入位置取值非法（{}）", chainName,
                            String.join(",", illegal)), target));
                }
            }

            if (StringUtils.isEmpty(map.getTrendText()))
            {
                items.add(item(StringUtils.format("{}：三年产业趋势研判未填写", chainName), target));
            }
            else if (map.getTrendText().length() > TREND_TEXT_MAX)
            {
                items.add(item(StringUtils.format("{}：三年产业趋势研判 {} 字，超出 {} 字上限",
                        chainName, map.getTrendText().length(), TREND_TEXT_MAX), target));
            }

            if (StringUtils.isEmpty(map.getTrendSource()))
            {
                items.add(item(StringUtils.format("{}：趋势研判的信息来源类型未选择", chainName), target));
            }
            else if (!ctx.getTrendSources().contains(map.getTrendSource()))
            {
                items.add(item(StringUtils.format("{}：信息来源类型取值非法（{}）", chainName,
                        map.getTrendSource()), target));
            }
        }
        return items;
    }

    private FillCheckItem item(String message, String target)
    {
        return new FillCheckItem(code(), level(), message, target);
    }

    /** 报错信息里用链名，不能用 ID —— 用户看不懂 chainId=7 是哪条链 */
    private String chainLabel(FillCheckContext ctx, FillIndustryMap map)
    {
        String name = ctx.getChainNames() == null ? null : ctx.getChainNames().get(map.getChainId());
        return StringUtils.isEmpty(name) ? StringUtils.format("第 {} 条链", map.getSeqNo()) : name;
    }
}
