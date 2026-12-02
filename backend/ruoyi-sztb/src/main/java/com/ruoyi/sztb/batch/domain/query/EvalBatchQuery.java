package com.ruoyi.sztb.batch.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 评审批次查询参数
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "评审批次查询参数")
public class EvalBatchQuery {

    /** 批次号，如 B-2026-2027 */
    @Schema(description = "批次号（模糊查询），如 B-2026-2027", example = "B-2026-2027")
    private String batchCode;

    /** 批次规范名 */
    @Schema(description = "批次规范名（模糊查询）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    /** 学年ID */
    @Schema(description = "学年ID（精确查询）", example = "1")
    private Long yearId;

    /** 批次类型 dict: eval_batch_type */
    @Schema(description = "批次类型，字典 eval_batch_type：annual年度评审 / special专项", example = "annual")
    private String batchType;

    /** 阶段 dict: eval_batch_stage */
    @Schema(description = "阶段，字典 eval_batch_stage：prepare筹备 / filling填报期 / snapshot快照定格 / reviewing评审期 / verdict审定 / list_lock清单锁定 / archived归档",
            example = "reviewing")
    private String stage;
}
