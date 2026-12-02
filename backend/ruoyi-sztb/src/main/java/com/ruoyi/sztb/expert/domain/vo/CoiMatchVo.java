package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 冲突自动匹配结果
 *
 * 匹配左右两侧分别是：
 * <ul>
 *   <li>左侧：专家的企业关系 {@code eval_expert_relation}（任职/兼职/持股/合作）；</li>
 *   <li>右侧：被评专业的产业图链上证据企业 {@code fill_industry_evidence}
 *       （经 {@code fill_industry_map} 按提报册关联，A 线表·只读）。</li>
 * </ul>
 *
 * 命中优先级：同一家企业（ent_id 相等，业务上等价于统一社会信用代码精确） &gt; 企业名称完全相同 &gt; 曾用名完全相同。三档均为精确比对。
 *
 * @author yly
 */
@Schema(description = "COI 冲突自动匹配结果")
@Getter
@Setter
@NoArgsConstructor
public class CoiMatchVo
{
    /** 是否命中 */
    @Schema(description = "是否命中冲突", example = "true")
    private boolean hit;

    /** 匹配方式 */
    @Schema(description = "匹配方式 dict: eval_match_type（uscc 同一家企业，ent_id 相等 / name 企业名称完全相同 / alias 曾用名完全相同；三档均为精确比对）",
    example = "uscc")
    private String matchType;

    /** 命中企业ID */
    @Schema(description = "命中企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;

    /** 命中企业名称 */
    @Schema(description = "命中企业名称", example = "福建新大陆软件工程有限公司")
    private String entName;

    /** 命中企业统一社会信用代码 */
    @Schema(description = "命中企业统一社会信用代码", example = "91350100705315371T")
    private String uscc;

    /** 专家与该企业的关系类型 */
    @Schema(description = "专家与该企业的关系类型 dict: eval_expert_ent_rel（employment 任职 / parttime 兼职 / shareholding 持股 / cooperation 合作）",
    example = "employment")
    private String relationType;

    /** 专家关系记录ID */
    @Schema(description = "命中的专家企业关系记录ID（eval_expert_relation.id）", example = "1")
    private Long relationId;

    /** 可读的命中说明 */
    @Schema(description = "命中说明（可直接展示或写入日志）",
    example = "专家任职企业「福建新大陆软件工程有限公司」为该专业产业图链上证据企业")
    private String reason;
}
