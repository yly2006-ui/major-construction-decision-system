package com.ruoyi.sztb.support.domain.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数定义对象 eval_param_def
 *
 * @author yly
 */
@Schema(description = "参数定义")
@TableName("eval_param_def")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamDef extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 参数ID */
    @Schema(description = "参数ID", example = "1")
    @TableId(value = "param_id", type = IdType.AUTO)
    private Long paramId;

    /** 参数组 */
    @Schema(description = "参数组，字典 eval_param_group：redLine红线 / weights权重 / categoryThreshold类别分界 等", example = "redLine")
    private String paramGroup;

    /** 参数键 */
    @Schema(description = "参数键，全局唯一，新增后不可修改", example = "redLine.employmentMatchRate")
    private String paramKey;

    /** 参数名称 */
    @Schema(description = "参数名称", example = "就业匹配率红线")
    private String paramName;

    /** 值类型（ratio/decimal/text/bool/date） */
    @Schema(description = "值类型，字典 eval_param_value_type：decimal整数 / ratio比率 / text文本 / date日期 / bool布尔 / json", example = "ratio")
    private String valueType;

    /** 默认值 */
    @Schema(description = "默认值，参数值与定义都未配置时的兜底", example = "0.5")
    private String defaultValue;

    /** 单位 */
    @Schema(description = "单位", example = "比率")
    private String unit;

    /** 说明 */
    @Schema(description = "口径说明")
    private String description;

    /** 变更级别（1 一般 / 2 需二级审批） */
    @Schema(description = "变更敏感级别：1普通 / 2敏感（预留标记：当前不做二级审批校验）", example = "1")
    private String changeLevel;

    /** 状态（0 正常 1 停用） */
    @Schema(description = "状态：0正常 / 1停用", example = "0")
    private String status;
}
