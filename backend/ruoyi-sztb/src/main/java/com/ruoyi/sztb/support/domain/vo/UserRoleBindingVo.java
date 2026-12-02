package com.ruoyi.sztb.support.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 用户 ↔ 角色绑定关系（支撑管理 · 用户与角色总览页）
 *
 * <p>供「用户与角色」总览页的三块内容供数：角色卡矩阵（按角色聚合人数）、
 * 用户 ↔ 角色绑定关系表、角色 → 用户反向统计。
 * 数据源为若依系统表（{@code sys_user} / {@code sys_user_role} / {@code sys_role}）
 * 与本业务扩展表 {@code sys_user_ext}（学院 / 专业绑定）——<b>只读，绝不写</b>。
 *
 * <p><b>一行 = 一个 (用户, 角色) 组合</b>：一个用户挂多个角色时出多行，
 * 前端按 {@code userId} 聚合渲染多枚角色标签，不要假设一人一行。
 *
 * <p>超管（{@code admin}，userId=1）在 {@code sys_user_role} 中通常没有显式授权行，
 * 因此**不出现在本列表**——总览页口径是「业务角色的显式授权关系」，
 * 不是「登录账号全集」（账号全集走若依用户管理 CRUD）。
 *
 * @author yly
 */
@Schema(description = "用户与角色总览·绑定关系行（一行 = 一个用户×角色组合）")
@Getter
@Setter
@NoArgsConstructor
public class UserRoleBindingVo
{
    @Schema(description = "用户ID（sys_user.user_id）")
    private Long userId;

    @Schema(description = "登录账号（sys_user.user_name）")
    private String userName;

    @Schema(description = "显示名（nick_name，为空时回落 user_name）")
    private String displayName;

    @Schema(description = "角色ID（sys_role.role_id）")
    private Long roleId;

    @Schema(description = "角色标识（sys_role.role_key，如 school_leader / academic_office / eval_admin）")
    private String roleKey;

    @Schema(description = "角色显示名（sys_role.role_name）")
    private String roleName;

    @Schema(description = "绑定学院ID（sys_user_ext.college_id，未绑定则为 null）")
    private Long collegeId;

    @Schema(description = "学院名称（关联 org_college，仅展示用；未绑定为 null）")
    private String collegeName;

    @Schema(description = "绑定专业ID（sys_user_ext.major_id，仅专业负责人通常非空）")
    private Long majorId;

    @Schema(description = "专业名称（关联 org_major，仅展示用；未绑定为 null）")
    private String majorName;

    @Schema(description = "账号状态（sys_user.status：0正常 1停用）")
    private String status;

    @Schema(description = "绑定生效时间（取 sys_user.create_time，即账号建立时间；1.0 口径不含角色变更历史）")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;
}
