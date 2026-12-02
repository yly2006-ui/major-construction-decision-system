package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 指标字典查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "指标字典查询参数")
public class DimIndicatorQuery
{
    /** 指标ID */
    @Schema(description = "指标ID", example = "1")
    private Long indicatorId;

    /** 指标编码（模糊查询） */
    @Schema(description = "指标编码（模糊查询）", example = "enroll.")
    private String indicatorCode;

    /** 指标名称（模糊查询） */
    @Schema(description = "指标名称（模糊查询）", example = "报到")
    private String indicatorName;

    /** 正向/逆向 dict: eval_direction */
    @Schema(description = "方向，字典 eval_direction：up越大越好 / down越小越好", example = "up")
    private String direction;

    /** 数据来源 dict: eval_data_source */
    @Schema(description = "数据来源，字典 eval_data_source：auto系统直取 / import导入 / manual人工填报", example = "import")
    private String dataSource;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
