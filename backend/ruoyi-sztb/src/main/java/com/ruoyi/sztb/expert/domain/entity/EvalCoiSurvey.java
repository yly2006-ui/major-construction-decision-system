package com.ruoyi.sztb.expert.domain.entity;

import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 利益冲突申报问卷对象 eval_coi_survey
 *
 * COI 双防线的第一道：专家在评分前必须如实申报四项关系。
 * 四项中任一为「是」即视为命中（hit_flag=1），应申请回避。
 * 未提交（submit_time 为空）不允许进入评分界面。
 *
 * 约束：
 * 1. uk_coi_assign——一个评审任务只能有一份问卷；
 * 2. 四项 q_* 为强制项，不允许留空（char(1)，0否 1是）；
 * 3. 提交后锁定，不允许再修改。
 *
 * @author yly
 */
@Schema(description = "COI 利益冲突申报问卷")
@TableName("eval_coi_survey")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiSurvey extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 问卷ID */
    @Schema(description = "问卷ID", example = "1")
    @TableId(value = "survey_id", type = IdType.AUTO)
    private Long surveyId;

    /** 评审任务ID */
    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一个任务只能有一份问卷", example = "1")
    private Long assignId;

    /** 专家ID */
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 被评专业ID */
    @Schema(description = "被评专业ID", example = "1")
    private Long majorId;

    /** 批次ID */
    @Schema(description = "评审批次ID", example = "1")
    private Long batchId;

    /** 本校任职（1是 0否）。字段名沿用设计稿 {@code q_graduate} */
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

    /** 是否任一项命中（1是） */
    @Schema(description = "是否任一项命中（1是 0否），由四项自动推导，不接受前端传值", example = "1")
    private String hitFlag;

    /** 是否主动申报回避（1是） */
    @Schema(description = "是否主动申报回避（1是 0否）", example = "1")
    private String declareAvoid;

    /** 提交时间 */
    @Schema(description = "提交时间，为空表示未提交（未提交不可进入评分界面）；提交后问卷锁定", example = "2026-09-17 10:00:00")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date submitTime;

    /** 命中明细（非数据库字段，随问卷一起提交与返回） */
    @Schema(description = "命中明细列表，随问卷一起提交；四项中为「是」的项应各给一条明细")
    @TableField(exist = false)
    private List<EvalCoiHit> hits;
}
