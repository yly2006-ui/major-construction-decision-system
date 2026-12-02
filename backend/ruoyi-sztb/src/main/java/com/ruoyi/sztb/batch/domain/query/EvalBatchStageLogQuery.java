package com.ruoyi.sztb.batch.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次阶段迁移留痕查询参数
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 * batchId 是唯一常用的过滤条件，其余字段供审计追溯用。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次阶段迁移留痕查询参数")
public class EvalBatchStageLogQuery {

    /** 批次ID */
    @Schema(description = "批次ID（精确查询，最常用）", example = "1")
    private Long batchId;

    /** 原阶段 dict: eval_batch_stage */
    @Schema(description = "原阶段，字典 eval_batch_stage", example = "prepare")
    private String fromStage;

    /** 新阶段 dict: eval_batch_stage */
    @Schema(description = "新阶段，字典 eval_batch_stage", example = "filling")
    private String toStage;

    /** 是否顺向迁移（1顺向 0逆向） */
    @Schema(description = "是否顺向迁移（1顺向 0逆向）；传 0 可筛出全部逆向迁移记录", example = "0")
    private String forwardFlag;
}
