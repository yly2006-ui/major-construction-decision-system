package com.ruoyi.sztb.expert.domain.dto;

import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiHit;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 利益冲突申报问卷·新增/修改入参
 *
 * <p><b>校验分组</b>：本 Bo 同时服务 {@code POST}（新增）与 {@code PUT}（修改）。
 * <ul>
 *   <li>{@code Create}：{@code assignId} 必传（新增靠它定位归属的专家/专业/批次）；</li>
 *   <li>{@code Update}：{@code surveyId} 必传；{@code assignId} 及其余归属字段
 *       <b>不接受传值</b>，服务端不消费，故不标必填。</li>
 * </ul>
 * 控制器用 {@code @Validated(ValidateGroups.Create.class / Update.class)} 分流。
 * 若一律标 {@code @NotNull}，{@code @Valid} 会先于 Service 拦截，
 * 前端改问卷时只传 {@code surveyId} + 四项答案就会必返 500。
 *
 * @author yly
 */
@Schema(description = "COI 利益冲突申报问卷·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiSurveyBo
{
    /** 问卷ID（新增留空，修改必填） */
    @NotNull(message = "问卷ID不能为空", groups = ValidateGroups.Update.class)
    @Schema(description = "问卷ID，新增留空、修改必填", example = "1")
    private Long surveyId;

    /** 评审任务ID（仅新增必传：用来定位归属；修改时服务端从库回填并禁止改动） */
    @NotNull(message = "评审任务ID（eval_review_assign.assign_id）不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一个任务只能有一份问卷；仅新增必传，修改时忽略", example = "1")
    private Long assignId;

    /** 专家ID（服务端从分配单带出，不接受前端传值） */
    @Schema(description = "专家ID，服务端从分配单带出，不接受前端传值", example = "1")
    private Long expertId;

    /** 被评专业ID（服务端从分配单带出，不接受前端传值） */
    @Schema(description = "被评专业ID，服务端从分配单带出，不接受前端传值", example = "1")
    private Long majorId;

    /** 批次ID（服务端从分配单带出，不接受前端传值） */
    @Schema(description = "评审批次ID，服务端从分配单带出，不接受前端传值", example = "1")
    private Long batchId;

    /** 本校任职（1是 0否） */
    @JsonProperty("qGraduate")
    @Schema(description = "本校任职（1是 0否），强制项", example = "0")
    private String qGraduate;

    /** 合作企业任职（1是 0否） */
    @JsonProperty("qEnterprise")
    @Schema(description = "合作企业任职（1是 0否），强制项", example = "1")
    private String qEnterprise;

    /** 近三年横向课题（1是 0否） */
    @JsonProperty("qProject")
    @Schema(description = "近三年横向课题（1是 0否），强制项", example = "0")
    private String qProject;

    /** 师生关系（1是 0否） */
    @JsonProperty("qStudent")
    @Schema(description = "师生关系（1是 0否），强制项", example = "0")
    private String qStudent;

    /** 是否任一项命中（1是 0否） */
    @Schema(description = "是否任一项命中（1是 0否），由四项自动推导，不接受前端传值", example = "1")
    private String hitFlag;

    /** 是否主动申报回避（1是 0否） */
    @Schema(description = "是否主动申报回避（1是 0否）", example = "1")
    private String declareAvoid;

    /** 提交时间 */
    @Schema(description = "提交时间，为空表示未提交（未提交不可进入评分界面）；提交后问卷锁定", example = "2026-09-17 10:00:00")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date submitTime;

    /** 命中明细（随问卷一起提交） */
    @Schema(description = "命中明细列表，随问卷一起提交；四项中为「是」的项应各给一条明细")
    private List<EvalCoiHit> hits;
}
