package com.ruoyi.sztb.expert.domain.entity;

import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家评分维度明细 eval_score_dim（模块 05 / T05-6）
 *
 * 一条评分对应五行（师资/课程/实训/企业合作/成本），档位 1-5，
 * 与 uk_sd_score_dim(score_id, dim_code) 一起保证「一评分一维度只一行」。
 *
 * 本表只有 create_time，没有 create_by/update_* 等审计字段，故不继承 BaseEntity。
 *
 * @author yly
 */
@Schema(description = "专家评分维度明细")
@TableName("eval_score_dim")
@Getter
@Setter
@NoArgsConstructor
public class EvalScoreDim
{
    /** 主键 */
    @Schema(description = "明细ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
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
