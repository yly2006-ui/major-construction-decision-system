package com.ruoyi.sztb.batch.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次参评专业范围视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次参评专业范围视图对象")
public class EvalBatchMajorVo {

    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    private Long id;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学年ID（冗余） */
    @Schema(description = "学年ID（冗余列）", example = "1")
    private Long yearId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 学院ID（冗余） */
    @Schema(description = "学院ID（冗余列）", example = "1")
    private Long collegeId;

    /** 是否纳入本批次评审（1是 0否） */
    @Schema(description = "是否纳入本批次评审（1是 0否）", example = "1")
    private String inScopeFlag;

    /** 上学年五类结论 dict: eval_verdict_category */
    @Schema(description = "上学年五类结论，字典 eval_verdict_category；1.0 仅预留不消费", example = "focus")
    private String prevCategory;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
