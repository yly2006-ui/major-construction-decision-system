package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策单·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "决策单·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class DecisionOrderVo
{
    @Schema(description = "决策单ID")
    private Long orderId;

    @Schema(description = "决策单编号")
    private String orderCode;

    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "学年ID")
    private Long yearId;

    @Schema(description = "学年名称（关联 A 线 eval_school_year，仅展示用，由 Service 批量补名）", example = "2026-2027 学年")
    private String yearName;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "学院ID（冗余）")
    private Long collegeId;

    @Schema(description = "学院名称（关联 A 线 org_college，仅展示用，由 Service 批量补名）", example = "经济与管理学院")
    private String collegeName;

    @Schema(description = "来源审定记录ID")
    private Long verdictId;

    @Schema(description = "分类结论 dict: eval_verdict_category")
    private String category;

    @Schema(description = "结论摘要（依据摘要）")
    private String conclusion;

    @Schema(description = "资源政策提示")
    private String resourcePolicy;

    @Schema(description = "加权分")
    private BigDecimal score;

    @Schema(description = "上学年类别")
    private String lastYearCategory;

    @Schema(description = "上学年决策单ID（跨学年滚动链路）")
    private Long prevOrderId;

    @Schema(description = "上学年决策单加权分（与上年对比用，读时由 prevOrderId 带出，不落列）", example = "4.2000")
    private BigDecimal lastYearScore;

    @Schema(description = "状态 dict: eval_order_status（active执行中 rolling续办 closed已闭环）")
    private String orderStatus;

    @Schema(description = "教务处是否调整过（1是）")
    private String adjustFlag;

    @Schema(description = "调整理由（留痕）")
    private String adjustReason;

    @Schema(description = "复盘频率 dict: eval_review_freq（monthly月度 quarterly季度 yearly年度）")
    private String reviewFreq;
}
