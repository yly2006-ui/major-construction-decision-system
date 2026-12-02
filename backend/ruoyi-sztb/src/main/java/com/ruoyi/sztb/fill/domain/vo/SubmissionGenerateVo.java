package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 册子批量生成结果视图对象（模块 04 / T04-1）
 *
 * 生成是幂等的：已存在的 (batchId, majorId) 行跳过不重建（uk_sub_batch_major）。
 * 所以「本次生成」用于确认首次结果，「生成后现有」用于确认累计结果——
 * 两者口径与模块 02 的 {@code EvalBatchScopeGenerateVo} 完全一致，不再另立一套。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "册子批量生成结果")
public class SubmissionGenerateVo
{
    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 本次新增的册子数 */
    @Schema(description = "本次新增（生成）的册子数", example = "41")
    private Integer generated;

    /** 本次跳过的册子数 */
    @Schema(description = "本次跳过（批次内该专业已有册子）的册子数", example = "0")
    private Integer skipped;

    /** 生成后该批次的册子总数 */
    @Schema(description = "生成后该批次的册子总数", example = "41")
    private Long total;
}
