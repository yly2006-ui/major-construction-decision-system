package com.ruoyi.sztb.batch.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次阶段逆向迁移申请单 eval_batch_stage_apply（模块 02 / BR-ACAD-04 审批流制）
 *
 * 逆向迁移从「登记制」改成「审批流制」的落点：教务处提交申请生成一条 pending 单，
 * 指定的二级审批人在待办里通过后才真正执行阶段迁移，驳回则阶段不变。
 *
 * 约束：
 * 1. 只可追加、状态单向流转（pending → approved / rejected / invalidated），不提供删除；
 * 2. status 取值：pending 待审批 / approved 已通过 / rejected 已驳回 / invalidated 已失效
 *    （「已失效」用于审批通过时业务校验——如 BR-ACAD-03 归档迁回撞进行中批次——失败的场景）；
 * 3. 本表**不继承 BaseEntity** —— 申请人/审批人与申请/审批时间都是业务字段，
 *    与 eval_batch_stage_log 口径一致，不需要若依审计四字段；
 * 4. approve_user_id 是裸 bigint、无外键，审批时靠「approve_user_id == 当前登录用户」行级收窄。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次阶段逆向迁移申请单")
@TableName("eval_batch_stage_apply")
public class EvalBatchStageApply
{
    /** 状态：待审批 */
    public static final String STATUS_PENDING = "pending";

    /** 状态：已通过 */
    public static final String STATUS_APPROVED = "approved";

    /** 状态：已驳回 */
    public static final String STATUS_REJECTED = "rejected";

    /** 状态：已失效（审批通过时业务校验失败） */
    public static final String STATUS_INVALIDATED = "invalidated";

    /** 申请单ID */
    @Schema(description = "申请单ID", example = "1")
    @TableId(value = "apply_id", type = IdType.AUTO)
    private Long applyId;

    /** 批次ID */
    @Schema(description = "批次ID（eval_batch.batch_id）", example = "1")
    private Long batchId;

    /** 原阶段 dict: eval_batch_stage */
    @Schema(description = "原阶段，字典 eval_batch_stage", example = "reviewing")
    private String fromStage;

    /** 目标阶段 dict: eval_batch_stage */
    @Schema(description = "目标阶段，字典 eval_batch_stage", example = "filling")
    private String toStage;

    /** 迁移理由 */
    @Schema(description = "迁移理由（逆向必填）", example = "填报数据大面积缺失，回退补充")
    private String reason;

    /** 申请人（操作人） */
    @Schema(description = "申请人（操作人）用户ID", example = "1")
    private Long applyUserId;

    /** 二级审批人 */
    @Schema(description = "二级审批人用户ID", example = "2")
    private Long approveUserId;

    /** 状态 pending/approved/rejected/invalidated */
    @Schema(description = "状态：pending待审批 / approved已通过 / rejected已驳回 / invalidated已失效", example = "pending")
    private String status;

    /** 审批意见 */
    @Schema(description = "审批意见（驳回时必填；失效时记业务校验原因）", example = "当前阶段数据已补全，无需回退")
    private String approveRemark;

    /** 申请时间 */
    @Schema(description = "申请时间", example = "2026-10-09 10:00:00")
    private Date applyTime;

    /** 审批时间 */
    @Schema(description = "审批时间", example = "2026-10-09 11:00:00")
    private Date approveTime;
}
