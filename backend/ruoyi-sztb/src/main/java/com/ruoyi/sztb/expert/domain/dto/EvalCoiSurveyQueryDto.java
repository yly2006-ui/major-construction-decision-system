package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 利益冲突申报问卷·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "COI 利益冲突申报问卷·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiSurveyQueryDto
{
    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一个任务只能有一份问卷")
    private Long assignId;

    @Schema(description = "评审批次ID")
    private Long batchId;

    @Schema(description = "是否主动申报回避（1是 0否）")
    private String declareAvoid;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "是否任一项命中（1是 0否），可作筛选条件；该值本身由四项申报服务端推导")
    private String hitFlag;

    @Schema(description = "被评专业ID")
    private Long majorId;
}
