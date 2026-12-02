package com.ruoyi.sztb.output.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.Date;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策驾驶舱 · 当前批次状态（模块 07 · T07-10）
 *
 * <p>支撑驾驶舱 P02 的「当前批次状态」卡：批次名 / 阶段 / 阶段进度条 / 剩余天数。
 * 数据取自 A 线模块 02 的 {@code eval_batch}（**只读，不写**）。
 *
 * <p><b>为什么字段不在 DashboardKpiVo 里</b>：KPI 卡是「指标数值」，批次状态是「上下文信息」，
 * 两者消费方式不同（前者是数字卡、后者是步进器条），拆开各自演进互不影响。
 *
 * <p><b>剩余天数口径</b>：距 {@code fill_deadline}（填报截止）的自然日差；
 * **未填填报截止时为 null**（不臆造 0），也不回落到其它日期。
 * 已过期为负数，前端自行决定展示为「已逾期 n 天」。
 *
 * <p>⚠️ 这是「**计划**填报截止」，不是系统实际关门时刻：真实的填报闸门是按**阶段**
 * （{@code stage='filling'}）判的，与 {@code fill_deadline} 无关。手拨阶段晚了时，
 * 本字段的数字会与实际能否提交短暂不一致，属预期而非缺陷。
 *
 * @author yly
 */
@Schema(description = "决策驾驶舱·当前批次状态")
@Getter
@Setter
@NoArgsConstructor
public class CurrentBatchVo
{
    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "批次号，如 B-2026-2027")
    private String batchCode;

    @Schema(description = "批次规范名，如「2026-2027 学年·年度评审批次」")
    private String batchName;

    @Schema(description = "学年ID（展示请用 yearName）")
    private Long yearId;

    @Schema(description = "学年名称（关联 A 线 eval_school_year，仅展示用）", example = "2026-2027 学年")
    private String yearName;

    @Schema(description = "当前阶段，字典 eval_batch_stage："
            + "prepare筹备 / filling填报期 / snapshot快照定格 / reviewing评审期 / verdict审定 / list_lock清单锁定 / archived归档。"
            + "**只下发字典值，中文名由前端查字典缓存**（与全项目口径一致）。")
    private String stage;

    @Schema(description = "阶段序位（1~7，1=prepare 筹备）。供前端做阶段步进器高亮「走到第几个」")
    private Integer stageIndex;

    @Schema(description = "阶段总数，恒为 7（= eval_batch_stage 字典值个数）")
    private Integer stageTotal;

    @Schema(description = "阶段进度（0~1，保留 2 位；= (stageIndex-1)/stageTotal，即「已走完阶段数/总阶段数」）。"
            + "**不要用 fillRate 代替**：填报完成率是「本届册子交了几成」，阶段进度是「流程走到哪一步」，两者语义无关。")
    private BigDecimal stageProgress;

    @Schema(description = "进入当前阶段时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date stageEnteredAt;

    @Schema(description = "填报截止时间（**剩余天数的计算基准**）", example = "2026-11-15 23:59:59")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date fillDeadline;

    @Schema(description = "计划清单锁定时间（流程上下文展示用，**不是剩余天数的基准**）")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date plannedLockAt;

    @Schema(description = "剩余天数（距填报截止的自然日差；未填填报截止时为 null；已过期为负数）")
    private Long remainDays;
}
