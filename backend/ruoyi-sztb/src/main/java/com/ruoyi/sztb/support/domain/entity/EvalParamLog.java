package com.ruoyi.sztb.support.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 参数变更历史对象 eval_param_log
 *
 * 每次参数值变更追加一条，记录旧值→新值、变更理由与审批人，
 * 是参数变更的证据中心对象，也是"参数可复算"的依据。
 *
 * 说明：本表没有 BaseEntity 的四个审计字段（操作人由 operator_user_id 承担，
 * 时间由 change_time 承担），因此**不继承 BaseEntity**。
 *
 * @author yly
 */
@Schema(description = "参数变更历史")
@TableName("eval_param_log")
@Getter
@Setter
@NoArgsConstructor
public class EvalParamLog
{
    /** 日志ID */
    @Schema(description = "日志ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 参数ID */
    @Schema(description = "参数ID", example = "40")
    private Long paramId;

    /** 参数键 */
    @Schema(description = "参数键", example = "redLine.employmentMatchRate")
    private String paramKey;

    /** 学年ID（0 表示全局） */
    @Schema(description = "学年ID，0 表示全局", example = "0")
    private Long yearId;

    /** 批次ID（null 表示不绑定批次） */
    @Schema(description = "批次ID，null 表示不绑定批次", example = "0")
    private Long batchId;

    /** 旧值 */
    @Schema(description = "旧值", example = "0.5")
    private String oldValue;

    /** 新值 */
    @Schema(description = "新值", example = "0.6")
    private String newValue;

    /** 单位 */
    @Schema(description = "单位", example = "比率")
    private String unit;

    /** 变更理由 */
    @Schema(description = "变更理由", example = "评审标准调整")
    private String changeReason;

    /** 二级审批人1（敏感参数，change_level=2） */
    @Schema(description = "二级审批人1（预留字段：当前不做二级审批校验，可空）", example = "2")
    private Long approve1UserId;

    /** 二级审批人2（敏感参数，change_level=2） */
    @Schema(description = "二级审批人2（预留字段：当前不做二级审批校验，可空）", example = "3")
    private Long approve2UserId;

    /** 操作人 */
    @Schema(description = "操作人用户ID", example = "1")
    private Long operatorUserId;

    /** 变更时间 */
    @Schema(description = "变更时间", example = "2026-09-17 09:38:30")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date changeTime;
}
