package com.ruoyi.sztb.imp.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 口径异议查询参数（模块 03 / T03-5）
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "口径异议查询参数")
public class DqObjectionQuery {

    /** 批次ID */
    @Schema(description = "评审批次ID（精确查询）", example = "1")
    private Long batchId;

    /** 专业ID */
    @Schema(description = "发起专业ID（精确查询）", example = "1")
    private Long majorId;

    /** 册子ID */
    @Schema(description = "提报册ID（精确查询）", example = "1")
    private Long submissionId;

    /** 异议指标编码 */
    @Schema(description = "异议指标编码（精确查询）", example = "enroll.completeRate")
    private String indicatorCode;

    /** 发起人 */
    @Schema(description = "发起人用户ID（精确查询）", example = "2")
    private Long applyUserId;

    /** 状态 dict: eval_objection_status */
    @Schema(description = "状态，字典 eval_objection_status：pending待核复 / accepted采纳 / rejected不采纳", example = "pending")
    private String replyStatus;

    /** 是否仅看已超时未核复 */
    @Schema(description = "是否仅看已超时且未核复的异议（1是）：教务处的逾期未办清单；超时判定为 sla_due_at 早于当前时刻且仍待核复", example = "1")
    private String overdueFlag;
}
