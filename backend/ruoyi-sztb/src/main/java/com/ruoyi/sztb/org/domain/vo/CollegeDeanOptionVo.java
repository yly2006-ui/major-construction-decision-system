package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学院管理员下拉项视图对象（模块 01 · 学院修改表单的「学院管理员用户ID」下拉）
 *
 * <p>类名与方法名沿用 dean 是历史命名（库列 {@code org_college.dean_user_id} 就是这么建的），
 * 但<b>本项目的身份只有一个：{@code college_admin} 学院管理员</b> ——
 * 108 {@code dean}「院长」角色已于 2026-09-27 废除（见 {@code sql/patch-20260927-retire-dean-role.sql}），
 * 没有独立的「院长」角色，别把 dean 当成第二种身份去找。
 *
 * <p><b>候选口径</b>：已授 {@code college_admin} 角色、未删除、<b>且属于该学院</b>的 sys_user
 * ——「属于」= {@code sys_user_ext.college_id} 等于该学院，或为空（尚未绑定任何学院）。
 * 别的学院的学院管理员不进候选（2026-10-10 起，见 {@code OrgCollegeMapper#selectDeanOptions}）。
 *
 * <p>判据取角色而不是 {@code sys_user_ext.user_type}：{@code user_type} 是单值列，
 * 一人多角色时表达不了（同 {@code SysUserExt} 类注释）；而 {@code org_college.dean_user_id}
 * 的库注释写的就是「学院管理员角色」。取 {@code sys_user_ext.college_id} 而不是
 * {@code sys_user.dept_id}：判权读的是前者（{@code FillPermissionSupport#currentScope}），
 * 两者会漂移。
 *
 * <p>同时下发 {@code userName 登录名} 与 {@code status}：昵称会重名（演示库里就有多个「林」姓
 * 同字号账号），登录名是唯一能区分的字段；{@code status='1'} 的账号仍会出现在候选里
 * ——它可能正是该学院当前的值，藏起来会让下拉框显示空白，前端按需置灰即可。
 *
 * <p>列表里可能有一条<b>不满足候选口径</b>的行：该学院当前已填的 {@code dean_user_id}
 * 若落在候选之外（已改绑到别院、停用、角色被改过），服务层会把它兜底补在最后
 * ——否则下拉框会对着一串数字ID显示空白。VO 上没有再区分它是兜底项的字段，
 * 前端若需要标注，可比对该学院当前的 {@code deanUserId} 自行判断。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学院管理员下拉项（类名 dean 为历史命名）")
public class CollegeDeanOptionVo
{
    /** 用户ID（sys_user.user_id，写入 org_college.dean_user_id） */
    @Schema(description = "用户ID（sys_user.user_id），写入 org_college.dean_user_id", example = "202")
    private Long userId;

    /** 显示名（sys_user.nick_name，为空时回落登录名） */
    @Schema(description = "显示名（sys_user.nick_name，为空时回落登录名）", example = "林建国")
    private String nickName;

    /** 登录名（昵称重名时用于区分） */
    @Schema(description = "登录名（昵称重名时用于区分）", example = "college01")
    private String userName;

    /** 账号状态（0正常 1停用） */
    @Schema(description = "账号状态（0正常 1停用）", example = "0")
    private String status;
}
