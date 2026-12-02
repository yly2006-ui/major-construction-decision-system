package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家评分·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "专家评分·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalScoreQueryDto
{
    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一份任务只能有一条评分")
    private Long assignId;

    @Schema(description = "评审批次ID")
    private Long batchId;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "被评专业ID")
    private Long majorId;

    @Schema(description = "状态 dict: eval_score_status（draft 暂存 submitted 已提交 withdrawn 已撤回 locked 已锁定）")
    private String scoreStatus;

    @Schema(description = "提报册ID")
    private Long submissionId;
}
