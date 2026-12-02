package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家评分·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "专家评分·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalScoreVo
{
    @Schema(description = "评分ID")
    private Long scoreId;

    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一份任务只能有一条评分")
    private Long assignId;

    @Schema(description = "提报册ID")
    private Long submissionId;

    @Schema(description = "被评专业ID")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "评审批次ID")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "专家姓名（关联 B 线 eval_expert，仅展示用，由 Service 批量补名）", example = "张伟")
    private String expertName;

    @Schema(description = "本次评分使用的量表版本号")
    private String scaleVersion;

    @Schema(description = "五维加权档位（1-5，服务端按 weights.* 参数计算，不接受前端传值）")
    private BigDecimal totalLevel;

    @Schema(description = "总体判断，如「维持原类」「建议升级」（材料不完整时不限制结论类别）")
    private String overallJudge;

    @Schema(description = "评语，提交时不得少于 score.commentMinLength 个字")
    private String commentText;

    @Schema(description = "评语引用的材料页码/附件名，非必填")
    private String commentRef;

    @Schema(description = "材料是否完整（1 完整 0 不完整；仅作页面提示，不限制结论类别）")
    private String materialFullFlag;

    @Schema(description = "署名姓名（对教务处/校领导实名）")
    private String signName;

    @Schema(description = "署名单位")
    private String signOrg;

    @Schema(description = "署名时间（提交时由服务端写入）")
    private Date signTime;

    @Schema(description = "状态 dict: eval_score_status（draft 暂存 submitted 已提交 withdrawn 已撤回 locked 已锁定）")
    private String scoreStatus;

    @Schema(description = "提交时间")
    private Date submitTime;

    @Schema(description = "离群标记（偏离同专业均值超过 score.outlierLevel 档时置 1）")
    private String isOutlierFlag;

    @Schema(description = "离群 z 偏移值（预留字段，供后续版本校准使用）")
    private BigDecimal outlierZ;

    @Schema(description = "五维评分明细，新增/修改时随主表一起提交（关联展示字段，非表列）")
    private List<EvalScoreDimVo> dims;
}
