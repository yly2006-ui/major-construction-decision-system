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
 * 审定记录 eval_verdict（模块 06 ）
 *
 * 一批次一专业一条（uk_verdict_batch_major）。承载判定树结论
 * （L1>L2>L3 短路，只落一个 hit_level）、滞回带说明、系统建议与教务处最终类别。
 *
 * @author yly
 */
@Schema(description = "审定记录")
@TableName("eval_verdict")
@Getter
@Setter
@NoArgsConstructor
public class EvalVerdict extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 审定记录ID */
    @Schema(description = "审定记录ID", example = "1")
    @TableId(value = "verdict_id", type = IdType.AUTO)
    private Long verdictId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 提报册ID */
    @Schema(description = "提报册ID", example = "1")
    private Long submissionId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 学院ID */
    @Schema(description = "学院ID（冗余，台账过滤）", example = "1")
    private Long collegeId;

    /** 评审所用快照ID */
    @Schema(description = "评审所用快照ID（证据链第一层）", example = "1")
    private Long snapshotId;

    /** 规则分档位 */
    @Schema(description = "规则分档位（= 专业负责人能力表五维自评的加权重，非专家评分）", example = "4.20")
    private BigDecimal ruleLevel;

    /** 专家均分档位 */
    @Schema(description = "专家均分档位（专家按五维打分，仅计 is_final_flag=1 的任务）", example = "4.20")
    private BigDecimal expertAvgLevel;

    /** 加权分计算值 */
    @Schema(description = "加权分计算值（归一化口径：((自评规则分-1)/4×权重 + (专家均分-1)/4×权重)×5，"
            + "默认 0.4/0.6，域 [0,5]；权重与阈值取快照定格值）", example = "4.20")
    private BigDecimal weightedScore;

    /** 有效专家数 */
    @Schema(description = "有效专家数（is_final_flag=1 且已提交）", example = "3")
    private Integer expertCount;

    /** 离群专家提示 */
    @Schema(description = "离群专家提示 JSON（偏离均值>1.5 档）")
    private String expertOutlierJson;

    /** L1 红线命中 */
    @Schema(description = "L1 红线命中（1是）", example = "0")
    private String l1Hit;

    /** L1 判定依据摘要 */
    @Schema(description = "L1 判定依据摘要（哪条红线+关键数据）")
    private String l1Detail;

    /** L2 战略需求命中 */
    @Schema(description = "L2 战略需求清单命中（1是）", example = "0")
    private String l2Hit;

    /** L2 依据 */
    @Schema(description = "L2 依据（战略需求清单命中项）")
    private String l2Detail;

    /** L3 按加权分划类 */
    @Schema(description = "L3 按加权分划类 dict: eval_verdict_category", example = "focus")
    private String l3Category;

    /** 最终命中层级 */
    @Schema(description = "最终命中层级（L1/L2/L3，短路求值只落一个）", example = "L3")
    private String hitLevel;

    /** 上学年类别 */
    @Schema(description = "上学年类别（滞回带输入）", example = "incubating")
    private String prevCategory;

    /** 滞回带说明 */
    @Schema(description = "滞回带说明（缓冲带内维持上学年类别）")
    private String hysteresisNote;

    /** 系统建议类别 */
    @Schema(description = "系统建议类别 dict: eval_verdict_category", example = "focus")
    private String sysSuggest;

    /** 判定依据摘要 */
    @Schema(description = "判定依据摘要（自动生成：命中层级+关键数据）")
    private String sysSuggestReason;

    /** 教务处最终类别 */
    @Schema(description = "教务处最终类别 dict: eval_verdict_category（可调整，须留理由）", example = "focus")
    private String finalCategory;

    /** 映射的三张清单类型 */
    @Schema(description = "映射的三张清单类型 dict: eval_list_type", example = "key_build")
    private String listType;

    /** 是否附整改观察期 */
    @Schema(description = "是否附整改观察期（1是，L1 命中后可附）", example = "0")
    private String observationFlag;

    /** 整改观察期年数 */
    @Schema(description = "整改观察期年数（如 1 年）", example = "1")
    private Integer observationYears;

    /** 是否人工调整 */
    @Schema(description = "是否人工调整（1是，必须填理由）", example = "0")
    private String adjustFlag;

    /** 调整理由 */
    @Schema(description = "调整理由（留痕）")
    private String adjustReason;

    /** 审定人 */
    @Schema(description = "审定人（教务处）", example = "201")
    private Long decisionUserId;

    /** 审定时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "审定时间")
    private Date decisionTime;

    /** 审定状态 */
    @Schema(description = "状态 dict: eval_verdict_status（draft 待审 / college_audit 学院审核中 / cross_audit 交叉审核中 / office_audit 教务处审定中 / approved 已审定 / published 已发布）",
            example = "approved")
    private String verdictStatus;

    /** 量表版本号 */
    @Schema(description = "量表版本号", example = "AS-1.0")
    private String scaleVersion;

    /** 参数版本号 */
    @Schema(description = "参数版本号（阈值/权重/判定树版本）")
    private String paramVersion;
}
