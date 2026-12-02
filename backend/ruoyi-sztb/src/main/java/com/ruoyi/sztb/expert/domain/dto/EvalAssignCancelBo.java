package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 撤销评审任务入参
 *
 * <p>场景：专家迟迟不交分、或已确定无法参与评审时，教务处主动把该任务作废，
 * 让它退出「有效任务」范围（is_final_flag 置 0），从而不阻塞审定生成。
 *
 * <p>撤销与「重派」「COI 锁定」是同一类动作 —— 都让旧任务退出专家均分汇总；
 * 区别只是原因不同，所以理由必填，落审计留痕。
 *
 * @author yly
 */
@Data
@Schema(description = "撤销评审任务入参")
public class EvalAssignCancelBo
{
    @NotBlank(message = "撤销理由不能为空")
    @Size(max = 500, message = "撤销理由不能超过 500 字")
    @Schema(description = "撤销理由（必填，落审计留痕，供事后核查为什么这个专家不用评了）",
            example = "专家长期未响应，教务处多次联系未果，改由后备专家评审")
    private String reason;
}
