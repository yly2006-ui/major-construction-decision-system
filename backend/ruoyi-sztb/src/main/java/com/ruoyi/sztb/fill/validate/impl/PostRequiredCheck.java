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
 * 岗位必填项校验（BR-FILL-03，硬校验）
 *
 * <p>逐岗位检查五项：所属产业链、所属环节、学历需求、典型工作任务，
 * 以及最关键的「所属产业链必须是本册子已挂接的链」。
 *
 * <p><b>「所属链必须是已挂接链」为什么单列一条</b>：{@code fill_post_map.chain_id} 是
 * 普通外键式字段，指向产业库的任意一条链，数据库层面拦不住用户把岗位挂到一条
 * 产业图里根本没申报的链上。放任这种情况，册子里就会出现「岗位归属链 ⊄ 册子挂接链」，
 * 下游按链汇总（每链需要多少岗位、能力点覆盖到哪条链）时这些岗位会凭空消失，
 * 而用户在页面上明明看得见它。这条校验把归属关系在提交前就锁死在本册子范围内。
 *
 * <p><b>为什么是 BLOCK</b>：这五项全是岗位的归属与定义字段，缺一项这条岗位行就不成立，
 * 不是「质量差一点」而是「这条数据是坏的」，只能改不能放过。
 * 库表把 chain_id / link_id / edu_req 都建成了 NULLABLE（见 {@code fill_post_map} 注释第 2 条），
 * 因此必填口径只能在提交校验这一层兜。
 *
 * <p>逐项独立判断、不短路：一个岗位同时没填环节又没填工作任务时两条都报，
 * 让用户在岗位上一次性补完，而不是改一条提交一次。
 *
 * @author ocy
 */
@Component
public class PostRequiredCheck implements FillCheck
{
    @Override
    public String code()
    {
        return CheckCodes.POST_REQUIRED;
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

        Set<Long> attachedChainIds = new HashSet<>();
        if (ctx.getIndustryMaps() != null)
        {
            for (FillIndustryMap map : ctx.getIndustryMaps())
            {
                if (map.getChainId() != null)
                {
                    attachedChainIds.add(map.getChainId());
                }
            }
        }

        int index = 0;
        for (FillPostMap post : ctx.getPosts())
        {
            index++;
            String postName = postLabel(post, index);
            String target = "post:" + postName;

            if (post.getChainId() == null)
            {
                items.add(item(StringUtils.format("{}：未选择所属产业链", postName), target));
            }
            else if (!attachedChainIds.contains(post.getChainId()))
            {
                items.add(item(StringUtils.format("{}：所属产业链必须是本册子已挂接的链", postName), target));
            }

            if (post.getLinkId() == null)
            {
                items.add(item(StringUtils.format("{}：未选择所属环节", postName), target));
            }

            if (StringUtils.isEmpty(post.getEduReq())
                    || ctx.getPostEduReqs() == null
                    || !ctx.getPostEduReqs().contains(post.getEduReq()))
            {
                items.add(item(StringUtils.format("{}：学历需求未选择或取值非法", postName), target));
            }

            if (StringUtils.isEmpty(post.getPostTaskDesc()))
            {
                items.add(item(StringUtils.format("{}：典型工作任务未填写", postName), target));
            }
        }
        return items;
    }

    private FillCheckItem item(String message, String target)
    {
        return new FillCheckItem(code(), level(), message, target);
    }

    /** 报错信息里用岗位名，不能用 ID —— 岗位名没填时退回行序，避免出现「post:null」这种定位串 */
    private String postLabel(FillPostMap post, int index)
    {
        return StringUtils.isEmpty(post.getPostName()) ? StringUtils.format("第 {} 个岗位", index)
                : post.getPostName();
    }
}
