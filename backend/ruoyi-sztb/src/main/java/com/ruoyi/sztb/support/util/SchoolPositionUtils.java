package com.ruoyi.sztb.support.util;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.ruoyi.common.utils.StringUtils;

/**
 * 学校切入位置（字典 {@code eval_school_position}）多值编解码（模块 04 · 产业图挂接行）
 *
 * <p><b>为什么存一行逗号串、不建子表</b>：证据企业挂在 {@code map_id} 上、不按切入位置拆，
 * 报表与审计也只读 {@code fill_industry_map.school_position} 这一列；建子表要连带改
 * VO / Mapper / 校验 / 审计五处，收益抵不上成本。同口径先例：{@code fill_post_map.source_flags}
 * （岗位数据来源多选，{@code PostSourceCheck} 逐段校验、{@code PostMapVo.sourceFlagList} 给前端）。
 *
 * <p><b>只在写入口归一</b>：新增（{@code insertMapRow}）、修改（{@code patchMapRow}）、
 * 同步保存三条落库路径都走 {@link #normalize(String)}，库里永远是「去空白、去空项、去重、
 * 按用户勾选顺序」的规范串；读路径用 {@link #split(String)} 拆回列表——老数据的单值
 * 天然就是长度为 1 的列表，不需要数据迁移。
 *
 * <p><b>拆分同时认中文逗号</b>：从文档里复制粘贴过来的值常常是中文逗号「，」而不是
 * 英文逗号「,」，若只认英文逗号，整串会被当成一个非法码值，报错文案还很难懂。
 *
 * @author ocy
 */
public final class SchoolPositionUtils
{
    /** 多值分隔符（英文逗号，与 {@code source_flags} 保持一致） */
    public static final String SEPARATOR = ",";

    /** 中文逗号：拆分时一并认，落库时统一成英文逗号 */
    private static final String FULL_WIDTH_COMMA = "，";

    /** 中文展示分隔符（标签拼接用：「产品设计、数字化运营」） */
    private static final String LABEL_SEPARATOR = "、";

    private static final String SPLIT_REGEX = "[" + SEPARATOR + FULL_WIDTH_COMMA + "]";

    private SchoolPositionUtils()
    {
    }

    /**
     * 拆成码值列表：去首尾空白、去空项、去重（保序）
     *
     * @param raw 库里的原始串（可空）
     * @return 码值列表，永不为 null；入参为空时返回空列表
     */
    public static List<String> split(String raw)
    {
        if (StringUtils.isEmpty(raw))
        {
            return new ArrayList<>();
        }
        Set<String> codes = new LinkedHashSet<>();
        for (String part : raw.split(SPLIT_REGEX))
        {
            String code = part == null ? null : part.trim();
            if (StringUtils.isNotEmpty(code))
            {
                codes.add(code);
            }
        }
        return new ArrayList<>(codes);
    }

    /**
     * 列表拼成规范串
     *
     * @param codes 码值列表（可空）
     * @return 逗号分隔串；列表为空时返回 {@code null}（让 MyBatis-Plus 跳过该列，不覆盖库里原值）
     */
    public static String join(List<String> codes)
    {
        if (codes == null || codes.isEmpty())
        {
            return null;
        }
        return String.join(SEPARATOR, codes);
    }

    /**
     * 归一：任意输入 → 规范串（写库前统一走这里）
     *
     * @param raw 入参里的原始串
     * @return 规范串；没有有效码值时返回 {@code null}
     */
    public static String normalize(String raw)
    {
        return join(split(raw));
    }

    /**
     * 码值列表 → 中文标签串（「产品设计、数字化运营」）
     *
     * @param codes 码值列表
     * @param labels 码值 → 中文标签（查不到时回落原码，见调用方）
     * @return 标签串；列表为空时返回 {@code null}
     */
    public static String labelJoin(List<String> codes, Map<String, String> labels)
    {
        if (codes == null || codes.isEmpty())
        {
            return null;
        }
        List<String> labelsInOrder = new ArrayList<>(codes.size());
        for (String code : codes)
        {
            String label = labels == null ? null : labels.get(code);
            labelsInOrder.add(StringUtils.isEmpty(label) ? code : label);
        }
        return String.join(LABEL_SEPARATOR, labelsInOrder);
    }
}
