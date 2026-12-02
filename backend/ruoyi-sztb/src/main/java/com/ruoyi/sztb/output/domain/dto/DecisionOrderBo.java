package com.ruoyi.sztb.output.domain.dto;

import java.math.BigDecimal;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策单·新增/修改入参（业务字段，主键可空，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "决策单·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class DecisionOrderBo
{
    /** 主键 */
    @Schema(description = "决策单ID", example = "1")
    private Long orderId;

    @NotBlank(message = "orderCode不能为空")
    @Size(max = 40, message = "决策单编号最长40个字符")
    @Schema(description = "决策单编号", example = "DO-2026-001")
    private String orderCode;

    @NotNull(message = "批次ID不能为空")
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    @NotNull(message = "学年ID不能为空")
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    @NotNull(message = "专业ID不能为空")
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    @Schema(description = "学院ID（冗余）", example = "1")
    private Long collegeId;

    @Schema(description = "来源审定记录ID", example = "1")
    private Long verdictId;

    @NotBlank(message = "category不能为空")
    @Size(max = 24, message = "分类结论 dict: eval_verdict_category最长24个字符")
    @Schema(description = "分类结论 dict: eval_verdict_category", example = "focus")
    private String category;

    @Size(max = 1000, message = "结论摘要（依据摘要）最长1000个字符")
    @Schema(description = "结论摘要（依据摘要）", example = "加权分 4.20，按分界线划为重点强化")
    private String conclusion;

    @Size(max = 500, message = "资源政策提示最长500个字符")
    @Schema(description = "资源政策提示", example = "重点强化型生均资源系数 1.2")
    private String resourcePolicy;

    @Schema(description = "加权分", example = "4.20")
    private BigDecimal score;

    @Size(max = 24, message = "上学年类别最长24个字符")
    @Schema(description = "上学年类别", example = "incubating")
    private String lastYearCategory;

    @Schema(description = "上学年决策单ID（跨学年滚动链路）")
    private Long prevOrderId;

    @Size(max = 24, message = "状态 dict: eval_order_status（active执行中 rolling续办 closed已闭环）最长24个字符")
    @Schema(description = "状态 dict: eval_order_status（active执行中 rolling续办 closed已闭环）", example = "active")
    private String orderStatus;

    @Schema(description = "教务处是否调整过（1是）", example = "0")
    private String adjustFlag;

    @Size(max = 1000, message = "调整理由（留痕）最长1000个字符")
    @Schema(description = "调整理由（留痕）")
    private String adjustReason;

    @Size(max = 20, message = "复盘频率 dict: eval_review_freq（monthly月度 quarterly季度 yearly年度）最长20个字符")
    @Schema(description = "复盘频率 dict: eval_review_freq（monthly月度 quarterly季度 yearly年度）", example = "quarterly")
    private String reviewFreq;
}
