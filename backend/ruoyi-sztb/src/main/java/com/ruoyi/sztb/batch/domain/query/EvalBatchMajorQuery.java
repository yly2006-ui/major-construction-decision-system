package com.ruoyi.sztb.batch.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次参评专业范围查询参数
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 * yearId / collegeId 是冗余列，学院台账按 collegeId 过滤（学院管理员只看本院）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次参评专业范围查询参数")
public class EvalBatchMajorQuery {

    /** 批次ID */
    @Schema(description = "批次ID（精确查询）", example = "1")
    private Long batchId;

    /** 学年ID（冗余） */
    @Schema(description = "学年ID（冗余列，按学年横向统计用）", example = "1")
    private Long yearId;

    /** 专业ID */
    @Schema(description = "专业ID（精确查询，用于回溯某专业的跨批次历史）", example = "1")
    private Long majorId;

    /** 学院ID（冗余） */
    @Schema(description = "学院ID（冗余列，学院台账过滤）", example = "1")
    private Long collegeId;

    /** 是否纳入本批次评审（1是 0否） */
    @Schema(description = "是否纳入本批次评审（1是 0否）", example = "1")
    private String inScopeFlag;

    /** 上学年五类结论 dict: eval_verdict_category */
    @Schema(description = "上学年五类结论，字典 eval_verdict_category", example = "focus")
    private String prevCategory;
}
