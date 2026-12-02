package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 岗位图岗位清单非空校验（BR-FILL-03，硬校验）
 *
 * <p>这条规则只管一件事：岗位清单里至少有 1 个岗位。后面三条岗位规则
 * （{@code PostRequiredCheck} / {@code PostSourceCheck} / {@code PostSampleCheck}）都是逐岗位遍历的，
 * 清单为空时它们会安静地返回空列表——「没有岗位」在它们眼里等于「没有不合格的岗位」。
 * 所以需要这条独立规则把空清单这一情形显式报出来，否则用户可以一路提交到评审，
 * 交出一份岗位图为空的册子。
 *
 * <p><b>为什么是 BLOCK</b>：岗位图是「四图一表」里把产业需求翻译成人才需求的枢纽，
 * 下游的岗位→能力点→课程三级映射、能力表课程维度的缺口汇入都要从岗位出发。
 * 没有岗位，后面几张图全是悬空的，属于结构性缺失而非完善度问题。
 *
 * <p>定位串用 {@code post} 而不是 {@code post:xxx}：这条结论挂在整块岗位图卡片上，
 * 不对应任何一行。
 *
 * @author ocy
 */
@Component
public class PostExistsCheck implements FillCheck
{
    @Override
    public String code()
    {
        return CheckCodes.POST_EXISTS;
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
        if (ctx.getPosts() == null || ctx.getPosts().isEmpty())
        {
            items.add(new FillCheckItem(code(), level(),
                    "尚未填写任何核心岗位，岗位图至少需要 1 个岗位", "post"));
        }
        return items;
    }
}
