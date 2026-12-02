package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 产业图链上证据企业校验（BR-FILL-02，硬校验）
 *
 * <p>逐条挂接链查两个口径：证据企业总数是否达到下限、其中龙头企业或龙头配套企业是否至少 1 家。
 * 前者证明这条链「调研过了」，后者证明这条链的产业定位「有权威锚点」——
 * 一条链只挂三家小微企业也能凑够数量，但撑不起专业建设对接该产业的论证。
 *
 * <p><b>为什么是 BLOCK</b>：这两个数是评审专家判断产业图可采信度的直接依据，
 * 数量不达标就是证据链不成立，与「样本企业不足只黄标」不同——
 * 样本企业不足仍可通过趋势研判等文字材料佐证，链上连证据企业都没有则无从谈起。
 * 阈值来自参数表（{@code evidenceFloor.chainEvidence} / {@code evidenceFloor.chainDragonMin}），
 * 不硬编码：这两个数随专业类别可能分档调整，写死在代码里改一次要发一次版。
 *
 * <p>数量与龙头是两条独立结论，都不过就报两条，让用户一次看到全部缺口，
 * 不必「改完数量再提交、又被龙头拦一次」。
 *
 * @author ocy
 */
@Component
public class IndustryEvidenceCheck implements FillCheck
{
    /** 龙头角色字典值（eval_ent_attr） */
    private static final String ROLE_DRAGON = "dragon";

    /** 龙头配套角色字典值（eval_ent_attr） */
    private static final String ROLE_DRAGON_SUPPORT = "dragon_support";

    @Override
    public String code()
    {
        return CheckCodes.INDUSTRY_EVIDENCE;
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

            List<FillIndustryEvidence> evidences = ctx.getEvidencesByMap() == null ? null
                    : ctx.getEvidencesByMap().get(map.getMapId());
            int total = evidences == null ? 0 : evidences.size();
            if (total < ctx.getChainEvidenceMin())
            {
                items.add(item(StringUtils.format("{}：证据企业 {} 家，至少需要 {} 家", chainName,
                        total, ctx.getChainEvidenceMin()), target));
            }

            int dragonCount = 0;
            if (evidences != null)
            {
                for (FillIndustryEvidence evidence : evidences)
                {
                    if (ROLE_DRAGON.equals(evidence.getEntRole())
                            || ROLE_DRAGON_SUPPORT.equals(evidence.getEntRole()))
                    {
                        dragonCount++;
                    }
                }
            }
            if (dragonCount < ctx.getChainDragonMin())
            {
                items.add(item(StringUtils.format("{}：缺少龙头企业或龙头配套企业，至少需要 {} 家",
                        chainName, ctx.getChainDragonMin()), target));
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
