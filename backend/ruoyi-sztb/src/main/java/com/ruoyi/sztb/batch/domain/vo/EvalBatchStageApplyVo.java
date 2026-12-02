package com.ruoyi.sztb.batch.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次阶段逆向迁移申请单视图对象
 *
 * 相比实体多回填 4 个可读字段：batchCode（批次号）、yearName（学年名）、
 * applyUserName（申请人姓名）、approveUserName（审批人姓名），供待办列表直接展示。
 *
 * 本表无审计四字段，故这里也没有 createBy/createTime 等。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次阶段逆向迁移申请单视图对象")
public class EvalBatchStageApplyVo {

    /** 申请单ID */
    @Schema(description = "申请单ID", example = "1")
    private Long applyId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 批次号（回填） */
    @Schema(description = "批次号", example = "B-2026-2027")
    private String batchCode;

    /** 学年名（回填） */
    @Schema(description = "学年名", example = "2026-2027 学年")
    private String yearName;

    /** 原阶段 dict: eval_batch_stage */
    @Schema(description = "原阶段，字典 eval_batch_stage", example = "reviewing")
    private String fromStage;

    /** 目标阶段 dict: eval_batch_stage */
    @Schema(description = "目标阶段，字典 eval_batch_stage", example = "filling")
    private String toStage;

    /** 迁移理由 */
    @Schema(description = "迁移理由", example = "填报数据大面积缺失，回退补充")
    private String reason;

    /** 申请人 */
    @Schema(description = "申请人（操作人）用户ID", example = "1")
    private Long applyUserId;

    /** 申请人姓名（回填） */
    @Schema(description = "申请人姓名", example = "吴敏")
    private String applyUserName;

    /** 二级审批人 */
    @Schema(description = "二级审批人用户ID", example = "2")
    private Long approveUserId;

    /** 审批人姓名（回填） */
    @Schema(description = "审批人姓名", example = "陈国华")
    private String approveUserName;

    /** 状态 pending/approved/rejected/invalidated */
    @Schema(description = "状态：pending待审批 / approved已通过 / rejected已驳回 / invalidated已失效", example = "pending")
    private String status;

    /** 审批意见 */
    @Schema(description = "审批意见", example = "当前阶段数据已补全，无需回退")
    private String approveRemark;

    /** 申请时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "申请时间", example = "2026-10-09 10:00:00")
    private Date applyTime;

    /** 审批时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "审批时间", example = "2026-10-09 11:00:00")
    private Date approveTime;
}
