package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 学院组织更新参数
 *
 * 只传需要变更的字段，未传字段保持原值；collegeCode 不可变更（传了必须与原值一致）；
 * delFlag 不在本参数中，不通过接口改动。审计字段由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@Schema(description = "学院组织更新参数")
public class OrgCollegeUpdate
{
    /** 学院ID */
    @NotNull(message = "学院ID不能为空")
    @Schema(description = "学院ID", example = "1")
    private Long collegeId;

    /** 学院编码，如 C-CS */
    @Size(max = 32, message = "学院编码长度不能超过 32 个字符")
    @Schema(description = "学院编码（uk_college_code 唯一），如 C-CS", example = "C-CS")
    private String collegeCode;

    /** 学院名称 */
    @Size(max = 100, message = "学院名称长度不能超过 100 个字符")
    @Schema(description = "学院名称", example = "计算机科学学院")
    private String collegeName;

    /**
     * 映射若依 sys_dept.dept_id（复用 @DataScope 行级权限）
     *
     * 不传表示沿用原值；传了则改挂到指定部门（服务端校验该部门存在且未删除）。
     * 本接口不会自动创建部门，需要新部门请走新增学院的留空路径，或先在「部门管理」建好。
     */
    @Schema(description = "若依部门ID（sys_dept.dept_id，行级权限挂接点）；不传则沿用原值", example = "100")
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
