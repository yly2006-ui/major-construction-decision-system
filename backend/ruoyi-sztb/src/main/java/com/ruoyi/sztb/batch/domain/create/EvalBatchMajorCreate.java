package com.ruoyi.sztb.batch.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 批次参评专业范围新增参数
 *
 * 主键 id 自增，不由前端传入；year_id / college_id 由服务层从批次与专业档案冗余带出，
 * 也不由前端传入（避免两处口径不一致）。批量生成走 scope/generate 接口。
 *
 * @author ocy
 */
@Data
@Schema(description = "批次参评专业范围新增参数")
public class EvalBatchMajorCreate {

    /** 批次ID */
    @NotNull(message = "批次不能为空")
    @Schema(description = "批次ID（eval_batch.batch_id）", example = "1")
    private Long batchId;

    /** 专业ID */
    @NotNull(message = "专业不能为空")
    @Schema(description = "专业ID（org_major.major_id）", example = "1")
    private Long majorId;

    /** 是否纳入本批次评审（1是 0否） */
    @Pattern(regexp = "^[01]$", message = "是否纳入仅允许：1是、0否")
    @Schema(description = "是否纳入本批次评审（1是 0否）；不传默认 1", example = "1")
    private String inScopeFlag;

    /** 上学年五类结论 dict: eval_verdict_category */
    @Size(max = 24, message = "五类结论长度不能超过 24 个字符")
    @Schema(description = "上学年五类结论，字典 eval_verdict_category：focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整；1.0 仅预留不消费",
            example = "focus")
    private String prevCategory;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
