package com.ruoyi.sztb.fill.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 学院初审驳回参数（模块 04 / T04-6）
 *
 * 驳回是<b>动作型入参</b>，不是实体字段的补丁，所以它不进任何 MapStruct 的
 * entity↔vo 映射，也刻意不带 fromStatus / toStatus——状态机由服务层按
 * college_audit → rejected 固定迁移，让调用方指定状态等于把状态机交给前端。
 * <p>
 * 效果：册子回到 draft 供专业修改，rejectCount +1，并写一条
 * eval_submission_log（action=college_reject，reason 必填，BR-FILL-05）。
 *
 * @author ocy
 */
@Data
@Schema(description = "学院初审驳回参数")
public class SubmissionCollegeReject
{
    /** 册子ID */
    @NotNull(message = "册子ID不能为空")
    @Schema(description = "册子ID（eval_submission.submission_id）", example = "1")
    private Long submissionId;

    /** 驳回理由 */
    @NotBlank(message = "驳回理由不能为空")
    @Size(max = 1000, message = "驳回理由长度不能超过 1000 个字符")
    @Schema(description = "驳回理由（BR-FILL-05 必填，会原样落 eval_submission_log.reason 供专业查看）")
    private String reason;

    /** 定位字段 */
    @Size(max = 200, message = "定位字段长度不能超过 200 个字符")
    @Schema(description = "定位字段（可选，把驳回定位到具体字段/卡片，便于前端跳转）", example = "posts[0].eduReq")
    private String fieldPath;
}
