package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 指标字典视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "指标字典视图对象")
public class DimIndicatorVo
{
    /** 指标ID */
    @Schema(description = "指标ID", example = "1")
    private Long indicatorId;

    /** 指标编码 */
    @Schema(description = "指标编码", example = "enroll.complete_rate")
    private String indicatorCode;

    /** 指标名称 */
    @Schema(description = "指标名称", example = "报到率")
    private String indicatorName;

    /** 所属页面 dict: eval_comp_code（由指标编码前缀决定，前端列表已不展示） */
    @Schema(description = "所属页面，字典 eval_comp_code", example = "P07")
    private String pageCode;

    /** 口径定义 */
    @Schema(description = "口径定义（BR-DICT-02 同一指标口径唯一）", example = "实际报到人数/录取人数")
    private String caliber;

    /** 单位 */
    @Schema(description = "单位", example = "%")
    private String unit;

    /** 数据来源 dict: eval_data_source */
    @Schema(description = "数据来源，字典 eval_data_source", example = "import")
    private String dataSource;

    /** 正向/逆向 dict: eval_direction */
    @Schema(description = "方向，字典 eval_direction：up越大越好 / down越小越好", example = "up")
    private String direction;

    /** 趋势年数 */
    @Schema(description = "趋势年数（招生5年/就业3年）", example = "5")
    private Integer trendYears;

    /** 关联阈值参数键 */
    @Schema(description = "关联阈值参数键（eval_param_def.param_key）", example = "redLine.employmentMatchRate")
    private String refParamKey;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
