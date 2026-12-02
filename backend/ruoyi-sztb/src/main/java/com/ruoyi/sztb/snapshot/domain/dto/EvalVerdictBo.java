package com.ruoyi.sztb.snapshot.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 审定记录·新增/修改入参（不含审计字段，主键可空）
 *
 * @author yly
 */
@Schema(description = "审定记录·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalVerdictBo
{
    @Schema(description = "审定记录ID，新增留空、修改必填")
    private Long verdictId;

    @NotNull(message = "批次ID不能为空")
    @Schema(description = "批次ID")
    private Long batchId;

    @NotNull(message = "学年ID不能为空")
    @Schema(description = "学年ID")
    private Long yearId;

    @NotNull(message = "提报册ID不能为空")
    @Schema(description = "提报册ID")
    private Long submissionId;

    @NotNull(message = "专业ID不能为空")
    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "学院ID（冗余，台账过滤）")
    private Long collegeId;

    @Schema(description = "评审所用快照ID（证据链第一层）")
    private Long snapshotId;

    @Schema(description = "规则分档位（= 专业负责人能力表五维自评的加权重，非专家评分）")
    private BigDecimal ruleLevel;

    @Schema(description = "专家均分档位（专家按五维打分，仅计 is_final_flag=1 的任务）")
    private BigDecimal expertAvgLevel;

    @Schema(description = "加权分计算值（自评规则分×40% + 专家均分×60%，比例走参数）")
    private BigDecimal weightedScore;

    @Schema(description = "有效专家数（is_final_flag=1 且已提交）")
    private Integer expertCount;

    @Schema(description = "离群专家提示 JSON（偏离均值>1.5 档）")
    private String expertOutlierJson;

    @Schema(description = "L1 红线命中（1是）")
    private String l1Hit;

    @Size(max = 500, message = "L1 判定依据摘要（哪条红线+关键数据）最长500个字符")
    @Schema(description = "L1 判定依据摘要（哪条红线+关键数据）")
    private String l1Detail;

    @Schema(description = "L2 战略需求清单命中（1是）")
    private String l2Hit;

    @Size(max = 500, message = "L2 依据（战略需求清单命中项）最长500个字符")
    @Schema(description = "L2 依据（战略需求清单命中项）")
    private String l2Detail;

    @Size(max = 24, message = "L3 按加权分划类 dict: eval_verdict_category最长24个字符")
    @Schema(description = "L3 按加权分划类 dict: eval_verdict_category")
    private String l3Category;

    @Size(max = 8, message = "最终命中层级（L1/L2/L3最长8个字符")
    @Schema(description = "最终命中层级（L1/L2/L3，短路求值只落一个）")
    private String hitLevel;

    @Size(max = 24, message = "上学年类别（滞回带输入）最长24个字符")
    @Schema(description = "上学年类别（滞回带输入）")
    private String prevCategory;

    @Size(max = 500, message = "滞回带说明（缓冲带内维持上学年类别）最长500个字符")
    @Schema(description = "滞回带说明（缓冲带内维持上学年类别）")
    private String hysteresisNote;

    @Size(max = 24, message = "系统建议类别 dict: eval_verdict_category最长24个字符")
    @Schema(description = "系统建议类别 dict: eval_verdict_category")
    private String sysSuggest;

    @Size(max = 1000, message = "判定依据摘要（自动生成：命中层级+关键数据）最长1000个字符")
    @Schema(description = "判定依据摘要（自动生成：命中层级+关键数据）")
    private String sysSuggestReason;

    @Size(max = 24, message = "教务处最终类别 dict: eval_verdict_category（可调整最长24个字符")
    @Schema(description = "教务处最终类别 dict: eval_verdict_category（可调整，须留理由）")
    private String finalCategory;

    @Size(max = 24, message = "映射的三张清单类型 dict: eval_list_type最长24个字符")
    @Schema(description = "映射的三张清单类型 dict: eval_list_type")
    private String listType;

    @Schema(description = "是否附整改观察期（1是，L1 命中后可附）")
    private String observationFlag;

    @Schema(description = "整改观察期年数（如 1 年）")
    private Integer observationYears;

    @Schema(description = "是否人工调整（1是，必须填理由）")
    private String adjustFlag;

    @Size(max = 1000, message = "调整理由（留痕）最长1000个字符")
    @Schema(description = "调整理由（留痕）")
    private String adjustReason;

    @Schema(description = "审定人（教务处）")
    private Long decisionUserId;

    @Schema(description = "审定时间")
    private Date decisionTime;

    @Size(max = 24, message = "状态 dict: eval_verdict_status（draft 待审 / college_audit 学院审核中 / cross_audit 交叉审核中 / office_audit 教务处审定中 / approved 已审定 / published 已发布）最长24个字符")
    @Schema(description = "状态 dict: eval_verdict_status（draft 待审 / college_audit 学院审核中 / cross_audit 交叉审核中 / office_audit 教务处审定中 / approved 已审定 / published 已发布）")
    private String verdictStatus;

    @Size(max = 24, message = "量表版本号最长24个字符")
    @Schema(description = "量表版本号")
    private String scaleVersion;

    @Size(max = 24, message = "参数版本号（阈值/权重/判定树版本）最长24个字符")
    @Schema(description = "参数版本号（阈值/权重/判定树版本）")
    private String paramVersion;
}
