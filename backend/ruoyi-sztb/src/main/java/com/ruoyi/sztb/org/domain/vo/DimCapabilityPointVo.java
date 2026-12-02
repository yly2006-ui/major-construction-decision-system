package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力点主数据视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力点主数据视图对象")
public class DimCapabilityPointVo
{
    /** 能力点ID */
    @Schema(description = "能力点ID", example = "1")
    private Long capId;

    /** 能力点编码 */
    @Schema(description = "能力点编码", example = "CP-001")
    private String capCode;

    /** 能力点名称 */
    @Schema(description = "能力点名称", example = "系统架构设计能力")
    private String capName;

    /** 能力类型 dict: eval_cap_type */
    @Schema(description = "能力类型，字典 eval_cap_type：知识/技能/素养", example = "skill")
    private String capType;

    /** 归属专业 */
    @Schema(description = "归属专业ID（0=暂未归属）", example = "1")
    private Long majorId;

    /** 来源 dict: eval_data_source */
    @Schema(description = "来源，字典 eval_data_source", example = "manual")
    private String sourceType;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
