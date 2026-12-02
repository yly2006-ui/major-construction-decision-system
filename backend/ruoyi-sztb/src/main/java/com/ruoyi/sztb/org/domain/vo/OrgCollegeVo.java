package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学院组织视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学院组织视图对象")
public class OrgCollegeVo
{
    /** 学院ID */
    @Schema(description = "学院ID", example = "1")
    private Long collegeId;

    /** 学院编码，如 C-CS */
    @Schema(description = "学院编码", example = "C-CS")
    private String collegeCode;

    /** 学院名称 */
    @Schema(description = "学院名称", example = "计算机科学学院")
    private String collegeName;

    /** 映射若依 sys_dept.dept_id（复用 @DataScope 行级权限） */
    @Schema(description = "若依部门ID（sys_dept.dept_id）", example = "100")
    private Long deptId;

    /** 学院管理员用户ID（字段名 dean_user_id 为建库时的历史命名） */
    @Schema(description = "学院管理员用户ID（sys_user.user_id；字段名 dean_user_id 为历史命名）", example = "2")
    private Long deanUserId;

    /** 简称 */
    @Schema(description = "简称", example = "计科院")
    private String shortName;

    /** 排序号 */
    @Schema(description = "排序号", example = "1")
    private Integer sortNo;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
