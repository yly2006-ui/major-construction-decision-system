package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 岗位环节偏离提醒（BR-FILL-03，软提醒）
 *
 * <p>岗位的所属环节如果既不是本册子挂接链的切入环节、也不是其增长环节，
 * 说明这个岗位与册子声明的产业定位对不上，提醒专业确认岗位与产业方向是否匹配。
 *
 * <p><b>口径是设计决定（1.0 替代口径）</b>：需求原文要的是「岗位所属环节与学校切入位置（六分类）
 * 的语义匹配」，但库里只有 {@code fill_industry_map.school_position} 这个六分类值，
 * 没有「环节 → 六分类」的映射表，无法做真正的语义匹配。1.0 退一步取可实现的近似：
 * 拿岗位环节去比对册子自己的切入环节与增长环节这两个「锚点」，
 * 不对上就提醒。锚点对不上时这个岗位多半确实不在产业定位的主线上，
 * 但<u>锚点对得上也不代表一定匹配</u>——这个口径有假阴性，属于已知取舍，
 * 待映射表落地后替换为真正的语义匹配（已记入待确认清单）。
 *
 * <p>两处细节：{@code growth_link_id} 是 NOT NULL DEFAULT 0，<b>0 表示未选</b>而非 NULL，
 * 拿 0 去比对会让所有环节 0 的链都变成一个虚假锚点，必须排除；
 * 岗位环节为空时本条直接跳过——那是 {@code POST_REQUIRED} 已经在拦的必填缺失，
 * 在这里再黄标一次属于同一病因报两遍。
 *
 * <p><b>为什么是 WARN</b>：判据来自 {@code fill_post_map.bias_warn_flag} 列注释「软提醒，不卡提交」。
 * 并且如上所述，替代口径本身带假阴性，用它拦提交是不负责任的。
 *
 * @author ocy
 */
@Component
public class PostBiasWarnCheck implements FillCheck
{
    /** growth_link_id 未选的哨兵值（NOT NULL DEFAULT 0） */
    private static final long GROWTH_LINK_UNSET = 0L;

    @Override
    public String code()
    {
        return CheckCodes.POST_BIAS_WARN;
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

        Set<Long> anchors = new HashSet<>();
        if (ctx.getIndustryMaps() != null)
        {
            for (FillIndustryMap map : ctx.getIndustryMaps())
            {
                if (map.getLinkId() != null)
                {
                    anchors.add(map.getLinkId());
                }
                if (map.getGrowthLinkId() != null && map.getGrowthLinkId() != GROWTH_LINK_UNSET)
                {
                    anchors.add(map.getGrowthLinkId());
                }
            }
        }

        int index = 0;
        for (FillPostMap post : ctx.getPosts())
        {
            index++;
            if (post.getLinkId() == null || anchors.contains(post.getLinkId()))
            {
                continue;
            }
            String postName = postLabel(post, index);
            items.add(new FillCheckItem(code(), level(),
                    StringUtils.format("{}：所属环节既不是切入环节也不是增长环节，请确认岗位与产业定位是否匹配",
                            postName),
                    "post:" + postName));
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
