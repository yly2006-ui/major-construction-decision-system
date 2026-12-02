package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 产业图挂接链数量校验（「至少 2 条、不设上限」，硬校验）
 *
 * <p><b>口径变更（2026-10-12）</b>：原为「1 ≤ 条数 ≤ 2」，按项目老师要求改为
 * 「条数 ≥ 2，无上限」。上限整个取消——一个专业对接多少条产业链由专业按实际情况自主决定，
 * 不再有 2 条这条红线；相应地新增挂接时也不再拦（见 {@code IndustryMapServiceImpl#validateMap}）。
 *
 * <p><b>计数口径（2026-10-25）</b>：按<b>不同 chain_id 去重</b>计数，不再数挂接行数。
 * 起因是同日放开了「同一条链可挂多个切入环节」（参数 {@code fill.chainMultiLinkEnabled}）——
 * 同一链挂两行会让行数虚高，用行数判「至少 2 条」会被一个专业两条行轻松绕过。
 *
 * <p><b>下限为什么是 2 而不是 1</b>：一条链都没挂的产业图等于没填；只挂一条也刻画不出
 * 「专业对接产业面」这件事，而产业图是四图一表的入口组件，允许 0/1 条会让
 * 「未挂接阻断提交」这句需求失去落点。
 *
 * <p>本校验只管<b>去重后的链条数</b>。链是否存在/生效、切入环节是否属于该链另见
 * {@link IndustryChainValidCheck}——两者的 target 都是 industry，但归因完全不同：
 * 这里是「挂得不够」，那里是「挂得不对」，改法也不一样。
 *
 * @author ocy
 */
@Component
public class IndustryChainCountCheck implements FillCheck
{
    /** 一个专业至少对接 2 条产业链（上限已取消，见类注释的口径变更说明） */
    private static final int MIN_CHAIN = 2;

    @Override
    public String code()
    {
        return CheckCodes.INDUSTRY_CHAIN_COUNT;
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
        // 按「不同产业链」去重计数，不能数行数：2026-10-25 起允许同一条链挂多个切入环节
        // （参数 fill.chainMultiLinkEnabled），同一链挂两行会让行数虚高，
        // 把「至少 2 条产业链」这条红线直接绕过去。
        Set<Long> chainIds = new HashSet<>();
        if (ctx.getIndustryMaps() != null)
        {
            for (FillIndustryMap map : ctx.getIndustryMaps())
            {
                if (map.getChainId() != null)
                {
                    chainIds.add(map.getChainId());
                }
            }
        }
        int count = chainIds.size();
        if (count < MIN_CHAIN)
        {
            items.add(new FillCheckItem(code(), level(), StringUtils.format(
                    "产业图至少需要挂接 {} 条不同产业链，当前只挂了 {} 条", MIN_CHAIN, count), "industry"));
        }
        return items;
    }
}
