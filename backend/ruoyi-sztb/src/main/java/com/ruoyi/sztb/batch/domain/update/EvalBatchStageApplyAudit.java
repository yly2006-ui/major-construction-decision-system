package com.ruoyi.sztb.batch.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 批次阶段逆向迁移申请审批参数（BR-ACAD-04 审批流制）
 *
 * 仅指定审批人（approve_user_id == 当前登录用户）可操作，且仅 pending 态可审（幂等）。
 *
 * @author ocy
 */
@Data
@Schema(description = "批次阶段逆向迁移申请审批参数")
public class EvalBatchStageApplyAudit {

    /** 是否通过（true 通过 / false 驳回） */
    @NotNull(message = "审批结论不能为空")
    @Schema(description = "审批结论：true 通过 / false 驳回", example = "true")
    private Boolean approved;

    /** 审批意见（驳回时必填） */
    @Size(max = 500, message = "审批意见长度不能超过 500 个字符")
    @Schema(description = "审批意见；驳回时必填（BR-ACAD-04 要求留痕）", example = "当前阶段数据已补全，无需回退")
    private String approveRemark;
}
