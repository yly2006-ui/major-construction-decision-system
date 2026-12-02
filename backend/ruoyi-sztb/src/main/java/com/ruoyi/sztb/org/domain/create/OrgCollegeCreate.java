package com.ruoyi.sztb.org.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 学院组织新增参数
 *
 * 主键 college_id 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 *
 * @author ocy
 */
@Data
@Schema(description = "学院组织新增参数")
public class OrgCollegeCreate
{
    /** 学院编码，如 C-CS */
    @NotBlank(message = "学院编码不能为空")
    @Size(max = 32, message = "学院编码长度不能超过 32 个字符")
    @Schema(description = "学院编码（uk_college_code 唯一），如 C-CS", example = "C-CS")
    private String collegeCode;

    /** 学院名称 */
    @NotBlank(message = "学院名称不能为空")
    @Size(max = 100, message = "学院名称长度不能超过 100 个字符")
    @Schema(description = "学院名称", example = "计算机科学学院")
    private String collegeName;

    /**
     * 映射若依 sys_dept.dept_id（复用 @DataScope 行级权限）
     *
     * 留空（不传或传 0）时由服务端自动创建一个同名部门并回填，学院会立刻出现在若依部门树里；
     * 传了则沿用指定的既有部门。两种情况下 dept_id 都不会为空。
     */
    @Schema(description = "若依部门ID（sys_dept.dept_id，行级权限挂接点）；留空则自动创建同名部门", example = "100")
    private Long deptId;

    /** 学院管理员用户ID（字段名 dean_user_id 为建库时的历史命名） */
    @Schema(description = "学院管理员用户ID（sys_user.user_id；字段名 dean_user_id 为历史命名）", example = "2")
    private Long deanUserId;

    /** 简称 */
    @Size(max = 50, message = "简称长度不能超过 50 个字符")
    @Schema(description = "简称", example = "计科院")
    private String shortName;

    /** 排序号 */
    @Schema(description = "排序号", example = "1")
    private Integer sortNo;

    /** 状态（0正常 1停用） */
    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
