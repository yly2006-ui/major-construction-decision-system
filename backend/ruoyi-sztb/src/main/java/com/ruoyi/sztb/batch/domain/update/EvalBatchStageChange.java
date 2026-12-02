package com.ruoyi.sztb.batch.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 批次阶段迁移参数（BR-ACAD-04）
 *
 * 顺向/逆向由服务端比对当前阶段的序位自动判定，前端只传目标阶段。
 * secondApproveBy 仅在逆向迁移时必填（缺失则整笔事务回滚）；
 * reason 在逆向迁移时必填，顺向可选。
 *
 * @author ocy
 */
@Data
@Schema(description = "批次阶段迁移参数")
public class EvalBatchStageChange {

    /** 目标阶段 dict: eval_batch_stage */
    @NotBlank(message = "目标阶段不能为空")
    @Size(max = 24, message = "阶段长度不能超过 24 个字符")
    @Schema(description = "目标阶段，字典 eval_batch_stage：prepare筹备 / filling填报期 / snapshot快照定格 / reviewing评审期 / verdict审定 / list_lock清单锁定 / archived归档",
            example = "filling")
    private String toStage;

    /** 迁移理由 */
    @Size(max = 500, message = "迁移理由长度不能超过 500 个字符")
    @Schema(description = "迁移理由；逆向迁移必填（BR-ACAD-04 要求留痕）", example = "填报数据大面积缺失，回退补充")
    private String reason;

    /** 二级审批人用户ID */
    @Schema(description = "二级审批人用户ID；**逆向迁移必填**，缺失则拒绝（BR-ACAD-04）；顺向传了也会被忽略", example = "1")
    private Long secondApproveBy;
}
