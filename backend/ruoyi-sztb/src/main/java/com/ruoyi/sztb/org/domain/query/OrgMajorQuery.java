package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专业档案查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "专业档案查询参数")
public class OrgMajorQuery
{
    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 国家专业目录编码（模糊查询） */
    @Schema(description = "国家专业目录编码（模糊查询）", example = "080901")
    private String majorCode;

    /** 专业名称（模糊查询） */
    @Schema(description = "专业名称（模糊查询）", example = "计算机")
    private String majorName;

    /** 所属学院 org_college.college_id */
    @Schema(description = "所属学院ID（org_college.college_id）", example = "1")
    private Long collegeId;

    /** 专业状态 dict: eval_major_status（active在招 paused暂停 revoked撤销） */
    @Schema(description = "专业状态，字典 eval_major_status：active在招 / paused暂停 / revoked撤销", example = "active")
    private String majorStatus;

    /** 是否参与本学年评审（1是 0否） */
    @Schema(description = "是否参与本学年评审（1是 0否）", example = "1")
    private String evalFlag;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
