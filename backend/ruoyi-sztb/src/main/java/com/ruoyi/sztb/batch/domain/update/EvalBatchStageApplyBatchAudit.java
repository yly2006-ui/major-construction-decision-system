package com.ruoyi.sztb.batch.domain.update;

import java.util.List;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

/**
 * 批次阶段逆向迁移申请批量审批参数（BR-ACAD-04 审批流制）
 *
 * <p>批量审批是「逐单独立事务、允许部分成功」：列表里每一单走
 * {@code auditStageApply} 同一套校验（行级收窄 / pending 幂等 / 申请人自审拦截），
 * 某单失败不影响其余单据，逐单返回结果明细。
 *
 * @author yly
 */
@Data
@Schema(description = "批次阶段逆向迁移申请批量审批参数")
public class EvalBatchStageApplyBatchAudit {

    /** 单批审批上限：防止一次提交把待办全打穿、也防超长事务 */
    public static final int MAX_BATCH_SIZE = 50;

    /** 审批明细列表 */
    @NotEmpty(message = "审批明细不能为空")
    @Valid
    @Schema(description = "审批明细列表，单批最多 " + MAX_BATCH_SIZE + " 条")
    private List<EvalBatchStageApplyBatchAuditItem> items;

    /**
     * 批量审批明细项
     *
     * @author yly
     */
    @Data
    @Schema(description = "批量审批明细项")
    public static class EvalBatchStageApplyBatchAuditItem {

        /** 申请单ID */
        @Schema(description = "申请单ID", example = "5")
        private Long applyId;

        /** 是否通过（true 通过 / false 驳回） */
        @Schema(description = "审批结论：true 通过 / false 驳回", example = "true")
        private Boolean approved;

        /** 审批意见（驳回时必填） */
        @Schema(description = "审批意见；驳回时必填（BR-ACAD-04 要求留痕）", example = "当前阶段数据已补全，无需回退")
        private String approveRemark;
    }
}
