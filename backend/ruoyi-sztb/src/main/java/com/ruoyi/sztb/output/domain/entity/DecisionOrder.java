package com.ruoyi.sztb.output.domain.entity;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 决策单 decision_order（模块 07）
 *
 * 每个专业一张决策单：本年结论 + 得分 + 与上年对比 + 行动任务；跨学年滚动（prev_order_id 链路）。
 * 行动任务的进度由专业负责人自填，**不做"是否真完成"的硬校验**。
 *
 * @author yly
 */
@Schema(description = "决策单")
@TableName("decision_order")
@Getter
@Setter
@NoArgsConstructor
public class DecisionOrder extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "决策单ID", example = "1")
    @TableId(value = "order_id", type = IdType.AUTO)
    private Long orderId;

    /** 决策单编号 */
    @Schema(description = "决策单编号", example = "DO-2026-001")
    private String orderCode;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 学院ID（冗余） */
    @Schema(description = "学院ID（冗余）", example = "1")
    private Long collegeId;

    /** 来源审定记录ID */
    @Schema(description = "来源审定记录ID", example = "1")
    private Long verdictId;

    /** 分类结论 dict: eval_verdict_category */
    @Schema(description = "分类结论 dict: eval_verdict_category", example = "focus")
    private String category;

    /** 结论摘要（依据摘要） */
    @Schema(description = "结论摘要（依据摘要）", example = "加权分 4.20，按分界线划为重点强化")
    private String conclusion;

    /** 资源政策提示 */
    @Schema(description = "资源政策提示", example = "重点强化型生均资源系数 1.2")
    private String resourcePolicy;

    /** 加权分 */
    @Schema(description = "加权分", example = "4.20")
    private BigDecimal score;

    /** 上学年类别 */
    @Schema(description = "上学年类别", example = "incubating")
    private String lastYearCategory;

    /** 上学年决策单ID（跨学年滚动链路） */
    @Schema(description = "上学年决策单ID（跨学年滚动链路）")
    private Long prevOrderId;

    /** 状态 dict: eval_order_status（active执行中 rolling续办 closed已闭环） */
    @Schema(description = "状态 dict: eval_order_status（active执行中 rolling续办 closed已闭环）", example = "active")
    private String orderStatus;

    /** 教务处是否调整过（1是） */
    @Schema(description = "教务处是否调整过（1是）", example = "0")
    private String adjustFlag;

    /** 调整理由（留痕） */
    @Schema(description = "调整理由（留痕）")
    private String adjustReason;

    /** 复盘频率 dict: eval_review_freq（monthly月度 quarterly季度 yearly年度） */
    @Schema(description = "复盘频率 dict: eval_review_freq（monthly月度 quarterly季度 yearly年度）", example = "quarterly")
    private String reviewFreq;
}
