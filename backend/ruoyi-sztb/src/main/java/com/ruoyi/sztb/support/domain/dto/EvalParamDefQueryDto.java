package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数定义·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "参数定义·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamDefQueryDto
{
    @Schema(description = "参数键，模糊查询", example = "redLine")
    private String paramKey;

    @Schema(description = "参数名称，模糊查询", example = "就业匹配率红线")
    private String paramName;

    @Schema(description = "参数组，字典 eval_param_group，精确查询", example = "redLine")
    private String paramGroup;

    @Schema(description = "状态：0正常 / 1停用，精确查询", example = "0")
    private String status;
}
