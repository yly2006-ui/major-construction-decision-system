package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家账号（评审端登录账号）·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "专家账号（评审端登录账号）·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertAccountVo
{
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "专家姓名（关联 B 线 eval_expert，仅展示用，由 Service 批量补名）", example = "张伟")
    private String expertName;

    @Schema(description = "若依用户ID，批量建号后回填")
    private Long userId;

    @Schema(description = "评审批次ID（A 线 eval_batch）")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "登录名，批次内唯一，通常为手机号或专家编码")
    private String loginName;

    @Schema(description = "登录方式，字典 eval_login_mode：password 通用密码（当前默认）/ sms_code 验证码（二期）")
    private String loginMode;

    @Schema(description = "账号状态，字典 eval_expert_account_status：created已建号 / enabled已启用 / disabled已停用 / expired已过期")
    private String accountStatus;

    @Schema(description = "启用时间（评审期开始），状态变为 enabled 时自动写入")
    private Date enableAt;

    @Schema(description = "失效时间（评审期结束），到期后由定时任务自动停用")
    private Date expireAt;

    @Schema(description = "实际停用时间，停用或过期时由服务端写入")
    private Date disabledAt;
}
