package com.ruoyi.sztb.expert.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家账号对象 eval_expert_account
 *
 * 专家登录评审端的账号，随批次创建，评审期结束由定时任务自动停用。
 *
 * 约束：
 * 1. uk_ea_batch_login (batch_id, login_name)——同一批次内登录名唯一；
 * 2. uk_ea_batch_expert (batch_id, expert_id)——同一批次内一名专家只能有一个账号；
 * 3. 本表无删除标志，删除为物理删除；
 * 4. batch_id 指向 A 线的 eval_batch（当前该表尚无数据，故暂不做存在性校验，
 *    见类注释末尾说明）。
 *
 * @author yly
 */
@Schema(description = "专家账号（评审端登录账号）")
@TableName("eval_expert_account")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertAccount extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 专家ID */
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 若依用户ID（批量建号后回填） */
    @Schema(description = "若依用户ID，批量建号后回填", example = "100")
    private Long userId;

    /** 评审批次ID */
    @Schema(description = "评审批次ID（A 线 eval_batch）", example = "1")
    private Long batchId;

    /** 登录名（批次内唯一） */
    @Schema(description = "登录名，批次内唯一，通常为手机号或专家编码", example = "13800000000")
    private String loginName;

    /** 登录方式，字典 eval_login_mode（password 通用密码 / sms_code 验证码，当前默认 password） */
    @Schema(description = "登录方式，字典 eval_login_mode：password 通用密码（当前默认）/ sms_code 验证码（二期）", example = "password")
    private String loginMode;

    /** 账号状态 dict: eval_expert_account_status */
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
