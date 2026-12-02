package com.ruoyi.sztb.snapshot.domain.entity;

import java.math.BigDecimal;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 规则分计算留痕 eval_rule_score（模块 06）
 *
 * 规则分以**快照**为输入（snapshot_id）；五维档位取**专业负责人能力表自评**（fill_ability_self，
 * 2026-09-26 会议拍板），按 weights.*Dim 加权得出档位值；专家评分不进规则分（只进 expert_avg）。
 * 档位化存储（1-5 档两位小数），不存裸小数。一册一条（uk_rs_sub）。
 *
 * @author yly
 */
@Schema(description = "规则分计算留痕")
@TableName("eval_rule_score")
@Getter
@Setter
@NoArgsConstructor
public class EvalRuleScore extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 提报册ID */
    @Schema(description = "提报册ID", example = "1")
    private Long submissionId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 引用的快照ID */
    @Schema(description = "引用的快照ID（规则分以快照为输入）", example = "1")
    private Long snapshotId;

    /** 师资维度自评档位 */
    @Schema(description = "师资维度自评档位 1-5（来源：专业负责人能力表自评）", example = "4")
    private Integer facultyLevel;

    /** 课程维度自评档位 */
    @Schema(description = "课程维度自评档位 1-5（来源同上）", example = "5")
    private Integer courseLevel;

    /** 实训维度自评档位 */
    @Schema(description = "实训维度自评档位 1-5（来源同上）", example = "4")
    private Integer trainingLevel;

    /** 企业合作维度自评档位 */
    @Schema(description = "企业合作维度自评档位 1-5（来源同上）", example = "4")
    private Integer enterpriseLevel;

    /** 成本维度自评档位 */
    @Schema(description = "成本维度自评档位 1-5（来源同上）", example = "4")
    private Integer costLevel;

    /** 招生图综合档位 */
    @Schema(description = "招生图综合档位 1-5（当前版本不写入，恒为空；依赖招生红线扫描功能）", example = "4")
    private Integer enrollLevel;

    /** 就业图综合档位 */
    @Schema(description = "就业图综合档位 1-5（当前版本不写入，恒为空；依赖就业红线扫描功能）", example = "4")
    private Integer employLevel;

    /** 规则分档位值 */
    @Schema(description = "规则分档位值（五维自评加权重，权重走 weights.*Dim 参数；区别于专家均分）", example = "4.20")
    private BigDecimal ruleLevel;

    /** 组合异常提示 */
    @Schema(description = "组合异常提示明细（招生强×就业弱 / 连续下滑通道）")
    private String anomalyJson;

    /** 红线预扫描命中 */
    @Schema(description = "红线预扫描是否命中（1是）", example = "0")
    private String redLineHit;

    /** 命中红线项 */
    @Schema(description = "命中红线项（逗号分隔，如 employ.match_rate）", example = "employ.match_rate")
    private String redLineItems;

    /** 量表版本号 */
    @Schema(description = "量表版本号（取自评行的 scale_version，全册一致）", example = "AS-1.0")
    private String scaleVersion;

    /** 参数版本号 */
    @Schema(description = "参数版本号（可复算依据）")
    private String paramVersion;

    /** 计算时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "计算时间")
    private Date calcTime;
}
