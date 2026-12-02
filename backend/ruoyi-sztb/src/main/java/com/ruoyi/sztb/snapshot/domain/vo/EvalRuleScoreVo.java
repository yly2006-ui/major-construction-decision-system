package com.ruoyi.sztb.snapshot.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 规则分计算留痕·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "规则分计算留痕·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalRuleScoreVo
{
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "批次名称（A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "提报册ID")
    private Long submissionId;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "专业名称（A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "引用的快照ID（规则分以快照为输入）")
    private Long snapshotId;

    @Schema(description = "师资维度自评档位 1-5（来源：专业负责人能力表自评 fill_ability_self）")
    private Integer facultyLevel;

    @Schema(description = "课程维度自评档位 1-5（来源同上）")
    private Integer courseLevel;

    @Schema(description = "实训维度自评档位 1-5（来源同上）")
    private Integer trainingLevel;

    @Schema(description = "企业合作维度自评档位 1-5（来源同上）")
    private Integer enterpriseLevel;

    @Schema(description = "成本维度自评档位 1-5（来源同上）")
    private Integer costLevel;

    @Schema(description = "招生图综合档位 1-5（当前版本不写入，恒为空；依赖招生红线扫描功能）")
    private Integer enrollLevel;

    @Schema(description = "就业图综合档位 1-5（当前版本不写入，恒为空；依赖就业红线扫描功能）")
    private Integer employLevel;

    @Schema(description = "规则分档位值（五维自评加权重，权重走 weights.*Dim 参数；区别于专家均分——专家评分只进 expert_avg）")
    private BigDecimal ruleLevel;

    @Schema(description = "组合异常提示明细（招生强×就业弱 / 连续下滑通道）")
    private String anomalyJson;

    @Schema(description = "红线预扫描是否命中（1是）")
    private String redLineHit;

    @Schema(description = "命中红线项（逗号分隔，如 employ.match_rate）")
    private String redLineItems;

    @Schema(description = "量表版本号（取自评行的 scale_version，全册一致）")
    private String scaleVersion;

    @Schema(description = "参数版本号（可复算依据）")
    private String paramVersion;

    @Schema(description = "计算时间")
    private Date calcTime;
}
