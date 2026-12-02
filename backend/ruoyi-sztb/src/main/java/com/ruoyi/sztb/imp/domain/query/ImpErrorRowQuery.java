package com.ruoyi.sztb.imp.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入失败行查询参数（差异报告明细）
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入失败行查询参数")
public class ImpErrorRowQuery {

    /** 导入批次ID */
    @Schema(description = "导入批次ID（精确查询）", example = "1")
    private Long importId;

    /** 命中规则 dict: eval_dq_rule */
    @Schema(description = "命中规则，字典 eval_dq_rule：format / required / enum / range / cross_table / timeliness",
            example = "enum")
    private String ruleCode;

    /** 源文件行号 */
    @Schema(description = "源文件行号（精确查询）", example = "12")
    private Integer sourceRowNo;

    /** 生成的脏数据工单ID */
    @Schema(description = "脏数据工单ID（精确查询）：看某张工单挂了哪些失败行", example = "1")
    private Long ticketId;

    /** 是否仅看未派工单的失败行 */
    @Schema(description = "是否仅看尚未生成工单的失败行（1是）：派单前的待派清单；与 ticketId 同时传时以 ticketId 为准", example = "1")
    private String ticketPendingFlag;
}
