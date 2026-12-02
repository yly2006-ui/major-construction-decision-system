package com.ruoyi.sztb.batch.domain.create;

import lombok.Data;
import java.math.BigDecimal;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 评审批次新增参数
 *
 * 主键 batch_id 自增、creator_user_id 取当前登录用户、stage 固定为 prepare，
 * 三者都不由前端传入（BR-ACAD-04 要求阶段只能通过 changeStage 迁移）。
 *
 * @author ocy
 */
@Data
@Schema(description = "评审批次新增参数")
public class EvalBatchCreate {

    /** 批次号，如 B-2026-2027 */
    @NotBlank(message = "批次号不能为空")
    @Size(max = 40, message = "批次号长度不能超过 40 个字符")
    @Schema(description = "批次号（uk_batch_code 唯一），如 B-2026-2027", example = "B-2026-2027")
    private String batchCode;

    /** 批次规范名，如「2026-2027 学年·年度评审批次」 */
    @NotBlank(message = "批次规范名不能为空")
    @Size(max = 100, message = "批次规范名长度不能超过 100 个字符")
    @Schema(description = "批次规范名（BR-ACAD-02：统一为「学年+阶段」，禁止「2026 批次」等歧义命名）",
            example = "2026-2027 学年·年度评审批次")
    private String batchName;

    /** 学年ID */
    @NotNull(message = "学年不能为空")
    @Schema(description = "学年ID（eval_school_year.year_id），必须已存在", example = "1")
    private Long yearId;

    /** 批次类型 dict: eval_batch_type */
    @Size(max = 20, message = "批次类型长度不能超过 20 个字符")
    @Schema(description = "批次类型，字典 eval_batch_type：annual年度评审 / special专项；不传默认 annual", example = "annual")
    private String batchType;

    /** 填报截止时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "填报截止时间", example = "2026-11-15 23:59:59")
    private Date fillDeadline;

    /** 快照定格日（默认 11-30，参数化） */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "快照定格日（默认 11-30，参数 snapshot.date 可配）", example = "2026-11-30")
    private Date snapshotDate;

    /** 评审期开始 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "评审期开始；专家端入口总闸的依据（BR-ACAD-06）", example = "2026-12-01 00:00:00")
    private Date reviewStartAt;

    /** 评审期结束（专家端入口开关依据） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "评审期结束；专家端入口总闸的依据（BR-ACAD-06）", example = "2026-12-20 23:59:59")
    private Date reviewEndAt;

    /** 计划清单锁定时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "计划清单锁定时间", example = "2026-12-25 00:00:00")
    private Date plannedLockAt;

    /** 每专业评委数（BR-REV-01，默认3） */
    @Min(value = 1, message = "每专业评委数至少 1 人")
    @Max(value = 99, message = "每专业评委数不能超过 99 人")
    @Schema(description = "每专业评委数（BR-REV-01）；不传默认 3", example = "3")
    private Integer expertQuota;

    /** 产业专家占比下限（默认 0.3333，BR-REV-01） */
    @DecimalMin(value = "0.0000", message = "产业专家占比取值范围 0~1")
    @DecimalMax(value = "1.0000", message = "产业专家占比取值范围 0~1")
    @Schema(description = "产业专家占比下限（BR-REV-01：产业专家占比≥1/3）；不传默认 0.3333", example = "0.3333")
    private BigDecimal industryExpertRatio;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
