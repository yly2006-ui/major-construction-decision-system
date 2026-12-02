package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家账号（评审端登录账号）·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "专家账号（评审端登录账号）·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertAccountQueryDto
{
    @Schema(description = "账号状态，字典 eval_expert_account_status：created已建号 / enabled已启用 / disabled已停用 / expired已过期")
    private String accountStatus;

    @Schema(description = "评审批次ID（A 线 eval_batch）")
    private Long batchId;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "登录方式，字典 eval_login_mode：password 通用密码（当前默认）/ sms_code 验证码（二期）")
    private String loginMode;

    @Schema(description = "登录名，批次内唯一，通常为手机号或专家编码")
    private String loginName;

    @Schema(description = "若依用户ID，批量建号后回填")
    private Long userId;
}
