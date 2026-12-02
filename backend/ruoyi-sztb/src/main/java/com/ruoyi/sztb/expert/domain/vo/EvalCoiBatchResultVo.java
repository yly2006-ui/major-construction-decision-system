package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 批量申报·单条处理结果
 *
 * <p>批量申报整批在一个事务里：参数非法或写库失败会整批回滚并抛错。
 * 但「该任务已经提交过问卷」不算失败，按 {@code skipped} 返回，
 * 免得专家因为某几个任务早先已交过而整批提交不了。
 *
 * @author yly
 */
@Schema(description = "COI 批量申报·单条处理结果")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiBatchResultVo
{
    /** 结果：已提交 */
    public static final String RESULT_SUBMITTED = "submitted";

    /** 结果：已提交过，跳过 */
    public static final String RESULT_SKIPPED = "skipped";

    @Schema(description = "评审任务ID", example = "1")
    private Long assignId;

    @Schema(description = "问卷ID", example = "1")
    private Long surveyId;

    @Schema(description = "处理结果：submitted已提交 / skipped已提交过而跳过", example = "submitted")
    private String result;

    @Schema(description = "结果说明（中文，可直接提示给用户）", example = "已提交")
    private String message;

    /**
     * 构造单条处理结果
     *
     * @param assignId 评审任务ID
     * @param surveyId 问卷ID
     * @param result 处理结果
     * @param message 结果说明
     * @return 结果对象
     */
    public static EvalCoiBatchResultVo of(Long assignId, Long surveyId, String result, String message)
    {
        EvalCoiBatchResultVo vo = new EvalCoiBatchResultVo();
        vo.setAssignId(assignId);
        vo.setSurveyId(surveyId);
        vo.setResult(result);
        vo.setMessage(message);
        return vo;
    }
}
