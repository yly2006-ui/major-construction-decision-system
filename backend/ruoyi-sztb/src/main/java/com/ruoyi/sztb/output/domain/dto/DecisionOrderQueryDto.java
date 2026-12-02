package com.ruoyi.sztb.output.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策单·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "决策单·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class DecisionOrderQueryDto
{
    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "分类结论 dict: eval_verdict_category")
    private String category;

    @Schema(description = "学院ID（冗余）")
    private Long collegeId;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "决策单编号")
    private String orderCode;

    @Schema(description = "状态 dict: eval_order_status（active执行中 rolling续办 closed已闭环）")
    private String orderStatus;

    @Schema(description = "学年ID")
    private Long yearId;
}
