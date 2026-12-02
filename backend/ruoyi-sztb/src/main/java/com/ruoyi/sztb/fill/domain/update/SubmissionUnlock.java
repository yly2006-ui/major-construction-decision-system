package com.ruoyi.sztb.fill.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 册子解锁参数（模块 04 / T04-6）
 *
 * 提交即锁（BR-FILL-05）之后要再改，只能由有权限的角色解锁。
 * 与 {@link SubmissionCollegeReject} 一样是<b>动作型入参</b>，不参与任何 entity↔vo 映射。
 * <p>
 * 解锁写一条 eval_submission_log（action=unlock，reason 必填）：解锁会放行后续修改，
 * 而修改会改变册子内容，所以理由必须留痕，否则事后无法解释「锁定后为什么变了」。
 *
 * @author ocy
 */
@Data
@Schema(description = "册子解锁参数")
public class SubmissionUnlock
{
    /** 册子ID */
    @NotNull(message = "册子ID不能为空")
    @Schema(description = "册子ID（eval_submission.submission_id）", example = "1")
    private Long submissionId;

    /** 解锁理由 */
    @NotBlank(message = "解锁理由不能为空")
    @Size(max = 1000, message = "解锁理由长度不能超过 1000 个字符")
    @Schema(description = "解锁理由（必填，会原样落 eval_submission_log.reason）")
    private String reason;
}
