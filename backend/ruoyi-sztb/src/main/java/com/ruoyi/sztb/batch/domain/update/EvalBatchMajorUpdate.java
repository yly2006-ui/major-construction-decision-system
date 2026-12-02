package com.ruoyi.sztb.batch.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 批次参评专业范围修改参数
 *
 * 只传需要变更的字段，未传字段保持原值。
 * batch_id 与 major_id 是唯一键的两半，不可改动 —— 换专业等于删一行再加一行，
 * 而本表无 del_flag 且不提供删除，请用 in_scope_flag='0' 排除。
 *
 * @author ocy
 */
@Data
@Schema(description = "批次参评专业范围修改参数")
public class EvalBatchMajorUpdate {

    /** 自增主键 */
    @NotNull(message = "主键不能为空")
    @Schema(description = "自增主键", example = "1")
    private Long id;

    /** 是否纳入本批次评审（1是 0否） */
    @Pattern(regexp = "^[01]$", message = "是否纳入仅允许：1是、0否")
    @Schema(description = "是否纳入本批次评审（1是 0否）；排除某专业用 0，不用删除", example = "0")
    private String inScopeFlag;

    /** 上学年五类结论 dict: eval_verdict_category */
    @Size(max = 24, message = "五类结论长度不能超过 24 个字符")
    @Schema(description = "上学年五类结论，字典 eval_verdict_category；1.0 仅预留不消费", example = "focus")
    private String prevCategory;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
