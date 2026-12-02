package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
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
 * 产业图挂接链有效性校验（BR-FILL-01，硬校验）
 *
 * <p>逐条挂接链检查三件事：链本身是否存在且生效、切入环节是否选了、切入环节是否确实属于该链。
 * 前两条是「填没填」，第三条是「填得对不对」——第三条尤其重要：前端下拉是异步加载的，
 * 用户先选了 A 链的环节再回头把链改成 B 链时，残留的 link_id 仍是 A 链的，
 * 落库后产业图上就会出现一条「挂在 B 链下、却指向 A 链环节」的脏数据，
 * 后续 B 线做 COI 匹配和课程挂接会顺着这条脏数据串到别的产业上去。
 *
 * <p><b>为什么是 BLOCK</b>：链与环节是产业图的主键性归属，归属错了整张产业图的分析口径都错，
 * 不能靠评审环节人工发现。库表约束只保证 chain_id 非空，link_id 是 NULLABLE 的
 * （见 {@code fill_industry_map} 注释第 3 条），所以「环节必填」这条口径必须在提交校验里兜住。
 *
 * <p><b>口径说明</b>：一条链本身不成立时（不存在/已停用），只报「产业链不存在或已停用」，
 * 跳过该行的环节判断——链都没了，再说环节属不属于它没有意义，两条一起报只会淹没真正的病因。
 *
 * @author ocy
 */
@Component
public class IndustryChainValidCheck implements FillCheck
{
    @Override
    public String code()
    {
        return CheckCodes.INDUSTRY_CHAIN_VALID;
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
        Set<Long> activeChainIds = ctx.getActiveChainIds();
        for (FillIndustryMap map : ctx.getIndustryMaps())
        {
            String target = "industry:" + map.getSeqNo();
            String chainName = chainLabel(ctx, map);

            if (map.getChainId() == null || activeChainIds == null
                    || !activeChainIds.contains(map.getChainId()))
            {
                items.add(item(StringUtils.format("{}：产业链不存在或已停用", chainName), target));
                continue;
            }

            if (map.getLinkId() == null)
            {
                items.add(item(StringUtils.format("{}：切入环节未选择", chainName), target));
                continue;
            }

            Set<Long> linkIds = ctx.getLinkIdsByChain() == null ? null
                    : ctx.getLinkIdsByChain().get(map.getChainId());
            if (linkIds == null || !linkIds.contains(map.getLinkId()))
            {
                items.add(item(StringUtils.format("{}：切入环节不属于该链", chainName), target));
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
