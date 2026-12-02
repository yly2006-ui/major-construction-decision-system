package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 锚点评级量表更新参数
 *
 * 版本化数据（T01-7 / BR-DICT-05）：条目内容不可修改（历史评分引旧版本），
 * 故本参数只承载停用/启用，不含任何内容字段。
 *
 * @author ocy
 */
@Data
@Schema(description = "锚点评级量表更新参数（仅停用/启用）")
public class DimAnchorScaleUpdate {

    @NotNull(message = "量表条目ID不能为空")
    @Schema(description = "量表条目ID", example = "1")
    private Long scaleId;

    @NotNull(message = "状态不能为空")
    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "1")
    private String status;
}
