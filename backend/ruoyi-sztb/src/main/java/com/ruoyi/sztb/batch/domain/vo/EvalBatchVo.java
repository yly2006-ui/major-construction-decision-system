package com.ruoyi.sztb.batch.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 评审批次视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "评审批次视图对象")
public class EvalBatchVo {

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 批次号，如 B-2026-2027 */
    @Schema(description = "批次号，如 B-2026-2027", example = "B-2026-2027")
    private String batchCode;

    /** 批次规范名 */
    @Schema(description = "批次规范名（BR-ACAD-02）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 批次类型 dict: eval_batch_type */
    @Schema(description = "批次类型，字典 eval_batch_type：annual年度评审 / special专项", example = "annual")
    private String batchType;

    /** 阶段 dict: eval_batch_stage */
    @Schema(description = "阶段，字典 eval_batch_stage；只能顺推（BR-ACAD-04）", example = "reviewing")
    private String stage;

    /** 进入当前阶段时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "进入当前阶段时间（BR-ACAD-04）", example = "2026-12-01 00:00:00")
    private Date stageEnteredAt;

    /** 填报截止时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "填报截止时间", example = "2026-11-15 23:59:59")
    private Date fillDeadline;

    /** 快照定格日 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "快照定格日", example = "2026-11-30")
    private Date snapshotDate;

    /** 实际定格时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "实际定格时间", example = "2026-11-30 02:00:00")
    private Date frozenAt;

    /** 评审期开始 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "评审期开始", example = "2026-12-01 00:00:00")
    private Date reviewStartAt;

    /** 评审期结束 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "评审期结束（专家端入口开关依据，BR-ACAD-06）", example = "2026-12-20 23:59:59")
    private Date reviewEndAt;

    /** 计划清单锁定时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "计划清单锁定时间", example = "2026-12-25 00:00:00")
    private Date plannedLockAt;

    /** 实际清单锁定时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "实际清单锁定时间", example = "2026-12-25 10:00:00")
    private Date lockedAt;

    /** 本批次快照版本号 */
    @Schema(description = "本批次快照版本号，如 v20261130", example = "v20261130")
    private String snapshotVersion;

    /** 每专业评委数（BR-REV-01） */
    @Schema(description = "每专业评委数（BR-REV-01）", example = "3")
    private Integer expertQuota;

    /** 产业专家占比下限（BR-REV-01） */
    @Schema(description = "产业专家占比下限（BR-REV-01）", example = "0.3333")
    private BigDecimal industryExpertRatio;

    /** 批次版本号（审定输出用） */
    @Schema(description = "批次版本号（审定输出用）", example = "v20261220")
    private String verdictBatchNo;

    /** 发起人（教务处） */
    @Schema(description = "发起人用户ID（教务处）", example = "1")
    private Long creatorUserId;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
