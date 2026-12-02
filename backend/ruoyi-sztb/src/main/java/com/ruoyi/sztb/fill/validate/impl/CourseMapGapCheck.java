package com.ruoyi.sztb.fill.validate.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillPostCourseMap;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheck;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;

/**
 * 岗位→能力点→课程三级映射的支撑程度校验（BR-FILL-03，硬校验）
 *
 * <p>逐行检查两件事：支撑程度取值是否命中字典 {@code fill_support_level}（强/中/缺）、
 * 支撑程度为「缺」时缺口动作是否填了。
 *
 * <p><b>「缺口动作必填」为什么是硬校验</b>：表里有 {@code is_gap_flag} 派生列，
 * 支撑程度为「缺」的行会自动汇入能力表的课程维度，作为该专业的差距诊断输入。
 * 一条「缺」若没有写清楚打算怎么补（引课、改课、共建实训、还是外聘），
 * 在能力表里就只是一句「缺」，评审专家既看不出专业的判断依据，也看不出补救路径——
 * 缺口动作才是「缺」这个结论的落地内容。库表没有约束它（{@code gap_action} 是普通可空列），
 * 因此必须在提交校验里兜住。
 *
 * <p>定位串用 {@code courseMap:{postId}}：三级映射在页面上是按岗位分块展示的，
 * 前端按岗位把红标贴在整块映射表上，而不是某一行——同一条结论可能对应多行。
 * 报错里则用能力点名（快照名优先）而不是 cap_id，
 * 因为专业自填的能力点（{@code source_type=manual}）根本没有 ID 可言。
 *
 * @author ocy
 */
@Component
public class CourseMapGapCheck implements FillCheck
{
    /** 支撑程度「缺」的字典值（fill_support_level） */
    private static final String SUPPORT_GAP = "gap";

    @Override
    public String code()
    {
        return CheckCodes.COURSE_MAP_GAP;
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
        if (ctx.getCourseMapsByPost() == null)
        {
            return items;
        }
        for (Map.Entry<Long, List<FillPostCourseMap>> entry : ctx.getCourseMapsByPost().entrySet())
        {
            if (entry.getValue() == null)
            {
                continue;
            }
            String target = "courseMap:" + entry.getKey();
            for (FillPostCourseMap row : entry.getValue())
            {
                String capName = capLabel(row);
                if (StringUtils.isEmpty(row.getSupportLevel())
                        || ctx.getSupportLevels() == null
                        || !ctx.getSupportLevels().contains(row.getSupportLevel()))
                {
                    items.add(item(StringUtils.format("{}：支撑程度未选择或取值非法", capName), target));
                    continue;
                }
                if (SUPPORT_GAP.equals(row.getSupportLevel())
                        && StringUtils.isEmpty(row.getGapAction()))
                {
                    items.add(item(StringUtils.format("{}：支撑程度为「缺」时必须填写缺口动作", capName),
                            target));
                }
            }
        }
        return items;
    }

    private FillCheckItem item(String message, String target)
    {
        return new FillCheckItem(code(), level(), message, target);
    }

    /** 报错信息里用能力点名，不能用 ID —— 专业自填的能力点未必有 ID，快照名才是用户认得的那个 */
    private String capLabel(FillPostCourseMap row)
    {
        return StringUtils.isEmpty(row.getCapNameSnap()) ? "能力点#" + row.getCapId()
                : row.getCapNameSnap();
    }
}
