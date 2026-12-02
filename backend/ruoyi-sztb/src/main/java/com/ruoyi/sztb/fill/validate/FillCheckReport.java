package com.ruoyi.sztb.fill.validate;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 填报校验报告（模块 04）
 *
 * <p>硬校验结论与软提醒分开装：提交时只拦 {@link #blocks}，{@link #warns} 随成功响应一起返回，
 * 让前端在「提交成功」之后仍能把黄标贴出来。
 *
 * @author ocy
 */
@Data
public class FillCheckReport
{
    /** 硬校验未通过项——非空即不允许提交 */
    private List<FillCheckItem> blocks = new ArrayList<>();

    /** 软提醒项——永远不阻断提交 */
    private List<FillCheckItem> warns = new ArrayList<>();

    /**
     * 按级别收下一条结论
     *
     * @param item 校验结论
     */
    public void add(FillCheckItem item)
    {
        if (item == null)
        {
            return;
        }
        if (FillCheckLevel.BLOCK == item.getLevel())
        {
            blocks.add(item);
        }
        else
        {
            warns.add(item);
        }
    }

    /**
     * 批量收下结论
     *
     * @param items 校验结论
     */
    public void addAll(List<FillCheckItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return;
        }
        for (FillCheckItem item : items)
        {
            add(item);
        }
    }

    /**
     * 硬校验是否全部通过
     *
     * @return true 表示可以提交
     */
    public boolean passed()
    {
        return blocks.isEmpty();
    }

    /**
     * 取第一条硬校验失败的中文说明——提交被拦时返回给用户的就是它
     *
     * <p>只返第一条而不是拼接全部：前端会拿到完整的 blocks 列表自行渲染，
     * 响应 msg 里塞一长串反而看不清。这与模块 03 的 {@code RowVerdict} 同一口径。
     *
     * @return first block message，无失败项时返回 null
     */
    public String firstBlockMessage()
    {
        return blocks.isEmpty() ? null : blocks.get(0).getMessage();
    }
}
