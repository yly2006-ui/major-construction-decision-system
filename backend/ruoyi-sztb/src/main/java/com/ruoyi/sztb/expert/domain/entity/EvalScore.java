package com.ruoyi.sztb.expert.domain.entity;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家评分主表 eval_score（模块 05 / T05-6/06）
 *
 * 一份评审任务（assign_id）只能有一条评分（uk_score_assign）。
 * 五维档位明细在 eval_score_dim，总分 total_level 由五维按 weights.* 参数加权得出。
 *
 * 约束：
 * 1. 评语不得少于 score.commentMinLength 个字；材料引用（comment_ref）非必填；
 * 2. 材料不完整（material_full_flag=0）仅作页面提示，不限制结论类别；
 * 3. 提交前必须已完成 COI 申报；提交后锁定，不允许再改。
 *
 * @author yly
 */
@Schema(description = "专家评分")
@TableName("eval_score")
@Getter
@Setter
@NoArgsConstructor
public class EvalScore extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 评分ID */
    @Schema(description = "评分ID", example = "1")
    @TableId(value = "score_id", type = IdType.AUTO)
    private Long scoreId;

    /** 评审任务ID */
    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一份任务只能有一条评分", example = "1")
    private Long assignId;

    /** 提报册ID */
    @Schema(description = "提报册ID", example = "1")
    private Long submissionId;

    /** 被评专业ID */
    @Schema(description = "被评专业ID", example = "1")
    private Long majorId;

    /** 批次ID */
    @Schema(description = "评审批次ID", example = "1")
    private Long batchId;

    /** 专家ID */
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 量表版本号 */
    @Schema(description = "本次评分使用的量表版本号", example = "AS-1.0")
    private String scaleVersion;

    /** 五维加权档位 */
    @Schema(description = "五维加权档位（1-5，服务端按 weights.* 参数计算，不接受前端传值）", example = "4.20")
    private BigDecimal totalLevel;

    /** 总体判断 */
    @Schema(description = "总体判断，如「维持原类」「建议升级」（材料不完整时不限制结论类别）", example = "维持原类")
    private String overallJudge;

    /** 评语 */
    @Schema(description = "评语，提交时不得少于 score.commentMinLength 个字", example = "该专业师资结构合理……")
    private String commentText;

    /** 材料引用 */
    @Schema(description = "评语引用的材料页码/附件名，非必填", example = "《专业建设自评报告》P12-P15")
    private String commentRef;

    /** 材料完整性 */
    @Schema(description = "材料是否完整（1 完整 0 不完整；仅作页面提示，不限制结论类别）", example = "1")
    private String materialFullFlag;

    /** 署名姓名 */
    @Schema(description = "署名姓名（对教务处/校领导实名）", example = "张海明")
    private String signName;

    /** 署名单位 */
    @Schema(description = "署名单位", example = "福建江夏学院")
    private String signOrg;

    /** 署名时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "署名时间（提交时由服务端写入）", example = "2026-12-10 16:30:00")
    private Date signTime;

    /** 评分状态 */
    @Schema(description = "状态 dict: eval_score_status（draft 暂存 submitted 已提交 withdrawn 已撤回 locked 已锁定）", example = "submitted")
    private String scoreStatus;

    /** 提交时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "提交时间", example = "2026-12-10 16:30:00")
    private Date submitTime;

    /** 离群标记 */
    @Schema(description = "离群标记（偏离同专业均值超过 score.outlierLevel 档时置 1）", example = "0")
    private String isOutlierFlag;

    /** 离群偏移 */
    @Schema(description = "离群 z 偏移值（预留字段，供后续版本校准使用）", example = "1.20")
    private BigDecimal outlierZ;

    /** 五维明细（非表字段，随详情返回） */
    @Schema(description = "五维评分明细，新增/修改时随主表一起提交")
    @TableField(exist = false)
    private List<EvalScoreDim> dims;
}
