package com.ruoyi.sztb.expert.domain.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 利益冲突申报问卷·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * <p>⚠️ {@code q*} 四个字段必须显式标 {@link JsonProperty}：Jackson 的
 * legacy bean naming 会把「首字母小写 + 第二个字母大写」的字段名降级成全小写
 * （{@code qGraduate} → {@code qgraduate}），前端按 {@code qGraduate} 取值恒为 undefined。
 * 实体 {@code EvalCoiSurvey} 与入参 {@code EvalCoiSurveyBo} 同样已标注，三处缺一不可。
 *
 * @author yly
 */
@Schema(description = "COI 利益冲突申报问卷·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiSurveyVo
{
    @Schema(description = "问卷ID")
    private Long surveyId;

    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一个任务只能有一份问卷")
    private Long assignId;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "专家姓名（关联 B 线 eval_expert，仅展示用，由 Service 批量补名）", example = "张伟")
    private String expertName;

    @Schema(description = "被评专业ID")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "评审批次ID")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @JsonProperty("qGraduate")
    @Schema(description = "本校任职（1是 0否），强制项")
    private String qGraduate;

    @JsonProperty("qEnterprise")
    @Schema(description = "合作企业任职（1是 0否），强制项")
    private String qEnterprise;

    @JsonProperty("qProject")
    @Schema(description = "近三年横向课题（1是 0否），强制项")
    private String qProject;

    @JsonProperty("qStudent")
    @Schema(description = "师生关系（1是 0否），强制项")
    private String qStudent;

    @Schema(description = "是否任一项命中（1是 0否），由四项自动推导，不接受前端传值")
    private String hitFlag;

    @Schema(description = "是否主动申报回避（1是 0否）")
    private String declareAvoid;

    @Schema(description = "提交时间，为空表示未提交（未提交不可进入评分界面）；提交后问卷锁定")
    private Date submitTime;

    @Schema(description = "命中明细列表，随问卷一起提交；四项中为「是」的项应各给一条明细（关联展示字段，非表列）")
    private List<EvalCoiHitVo> hits;
}
