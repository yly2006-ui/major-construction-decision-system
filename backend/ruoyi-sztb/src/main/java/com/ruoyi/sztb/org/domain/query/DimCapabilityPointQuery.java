package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力点主数据查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力点主数据查询参数")
public class DimCapabilityPointQuery
{
    /** 能力点ID */
    @Schema(description = "能力点ID", example = "1")
    private Long capId;

    /** 能力点编码（模糊查询） */
    @Schema(description = "能力点编码（模糊查询）", example = "CAP-DEV")
    private String capCode;

    /** 能力点名称（模糊查询） */
    @Schema(description = "能力点名称（模糊查询）", example = "架构")
    private String capName;

    /** 能力类型 dict: eval_cap_type */
    @Schema(description = "能力类型，字典 eval_cap_type：知识/技能/素养", example = "skill")
    private String capType;

    /** 归属专业（0=暂未归属） */
    @Schema(description = "归属专业ID（org_major.major_id；0=暂未归属）", example = "1")
    private Long majorId;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
