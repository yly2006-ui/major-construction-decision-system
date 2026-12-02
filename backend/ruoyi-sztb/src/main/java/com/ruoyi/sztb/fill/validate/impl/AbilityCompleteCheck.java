package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 能力表五维自评完整性校验（BR-FILL-04，硬校验）
 *
 * <p>两层检查：整表层面看五维（师资/课程/实训/企业合作/成本）是否齐全；
 * 逐维层面看自评档位是否在 1-5 之间、量表版本是否留痕、结构化说明是否写了。
 *
 * <p><b>为什么五维齐全要单独报一条</b>：缺维是整表的结构性缺失，
 * 只报「师资档位不合法」这类逐维问题会让用户以为补完这几维就好了，
 * 而实际上没填的那几维根本不会出现在逐维检查里（没有行就没有问题）。
 * 所以缺维单独汇总成一条，把「少了哪几维」一次说全。
 *
 * <p><b>量表版本为什么必须留痕</b>：BR-DICT-05 要求量表版本化——
 * 自评与校评共用量表但版本可以不同（见 {@code fill_ability_self} 约束 2）。
 * 不存版本，日后换一版锚点量表就无法复算当时的评分，历史册子会变成不可解释的数据。
 * 这条是数据可追溯性要求，不是填写完整度要求，所以只能 BLOCK。
 *
 * <p><b>为什么是 BLOCK</b>：能力表回答「这个专业能不能做成」，是四图一表的收口结论，
 * 五维缺一维、档位越界或没有说明，这个结论就没有依据，评审时无法采信。
 *
 * <p>维度名走本类内置的中文映射而不是回查字典：报错文案是要直接展示给专业负责人的，
 * 而字典表在上下文里只装配了值集合、没有值→名的映射，为了一句文案再查一次库不值当。
 *
 * @author ocy
 */
@Component
public class AbilityCompleteCheck implements FillCheck
{
    /** 自评档位下界 */
    private static final int ANCHOR_MIN = 1;

    /** 自评档位上界 */
    private static final int ANCHOR_MAX = 5;

    /** 五维中文名，按页面展示顺序排（dim_code → 中文），报错信息要用中文维度名不能甩 dim_code */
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
        return CheckCodes.ABILITY_COMPLETE;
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
        List<FillAbilitySelf> selves = ctx.getAbilitySelves() == null
                ? new ArrayList<>() : ctx.getAbilitySelves();

        Set<String> filled = new HashSet<>();
        for (FillAbilitySelf self : selves)
        {
            if (StringUtils.isNotEmpty(self.getDimCode()))
            {
                filled.add(self.getDimCode());
            }
        }

        String missing = missingDims(ctx, filled);
        if (StringUtils.isNotEmpty(missing))
        {
            items.add(new FillCheckItem(code(), level(),
                    StringUtils.format("能力表五维未填齐，缺少：{}", missing), "ability"));
        }

        for (FillAbilitySelf self : selves)
        {
            String dimName = dimLabel(self.getDimCode());
            String target = "ability:" + self.getDimCode();

            if (self.getAnchorLevel() == null || self.getAnchorLevel() < ANCHOR_MIN
                    || self.getAnchorLevel() > ANCHOR_MAX)
            {
                items.add(new FillCheckItem(code(), level(),
                        StringUtils.format("{}：自评档位必须在 {}-{} 之间", dimName, ANCHOR_MIN, ANCHOR_MAX),
                        target));
            }
            if (StringUtils.isEmpty(self.getScaleVersion()))
            {
                items.add(new FillCheckItem(code(), level(),
                        StringUtils.format("{}：量表版本缺失", dimName), target));
            }
            if (StringUtils.isEmpty(self.getDescText()))
            {
                items.add(new FillCheckItem(code(), level(),
                        StringUtils.format("{}：未填写结构化说明", dimName), target));
            }
        }
        return items;
    }

    /** 取「字典里有、但一行都没填」的维度中文名，按五维固定顺序拼好；字典里出现的未知维度值追加在后 */
    private String missingDims(FillCheckContext ctx, Set<String> filled)
    {
        if (ctx.getAbilityDims() == null || ctx.getAbilityDims().isEmpty())
        {
            return null;
        }
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, String> dim : DIM_NAMES.entrySet())
        {
            if (ctx.getAbilityDims().contains(dim.getKey()) && !filled.contains(dim.getKey()))
            {
                missing.add(dim.getValue());
            }
        }
        for (String dim : ctx.getAbilityDims())
        {
            if (!DIM_NAMES.containsKey(dim) && !filled.contains(dim))
            {
                missing.add(dim);
            }
        }
        return missing.isEmpty() ? null : String.join("、", missing);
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
