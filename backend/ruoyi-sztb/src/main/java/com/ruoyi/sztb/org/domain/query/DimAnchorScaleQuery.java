package com.ruoyi.sztb.org.domain.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 锚点评级量表查询参数
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * @author ocy
 */
@Data
@Schema(description = "锚点评级量表查询参数")
public class DimAnchorScaleQuery {

    @Schema(description = "量表版本号，如 AS-1.0", example = "AS-1.0")
    private String scaleVersion;

    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    @Schema(description = "档位 1-5", example = "5")
    private Integer anchorLevel;

    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
