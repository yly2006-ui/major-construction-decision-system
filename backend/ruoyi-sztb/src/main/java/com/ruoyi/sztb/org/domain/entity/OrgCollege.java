package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学院组织对象 org_college（模块 01 / T01-1）
 *
 * 组织绑定域：学院档案同时是若依行级权限（@DataScope）的挂接点。
 *
 * 约束：
 * 1. college_code 全局唯一（uk_college_code），形如 C-CS；
 * 2. dept_id 映射若依 sys_dept.dept_id，学院管理员数据权限按此过滤（审校意见 A-04）；
 * 3. dean_user_id 指向 sys_user.user_id（学院管理员角色），非物理外键，由服务层校验；
 * 4. 删除为逻辑删除（del_flag=2）。
 *
 * 审计字段（createBy/createTime/updateBy/updateTime）继承 BaseEntity，
 * 由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学院组织")
@TableName("org_college")
public class OrgCollege extends BaseEntity
{
    /** 学院ID */
    @Schema(description = "学院ID", example = "1")
    @TableId(value = "college_id", type = IdType.AUTO)
    private Long collegeId;

    /** 学院编码，如 C-CS */
    @Schema(description = "学院编码（uk_college_code 唯一），如 C-CS", example = "C-CS")
    private String collegeCode;

    /** 学院名称 */
    @Schema(description = "学院名称", example = "计算机科学学院")
    private String collegeName;

    /** 映射若依 sys_dept.dept_id（复用 @DataScope 行级权限） */
    @Schema(description = "若依部门ID（sys_dept.dept_id，行级权限挂接点）", example = "100")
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

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
