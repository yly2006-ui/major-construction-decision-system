package com.ruoyi.sztb.expert.domain.dto;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家账号·新增/修改入参
 *
 * <p><b>校验分组</b>：{@code Create} 时 expertId/batchId/loginName 必填；
 * {@code Update} 时仅 id 必填，其余字段做部分更新（如只改状态或有效期）。
 *
 * @author yly
 */
@Schema(description = "专家账号·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertAccountBo
{
    /** 主键（新增留空，修改必填） */
    @NotNull(message = "账号ID不能为空", groups = ValidateGroups.Update.class)
    @Schema(description = "主键，新增留空、修改必填", example = "1")
    private Long id;

    /** 专家ID */
    @NotNull(message = "专家ID不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 若依用户ID（批量建号后回填） */
    @Schema(description = "若依用户ID，批量建号后回填", example = "100")
    private Long userId;

    /** 评审批次ID */
    @NotNull(message = "评审批次ID（A 线 eval_batch）不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "评审批次ID（A 线 eval_batch）", example = "1")
    private Long batchId;

    /** 登录名（批次内唯一） */
    @NotBlank(message = "loginName不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 64, message = "登录名最长64个字符")
    @Schema(description = "登录名，批次内唯一，通常为手机号或专家编码", example = "13800000000")
    private String loginName;

    /** 登录方式 dict: eval_login_mode */
    @Size(max = 20, message = "登录方式最长20个字符")
    @Schema(description = "登录方式，字典 eval_login_mode：password 通用密码（当前默认）/ sms_code 验证码（二期）", example = "password")
    private String loginMode;

    /** 账号状态 dict: eval_expert_account_status */
    @Size(max = 20, message = "账号状态最长20个字符")
    @Schema(description = "账号状态，字典 eval_expert_account_status：created已建号 / enabled已启用 / disabled已停用 / expired已过期", example = "created")
    private String accountStatus;

    /** 启用时间（评审期开始） */
    @Schema(description = "启用时间（评审期开始），状态变为 enabled 时自动写入", example = "2026-09-01 00:00:00")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date enableAt;

    /** 失效时间（评审期结束） */
    @Schema(description = "失效时间（评审期结束），到期后由定时任务自动停用", example = "2026-12-31 23:59:59")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date expireAt;

    /** 实际停用时间 */
    @Schema(description = "实际停用时间，停用或过期时由服务端写入")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date disabledAt;
}
