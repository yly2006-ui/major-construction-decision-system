package com.ruoyi.common.core.page;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Data
@Schema(description = "分页参数")
public class PageQuery {

    @NotNull(message = "页码不能为空")
    @Schema(description = "页码" , requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer pageNum;

    @NotNull(message = "条数不能为空")
    @Schema(description = "条数" , requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer pageSize;
}
