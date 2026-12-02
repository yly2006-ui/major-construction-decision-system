package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.Arrays;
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
 * 岗位学历定位偏差提醒（BR-FILL-03，软提醒）
 *
 * <p>若岗位清单非空、且<b>全部</b>岗位的学历需求都落在「高中及以下 / 专科」两档，
 * 则这份册子的岗位画像指向的是专科及以下层次，与本科专业建设申报的定位可能不符，提醒复核。
 *
 * <p><b>为什么是 WARN</b>：判据来自 {@code fill_post_map.edu_warn_flag} 的列注释
 * 「软提醒不拦截」。这个信号本身不构成错误——确实存在本科专业面向专科层次岗位群的情况
 * （如工艺实施、现场运维类岗位在部分行业仍以专科为主），把这种情况一刀切拦下来，
 * 专业只能被迫把学历改高来通过校验，数据反而失真。让黄标留着，
 * 由评审专家结合产业实际判断，才是这条规则的正确用法。
 *
 * <p><b>为什么全部命中才提醒、且只报一条</b>：只要有一个岗位是本科及以上，
 * 说明专业对岗位层次的判断是有区分的，个把专科岗位属于正常分布，不打扰用户。
 * 报错时也只报一条并挂在整块岗位图卡片上——这是对整份册子定位的整体性质疑，
 * 不是某一个岗位的问题，逐岗位各报一条会让同一句提醒刷满整个页面。
 * （服务层会据本规则的取数口径把每个岗位的 {@code edu_warn_flag} 都置 1，
 * 那是为了让前端在行内也能显示黄点，与本规则返回的结论条数无关。）
 *
 * @author ocy
 */
@Component
public class PostEduWarnCheck implements FillCheck
{
    /** 低学历档字典值（eval_post_edu_req）——本科层次专业若岗位全落在这里，提示复核定位 */
    private static final Set<String> LOW_EDU_REQS = new HashSet<>(
            Arrays.asList("high_school", "college"));

    @Override
    public String code()
    {
        return CheckCodes.POST_EDU_WARN;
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
        if (ctx.getPosts() == null || ctx.getPosts().isEmpty())
        {
            return items;
        }
        for (FillPostMap post : ctx.getPosts())
        {
            if (!LOW_EDU_REQS.contains(post.getEduReq()))
            {
                // 只要有一个岗位是高学历档位，说明专业对岗位层次做了区分，不再提醒
                return items;
            }
        }
        items.add(new FillCheckItem(code(), level(), StringUtils.format(
                "全部 {} 个岗位的学历需求都是高中及以下或专科，请复核本科层次定位是否准确",
                ctx.getPosts().size()), "post"));
        return items;
    }
}
