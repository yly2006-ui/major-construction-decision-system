package com.ruoyi.sztb.batch.domain.update;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 评审批次修改参数（仅基础信息）
 *
 * 只传需要变更的字段，未传字段保持原值。
 * stage 不通过本参数改动 —— 阶段迁移走 changeStage 接口（BR-ACAD-04）。
 * frozen_at / locked_at / stage_entered_at 是阶段迁移的副产物，也不在此改动。
 *
 * @author ocy
 */
@Data
@Schema(description = "评审批次修改参数")
public class EvalBatchUpdate {

    /** 批次ID */
    @NotNull(message = "批次ID不能为空")
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 批次规范名 */
    @Size(max = 100, message = "批次规范名长度不能超过 100 个字符")
    @Schema(description = "批次规范名（BR-ACAD-02）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    /** 批次类型 dict: eval_batch_type */
    @Size(max = 20, message = "批次类型长度不能超过 20 个字符")
    @Schema(description = "批次类型，字典 eval_batch_type：annual年度评审 / special专项", example = "annual")
    private String batchType;

    /** 填报截止时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "填报截止时间", example = "2026-11-15 23:59:59")
    private Date fillDeadline;

    /** 快照定格日 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "快照定格日（默认 11-30，参数 snapshot.date 可配）", example = "2026-11-30")
    private Date snapshotDate;

    /** 评审期开始 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "评审期开始；专家端入口总闸的依据（BR-ACAD-06）", example = "2026-12-01 00:00:00")
    private Date reviewStartAt;

    /** 评审期结束 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "评审期结束；专家端入口总闸的依据（BR-ACAD-06）", example = "2026-12-20 23:59:59")
    private Date reviewEndAt;

    /** 计划清单锁定时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "计划清单锁定时间", example = "2026-12-25 00:00:00")
    private Date plannedLockAt;

    /** 本批次快照版本号 */
    @Size(max = 24, message = "快照版本号长度不能超过 24 个字符")
    @Schema(description = "本批次快照版本号，如 v20261130", example = "v20261130")
    private String snapshotVersion;

    /** 每专业评委数（BR-REV-01，默认3） */
    @Min(value = 1, message = "每专业评委数至少 1 人")
    @Max(value = 99, message = "每专业评委数不能超过 99 人")
    @Schema(description = "每专业评委数（BR-REV-01）", example = "3")
    private Integer expertQuota;

    /** 产业专家占比下限（BR-REV-01） */
    @DecimalMin(value = "0.0000", message = "产业专家占比取值范围 0~1")
    @DecimalMax(value = "1.0000", message = "产业专家占比取值范围 0~1")
    @Schema(description = "产业专家占比下限（BR-REV-01：产业专家占比≥1/3）", example = "0.3333")
    private BigDecimal industryExpertRatio;

    /** 批次版本号（审定输出用） */
    @Size(max = 24, message = "批次版本号长度不能超过 24 个字符")
    @Schema(description = "批次版本号（审定输出用，如 v20261220）", example = "v20261220")
    private String verdictBatchNo;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
