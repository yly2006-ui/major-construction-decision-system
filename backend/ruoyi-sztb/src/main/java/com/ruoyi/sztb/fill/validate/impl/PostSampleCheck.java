package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 岗位样本企业数校验（BR-FILL-03，软提醒）
 *
 * <p>逐岗位统计样本企业数（参数 {@code evidenceFloor.postSample}），不足则黄标。
 *
 * <p><b>为什么是 WARN 而不是 BLOCK</b>：这是本模块里唯一「不足仍可提交」的数量类校验，
 * 判据来自库表注释与需求原文——{@code fill_post_map.sample_ok_flag} 写「不足黄标」，
 * BR-FILL-03 原文写「不足黄色标记并影响评审证据分」。
 * 语义上样本企业是<b>证据充分度</b>的补强项而非成立要件：专业先交册子、后补调研是常态，
 * 若在这里卡死提交，专业为了凑够三家会随手拉三家不相关的企业来填，
 * 反而把「证据分」这个信号污染了。让它带着黄标进入评审，由专家判断证据是否够用，
 * 比在填报口一刀切更符合业务实际。
 *
 * <p>文案里带「将影响评审证据分」，是为了让专业负责人明白黄标不是可以忽略的提示——
 * 提交不会被拦，但分数会掉。
 *
 * @author ocy
 */
@Component
public class PostSampleCheck implements FillCheck
{
    @Override
    public String code()
    {
        return CheckCodes.POST_SAMPLE;
    }

    @Override
    public FillCheckLevel level()
    {
        return FillCheckLevel.WARN;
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
            List<FillPostEnterprise> ents = ctx.getPostEntsByPost() == null ? null
                    : ctx.getPostEntsByPost().get(post.getPostId());
            int count = ents == null ? 0 : ents.size();
            if (count < ctx.getPostSampleMin())
            {
                items.add(new FillCheckItem(code(), level(), StringUtils.format(
                        "{}：样本企业 {} 家，不足 {} 家，将影响评审证据分",
                        postName, count, ctx.getPostSampleMin()), "post:" + postName));
            }
        }
        return items;
    }

    /** 报错信息里用岗位名，不能用 ID —— 岗位名没填时退回行序，避免出现「post:null」这种定位串 */
    private String postLabel(FillPostMap post, int index)
    {
        return StringUtils.isEmpty(post.getPostName()) ? StringUtils.format("第 {} 个岗位", index)
                : post.getPostName();
    }
}
