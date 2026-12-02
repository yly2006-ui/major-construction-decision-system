package com.ruoyi.sztb.batch.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 批次阶段逆向迁移申请参数（BR-ACAD-04 审批流制）
 *
 * 逆向迁移不再即时生效：本参数用于生成一条待审批的申请单，批次阶段暂不改变。
 * 顺向迁移不走本接口（顺向仍由 changeStage 即时推进）。
 *
 * @author ocy
 */
@Data
@Schema(description = "批次阶段逆向迁移申请参数")
public class EvalBatchStageApplyCreate {

    /** 目标阶段 dict: eval_batch_stage */
    @NotBlank(message = "目标阶段不能为空")
    @Size(max = 24, message = "阶段长度不能超过 24 个字符")
    @Schema(description = "目标阶段，字典 eval_batch_stage；必须比当前阶段序位更靠前（逆向）", example = "filling")
    private String toStage;

    /** 迁移理由 */
    @NotBlank(message = "逆向迁移必须填写迁移理由")
    @Size(max = 500, message = "迁移理由长度不能超过 500 个字符")
    @Schema(description = "迁移理由（逆向必填，BR-ACAD-04 要求留痕）", example = "填报数据大面积缺失，回退补充")
    private String reason;

    /** 二级审批人用户ID */
    @NotNull(message = "逆向迁移必须指定二级审批人")
    @Schema(description = "二级审批人用户ID（逆向必填；提交时校验存在/未软删/未停用）", example = "2")
    private Long secondApproveBy;
}
