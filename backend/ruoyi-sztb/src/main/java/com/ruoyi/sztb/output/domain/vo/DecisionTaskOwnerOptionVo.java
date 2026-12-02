package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 行动任务责任人下拉项视图对象（模块 07 · 新增行动任务表单的「责任人用户ID」下拉）
 *
 * <p><b>候选口径按责任主体分层</b>（见 {@code DecisionTaskServiceImpl#ownerOptions}）：
 * 专业层出「该专业绑定的专业负责人账号」，学院层出「该学院的院长账号」。
 * 分层而不是平铺全校账号，是因为教务处下发任务时本就是「这个专业的事派给这个专业的人」，
 * 把全校账号摊在下拉里只会让人选错。
 *
 * <p>同时下发 {@code userName 登录名} 与 {@code status}（与 {@link com.ruoyi.sztb.org.domain.vo.CollegeDeanOptionVo}
 * 同一姿势）：昵称会重名（演示库里就有多个同姓同字号账号），登录名是唯一能区分的字段；
 * {@code status='1'} 的停用账号**仍会出现在候选里** —— 它可能正是该专业/学院当前的人，
 * 藏起来会让下拉框显示空白，前端按需置灰即可。
 *
 * <p><b>候选为空是正常结果</b>：该专业/学院还没绑账号时返回空列表，
 * 此时责任人留空即可（{@code decision_task.owner_user_id} 可空，服务端不校验）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "行动任务责任人下拉项")
public class DecisionTaskOwnerOptionVo
{
    /** 用户ID（sys_user.user_id，写入 decision_task.owner_user_id） */
    @Schema(description = "用户ID（sys_user.user_id），写入 decision_task.owner_user_id", example = "203")
    private Long userId;

    /** 显示名（sys_user.nick_name，为空时回落登录名） */
    @Schema(description = "显示名（sys_user.nick_name，为空时回落登录名）", example = "王志强")
    private String nickName;

    /** 登录名（昵称重名时用于区分） */
    @Schema(description = "登录名（昵称重名时用于区分）", example = "major01")
    private String userName;

    /** 账号状态（0正常 1停用） */
    @Schema(description = "账号状态（sys_user.status：0正常 1停用）", example = "0")
    private String status;
}
