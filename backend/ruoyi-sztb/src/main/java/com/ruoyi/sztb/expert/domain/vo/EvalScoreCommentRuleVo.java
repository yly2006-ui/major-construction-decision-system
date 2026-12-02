package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家评分·评语字数口径
 *
 * <p>给评分页取提示与前端拦截口径用，避免前端把 50 写死：参数
 * {@code score.commentMinLength} 是唯一真源，改参数（含改为 0 取消下限）
 * 后前端提示与拦截自动跟随，不用发版。
 *
 * @author yly
 */
@Schema(description = "专家评分·评语字数口径")
@Getter
@Setter
@NoArgsConstructor
public class EvalScoreCommentRuleVo
{
    @Schema(description = "评语字数下限（参数 score.commentMinLength）；0 表示不设下限，仅要求评语非空", example = "50")
    private Integer minLength;

    @Schema(description = "是否不设字数下限（minLength=0 时为 true）", example = "false")
    private Boolean unlimited;
}
