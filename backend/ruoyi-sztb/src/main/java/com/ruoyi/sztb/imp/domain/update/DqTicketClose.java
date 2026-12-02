package com.ruoyi.sztb.imp.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 脏数据工单闭环参数（模块 03 / T03-4、BR-DQ-03）
 *
 * 闭环只登记「这单办完了」：写闭环时间与佐证，**不改任何导入行**。
 * 数据要补进来仍走 imp_batch 那条路（驳回原批次 + 重传）——
 * 工单闭环不等于数据已修正，两者是分开的两件事。
 *
 * @author ocy
 */
@Data
@Schema(description = "脏数据工单闭环参数")
public class DqTicketClose
{
    /** 闭环佐证附件ID */
    @Schema(description = "闭环佐证附件ID（biz_file.file_id，bizType=ticket_evidence）；允许不传", example = "10001")
    private Long closeEvidenceFileId;

    /** 办理说明 */
    @Size(max = 500, message = "办理说明长度不能超过 500 个字符")
    @Schema(description = "办理说明，落 dq_ticket.remark；dq_ticket 没有独立的闭环说明列，故复用 remark", example = "已按招就处口径重新核对，编号规则确认无误")
    private String remark;
}
