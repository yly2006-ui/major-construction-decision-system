package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力表五维自评查询参数（模块 04 / T04-4）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力表五维自评查询参数")
public class AbilitySelfQuery
{
    /** 册子ID（隔离键，必带） */
    @Schema(description = "册子ID（隔离键，必须携带）", example = "1")
    private Long submissionId;

    /** 维度 dict: eval_ability_dim */
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / "
            + "enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;
}
