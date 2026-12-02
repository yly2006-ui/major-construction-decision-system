package com.ruoyi.sztb.support.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数定义·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "参数定义·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamDefVo
{
    @Schema(description = "参数ID")
    private Long paramId;

    @Schema(description = "参数组，字典 eval_param_group：redLine红线 / weights权重 / categoryThreshold类别分界 等")
    private String paramGroup;

    @Schema(description = "参数键，全局唯一，新增后不可修改")
    private String paramKey;

    @Schema(description = "参数名称")
    private String paramName;

    @Schema(description = "值类型，字典 eval_param_value_type：decimal整数 / ratio比率 / text文本 / date日期 / bool布尔 / json")
    private String valueType;

    @Schema(description = "默认值，参数值与定义都未配置时的兜底")
    private String defaultValue;

    @Schema(description = "单位")
    private String unit;

    @Schema(description = "口径说明")
    private String description;

    @Schema(description = "变更敏感级别：1普通 / 2敏感（预留标记：当前不做二级审批校验）")
    private String changeLevel;

    @Schema(description = "状态：0正常 / 1停用")
    private String status;
}
