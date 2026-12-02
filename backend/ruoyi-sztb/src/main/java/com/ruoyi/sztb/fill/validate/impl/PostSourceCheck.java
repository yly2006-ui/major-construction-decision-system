package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 岗位数据来源充分性校验（BR-FILL-03「证据充分」，硬校验）
 *
 * <p>岗位的来源是多选、以逗号分隔存在 {@code fill_post_map.source_flags} 里的。
 * 本规则把该字段拆开、去空白、去重，并且<b>只统计命中字典 {@code eval_post_source} 的值</b>，
 * 类别数不足下限（参数 {@code evidenceFloor.postSourceKinds}）即报错。
 *
 * <p><b>为什么要「只算子典内的值」</b>：脏值不能算作一类来源。
 * 若把 {@code enterprise_survey,enterpriseSurvey}（大小写错）当成两类，
 * 用户只要把同一个词敲两遍就绕过了这条校验，这条规则也就形同虚设。
 * 过滤掉非法值后计数只会更小，即「宁可少算不可多算」，与这条校验的初衷一致。
 *
 * <p><b>为什么是 BLOCK</b>：BR-FILL-03 把「≥2 类来源」定义为岗位需求判断成立的证据标准——
 * 只问了一家企业、或者只从招聘网站上扒了 JD，得出的岗位需求不足以支撑专业建设决策。
 * 参数化而非硬编码 2，是因为不同专业类别的证据标准可能分档。
 *
 * <p>报错只报「几类」，不逐条列出已填了哪几类：用户看一眼自己的多选框就知道，
 * 再复述一遍反而让这句提示变长。
 *
 * @author ocy
 */
@Component
public class PostSourceCheck implements FillCheck
{
    @Override
    public String code()
    {
        return CheckCodes.POST_SOURCE;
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
        if (ctx.getPosts() == null)
        {
            return items;
        }
        int index = 0;
        for (FillPostMap post : ctx.getPosts())
        {
            index++;
            String postName = postLabel(post, index);
            int kinds = countKinds(ctx, post.getSourceFlags());
            if (kinds < ctx.getPostSourceKinds())
            {
                items.add(new FillCheckItem(code(), level(), StringUtils.format(
                        "{}：数据来源 {} 类，至少需要 {} 类才算证据充分",
                        postName, kinds, ctx.getPostSourceKinds()), "post:" + postName));
            }
        }
        return items;
    }

    /** 统计有效来源类别数：拆逗号、去空白、去重、且只保留命中字典的值 */
    private int countKinds(FillCheckContext ctx, String sourceFlags)
    {
        if (StringUtils.isEmpty(sourceFlags))
        {
            return 0;
        }
        Set<String> kinds = new HashSet<>();
        for (String raw : sourceFlags.split(","))
        {
            String value = raw.trim();
            if (value.isEmpty() || ctx.getPostSources() == null
                    || !ctx.getPostSources().contains(value))
            {
                continue;
            }
            kinds.add(value);
        }
        return kinds.size();
    }

    /** 报错信息里用岗位名，不能用 ID —— 岗位名没填时退回行序，避免出现「post:null」这种定位串 */
    private String postLabel(FillPostMap post, int index)
    {
        return StringUtils.isEmpty(post.getPostName()) ? StringUtils.format("第 {} 个岗位", index)
                : post.getPostName();
    }
}
