package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报耗时埋点查询参数（模块 04 / T04-7）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（本表只有 createTime/updateTime 两列，
 * 且在库中无自动填充、属审计语义，故一并排除）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报耗时埋点查询参数")
public class TimeCostQuery
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 模块 dict: eval_comp_code */
    @Schema(description = "模块，字典 eval_comp_code：P05产业图 / P06岗位图 / P09能力表", example = "P05")
    private String moduleCode;
}
