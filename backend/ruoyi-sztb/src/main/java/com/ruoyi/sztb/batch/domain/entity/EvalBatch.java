package com.ruoyi.sztb.batch.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 评审批次对象 eval_batch（模块 02 / T02-2、T02-3、T02-4）
 *
 * 批次的阶段 state machine 是 03~07 五个下游模块的驱动力：03 在 filling 期导入、
 * 04 在 filling 期填报、05 在 reviewing 期开专家端、06 在 snapshot 之后评审、07 在 list_lock 期出清单。
 *
 * 约束：
 * 1. batch_code（批次号）全局唯一（uk_batch_code）；
 * 2. batch_name 命名规则统一为「学年+阶段」，如「2026-2027 学年·年度评审批次」，
 *    禁止「2026 批次」等歧义命名（BR-ACAD-02）；
 * 3. stage 七阶段只能顺推、不能跳级；逆向迁移需二级审批 + eval_batch_stage_log 留痕（BR-ACAD-04），
 *    阶段取值字典 eval_batch_stage，序位判定见 SztbBatchStages；
 * 4. 同一学年同类型批次只能有一个进行中（stage <> archived），BR-ACAD-03；
 * 5. review_start_at / review_end_at 是专家端入口总闸的依据（BR-ACAD-06）；
 * 6. expert_quota / industry_expert_ratio 为 B 线 05 评审读取的专家配置（BR-REV-01）。
 *    注意：字段名是 expert_quota（每专业评委数），B 线 eval_verdict.expert_count（有效专家数）是另一个概念；
 * 7. 表**无 del_flag 列** —— 20 张下游表挂 batch_id，批次不可删，只能推进到 archived。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "评审批次")
@TableName("eval_batch")
public class EvalBatch extends BaseEntity
{
    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    @TableId(value = "batch_id", type = IdType.AUTO)
    private Long batchId;

    /** 批次号，如 B-2026-2027 */
    @Schema(description = "批次号（uk_batch_code 唯一），如 B-2026-2027", example = "B-2026-2027")
    private String batchCode;

    /** 批次规范名，如「2026-2027 学年·年度评审批次」 */
    @Schema(description = "批次规范名（BR-ACAD-02），如 2026-2027 学年·年度评审批次", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    /** 学年ID */
    @Schema(description = "学年ID（eval_school_year.year_id）", example = "1")
    private Long yearId;

    /** 批次类型 dict: eval_batch_type（annual年度评审 special专项） */
    @Schema(description = "批次类型，字典 eval_batch_type：annual年度评审 / special专项", example = "annual")
    private String batchType;

    /** 阶段 dict: eval_batch_stage */
    @Schema(description = "阶段，字典 eval_batch_stage：prepare筹备 / filling填报期 / snapshot快照定格 / reviewing评审期 / verdict审定 / list_lock清单锁定 / archived归档；只能顺推", example = "prepare")
    private String stage;

    /** 进入当前阶段时间（BR-ACAD-04） */
    @Schema(description = "进入当前阶段时间（BR-ACAD-04）", example = "2026-09-01 09:00:00")
    private Date stageEnteredAt;

    /** 填报截止时间 */
    @Schema(description = "填报截止时间", example = "2026-11-15 23:59:59")
    private Date fillDeadline;

    /** 快照定格日（默认 11-30，参数化） */
    @Schema(description = "快照定格日（默认 11-30，参数 snapshot.date 可配）", example = "2026-11-30")
    private Date snapshotDate;

    /** 实际定格时间 */
    @Schema(description = "实际定格时间，进入 snapshot 阶段时写入", example = "2026-11-30 02:00:00")
    private Date frozenAt;

    /** 评审期开始 */
    @Schema(description = "评审期开始", example = "2026-12-01 00:00:00")
    private Date reviewStartAt;

    /** 评审期结束（专家端入口开关依据） */
    @Schema(description = "评审期结束（专家端入口开关依据，BR-ACAD-06）", example = "2026-12-20 23:59:59")
    private Date reviewEndAt;

    /** 计划清单锁定时间 */
    @Schema(description = "计划清单锁定时间", example = "2026-12-25 00:00:00")
    private Date plannedLockAt;

    /** 实际清单锁定时间 */
    @Schema(description = "实际清单锁定时间，进入 list_lock 阶段时写入", example = "2026-12-25 10:00:00")
    private Date lockedAt;

    /** 本批次快照版本号，如 v20261130 */
    @Schema(description = "本批次快照版本号，如 v20261130", example = "v20261130")
    private String snapshotVersion;

    /** 每专业评委数（BR-REV-01，默认3） */
    @Schema(description = "每专业评委数（BR-REV-01，默认3）", example = "3")
    private Integer expertQuota;

    /** 产业专家占比下限（默认 0.3333，BR-REV-01） */
    @Schema(description = "产业专家占比下限（BR-REV-01，默认 0.3333）", example = "0.3333")
    private BigDecimal industryExpertRatio;

    /** 批次版本号（审定输出用，如 v20261220） */
    @Schema(description = "批次版本号（审定输出用，如 v20261220）", example = "v20261220")
    private String verdictBatchNo;

    /** 发起人（教务处） */
    @Schema(description = "发起人用户ID（教务处）", example = "1")
    private Long creatorUserId;
}
