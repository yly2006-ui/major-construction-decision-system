package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学院组织查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学院组织查询参数")
public class OrgCollegeQuery
{
    /** 学院ID */
    @Schema(description = "学院ID", example = "1")
    private Long collegeId;

    /** 学院编码，如 C-CS（模糊查询） */
    @Schema(description = "学院编码（模糊查询）", example = "C-CS")
    private String collegeCode;

    /** 学院名称（模糊查询） */
    @Schema(description = "学院名称（模糊查询）", example = "计算机")
    private String collegeName;

    /** 映射若依 sys_dept.dept_id（复用 @DataScope 行级权限） */
    @Schema(description = "若依部门ID（sys_dept.dept_id）", example = "100")
    private Long deptId;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
