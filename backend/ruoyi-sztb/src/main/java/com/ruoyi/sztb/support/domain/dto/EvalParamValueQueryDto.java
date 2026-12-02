package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数值·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "参数值·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamValueQueryDto
{
    @Schema(description = "参数ID", example = "1")
    private Long paramId;

    @Schema(description = "参数键（冗余字段）", example = "redLine.employmentMatchRate")
    private String paramKey;

    @Schema(description = "学年ID，0 表示全局兜底", example = "0")
    private Long yearId;

    @Schema(description = "批次ID，0 表示不绑定批次", example = "0")
    private Long batchId;

    @Schema(description = "是否当前生效（1是 0否）", example = "1")
    private String isCurrent;
}
