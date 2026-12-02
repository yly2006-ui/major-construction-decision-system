package com.ruoyi.sztb.snapshot.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 规则分计算留痕·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "规则分计算留痕·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalRuleScoreQueryDto
{
    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "提报册ID")
    private Long submissionId;

    @Schema(description = "专业ID")
    private Long majorId;
}
