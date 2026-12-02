package com.ruoyi.sztb.batch.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次参评专业范围生成结果视图对象
 *
 * 范围生成是幂等的：已存在的 (batchId, majorId) 行跳过不重建。
 * 所以「本次生成」用于确认首次结果，「批次现有」用于确认累计结果。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次参评专业范围生成结果")
public class EvalBatchScopeGenerateVo {

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 本次新增的范围行数 */
    @Schema(description = "本次新增的范围行数", example = "41")
    private Integer generated;

    /** 本次跳过的已存在行数 */
    @Schema(description = "本次跳过（选定专业已在本批次范围内）的行数", example = "0")
    private Integer skipped;

    /** 生成后该批次的范围行总数 */
    @Schema(description = "生成后该批次的范围行总数", example = "41")
    private Long total;
}
