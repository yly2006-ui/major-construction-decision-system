package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 能力表五维低星提醒（BR-FILL-04，软提醒）
 *
 * <p>逐维比对自评档位与提醒线（参数 {@code ability.tipBelowStar}），
 * 低于提醒线的一维报一条，提示专业补充说明或佐证。
 *
 * <p><b>为什么是 WARN</b>：判据来自 {@code fill_ability_self.sys_tip_flag} 列注释
 * 「只提醒不拦截」。自评低分恰恰是这个系统想要的诚实反馈——
 * 能力表的设计目的就是让专业自己先看见差距（BR-FILL-04「系统初拟差距诊断，负责人确认」），
 * 若低分被拦下来，专业唯一理性的做法就是把档位都调到提醒线以上，
 * 这张表就彻底失去了诊断价值。黄标的作用是提醒「这里请写清楚为什么低、打算怎么补」，
 * 而不是「这里不许低」。
 *
 * <p>这条提醒与 {@code AbilityCompleteCheck} 的「说明非空」是一对：
 * 后者保证这一维有说明，前者保证低分维度有值得看的说明。
 *
 * <p>档位为 null 时本条跳过——那是 {@code AbilityCompleteCheck} 已经拦下的必填缺失，
 * 在提醒里再出现一次没有意义。
 *
 * @author ocy
 */
@Component
public class AbilityLowStarCheck implements FillCheck
{
    /** 五维中文名（dim_code → 中文），报错信息要用中文维度名不能甩 dim_code */
    private static final Map<String, String> DIM_NAMES = new LinkedHashMap<>();

    static
    {
        DIM_NAMES.put("faculty", "师资");
        DIM_NAMES.put("course", "课程");
        DIM_NAMES.put("training", "实训");
        DIM_NAMES.put("enterprise", "企业合作");
        DIM_NAMES.put("cost", "成本");
    }

    @Override
    public String code()
    {
        return CheckCodes.ABILITY_LOW_STAR;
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
        if (ctx.getAbilitySelves() == null)
        {
            return items;
        }
        for (FillAbilitySelf self : ctx.getAbilitySelves())
        {
            Integer anchorLevel = self.getAnchorLevel();
            if (anchorLevel == null || anchorLevel >= ctx.getTipBelowStar())
            {
                continue;
            }
            items.add(new FillCheckItem(code(), level(), StringUtils.format(
                    "{}：自评 {} 档，低于提醒线 {} 档，请补充说明或佐证",
                    dimLabel(self.getDimCode()), anchorLevel, ctx.getTipBelowStar()),
                    "ability:" + self.getDimCode()));
        }
        return items;
    }

    /** 报错信息里用中文维度名，不能用 dim_code —— 少量未知维度值退回原值，至少还能定位 */
    private String dimLabel(String dimCode)
    {
        if (StringUtils.isEmpty(dimCode))
        {
            return "未命名维度";
        }
        return DIM_NAMES.getOrDefault(dimCode, dimCode);
    }
}
