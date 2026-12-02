package com.ruoyi.sztb.imp.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 脏数据工单查询参数（模块 03 / T03-4）
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "脏数据工单查询参数")
public class DqTicketQuery {

    /** 工单编号 */
    @Schema(description = "工单编号（模糊查询）", example = "DQ-20260921")
    private String ticketCode;

    /** 来源导入批次ID */
    @Schema(description = "来源导入批次ID（精确查询）", example = "1")
    private Long importId;

    /** 涉及专业ID */
    @Schema(description = "涉及专业ID（精确查询）", example = "1")
    private Long majorId;

    /** 命中规则 dict: eval_dq_rule */
    @Schema(description = "命中规则，字典 eval_dq_rule", example = "enum")
    private String ruleCode;

    /** 责任人 */
    @Schema(description = "责任人用户ID（精确查询）", example = "1")
    private Long ownerUserId;

    /** 责任部门 */
    @Schema(description = "责任部门（模糊查询）", example = "招就处")
    private String ownerDept;

    /** 状态 dict: eval_ticket_status */
    @Schema(description = "状态，字典 eval_ticket_status：open / processing / closed / escalated", example = "open")
    private String ticketStatus;

    /** 优先级 dict: eval_priority */
    @Schema(description = "优先级，字典 eval_priority：high / normal / low", example = "high")
    private String priority;

    /** 是否仅看已超时未闭环 */
    @Schema(description = "是否仅看已超时且未闭环的工单（1是）；超时判定为 sla_due_at 早于当前时刻且状态未闭环", example = "1")
    private String overdueFlag;
}
