package com.ruoyi.sztb.snapshot.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 审定记录·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "审定记录·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalVerdictQueryDto
{
    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "提报册ID")
    private Long submissionId;

    @Schema(description = "状态 dict: eval_verdict_status（draft 待审 / college_audit 学院审核中 / cross_audit 交叉审核中 / office_audit 教务处审定中 / approved 已审定 / published 已发布）")
    private String verdictStatus;
}
