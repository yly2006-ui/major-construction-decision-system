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
 * 批次阶段迁移留痕对象 eval_batch_stage_log（模块 02 / T02-3、BR-ACAD-04）
 *
 * 记录每一次阶段迁移的原阶段、新阶段、方向、操作人与理由。
 * 逆向迁移（如 评审期→填报期）必须带二级审批人，缺此人则拒绝。
 *
 * 约束：
 * 1. 只可追加，不提供修改与删除接口；
 * 2. forward_flag='0'（逆向）时 second_approve_by 必须非空 —— 校验落在
 *    EvalBatchServiceImpl#changeStage 的写库路径上，与状态更新、本行插入同处一个事务，
 *    校验不过则整笔回滚（需求验收标准：逆向迁移无二级审批时被数据层拒绝，非仅前端拦截）；
 * 3. from_stage 可为空（批次首个阶段无原阶段），to_stage 非空。
 *
 * 本表**不继承 BaseEntity** —— 它没有 create_by/create_time/update_by/update_time/remark 列，
 * 只有 operator_user_id 与 operate_time，继承会让 MyBatis-Plus 生成不存在的列。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次阶段迁移留痕")
@TableName("eval_batch_stage_log")
public class EvalBatchStageLog
{
    /** 日志ID */
    @Schema(description = "日志ID", example = "1")
    @TableId(value = "log_id", type = IdType.AUTO)
    private Long logId;

    /** 批次ID */
    @Schema(description = "批次ID（eval_batch.batch_id）", example = "1")
    private Long batchId;

    /** 原阶段 dict: eval_batch_stage */
    @Schema(description = "原阶段，字典 eval_batch_stage；批次首个阶段可为空", example = "prepare")
    private String fromStage;

    /** 新阶段 dict: eval_batch_stage */
    @Schema(description = "新阶段，字典 eval_batch_stage", example = "filling")
    private String toStage;

    /** 是否顺向迁移（1顺向 0逆向） */
    @Schema(description = "是否顺向迁移（1顺向 0逆向）", example = "1")
    private String forwardFlag;

    /** 逆向迁移二级审批人（BR-ACAD-04 要求，缺此人则拒绝） */
    @Schema(description = "逆向迁移二级审批人用户ID（BR-ACAD-04，逆向时必填；顺向为空）", example = "1")
    private Long secondApproveBy;

    /** 操作人 */
    @Schema(description = "操作人用户ID", example = "1")
    private Long operatorUserId;

    /** 操作时间 */
    @Schema(description = "操作时间", example = "2026-09-01 09:00:00")
    private Date operateTime;

    /** 迁移理由 */
    @Schema(description = "迁移理由；逆向迁移必填（BR-ACAD-04）", example = "填报数据大面积缺失，回退补充")
    private String reason;
}
