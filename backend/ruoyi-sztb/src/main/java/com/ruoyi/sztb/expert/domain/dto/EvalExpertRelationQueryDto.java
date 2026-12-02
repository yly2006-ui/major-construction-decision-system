package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家企业关系·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "专家企业关系·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertRelationQueryDto
{
    @Schema(description = "关联企业ID，0 表示企业未入库（此时必须填 entNameText）")
    private Long entId;

    @Schema(description = "企业名称文本，entId=0 时必填；COI 比对按名称与曾用名精确匹配（非模糊查询）")
    private String entNameText;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "关系类型，字典 eval_expert_ent_rel：employment任职 / parttime兼职 / shareholding持股 / cooperation合作")
    private String relationType;
}
