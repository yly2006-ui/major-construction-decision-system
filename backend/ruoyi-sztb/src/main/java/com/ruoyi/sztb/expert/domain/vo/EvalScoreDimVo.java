package com.ruoyi.sztb.expert.domain.vo;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家评分维度明细·行数据
 *
 * @author yly
 */
@Schema(description = "专家评分维度明细·行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalScoreDimVo
{
    /** 主键 */
    @Schema(description = "明细ID", example = "1")
    private Long id;

    /** 评分主表ID */
    @Schema(description = "评分主表ID（eval_score.score_id）", example = "1")
    private Long scoreId;

    /** 维度编码 */
    @Schema(description = "维度 dict: eval_ability_dim（faculty 师资 course 课程 training 实训 enterprise 企业合作 cost 成本）", example = "faculty")
    private String dimCode;

    /** 档位 */
    @Schema(description = "该维度打分档位 1-5（锚点见 dim_anchor_scale）", example = "4")
    private Integer anchorLevel;

    /** 量表版本 */
    @Schema(description = "量表版本号", example = "AS-1.0")
    private String scaleVersion;

    /** 评分理由 */
    @Schema(description = "该维度评分理由（可选，建议填写以便复核）", example = "专任教师 16 人，省级人才 2 名")
    private String reasonText;

    /** 创建时间 */
    @Schema(description = "创建时间", example = "2026-12-10 16:30:00")
    private Date createTime;
}
