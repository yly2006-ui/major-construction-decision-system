package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 能力点主数据更新参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@Schema(description = "能力点主数据更新参数")
public class DimCapabilityPointUpdate
{
    /** 能力点ID */
    @NotNull(message = "能力点ID不能为空")
    @Schema(description = "能力点ID", example = "1")
    private Long capId;

    /** 能力点编码 */
    @Size(max = 32, message = "能力点编码长度不能超过 32 个字符")
    @Schema(description = "能力点编码（专业自主新增时可空）", example = "CP-001")
    private String capCode;

    /** 能力点名称 */
    @Size(max = 150, message = "能力点名称长度不能超过 150 个字符")
    @Schema(description = "能力点名称（同专业内唯一 uk_cap_major_name）", example = "系统架构设计能力")
    private String capName;

    /** 能力类型 dict: eval_cap_type */
    @Size(max = 20, message = "能力类型长度不能超过 20 个字符")
    @Schema(description = "能力类型，字典 eval_cap_type：知识/技能/素养", example = "skill")
    private String capType;

    /** 归属专业（1.0 由专业负责人自主新增；0=暂未归属） */
    @Schema(description = "归属专业ID（org_major.major_id；0=暂未归属）", example = "1")
    private Long majorId;

    /** 来源 dict: eval_data_source */
    @Size(max = 20, message = "来源长度不能超过 20 个字符")
    @Schema(description = "来源，字典 eval_data_source（默认 manual，专业自主新增）", example = "manual")
    private String sourceType;

    /** 状态（0正常 1停用） */
    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
