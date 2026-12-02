package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策驾驶舱 · KPI 卡（模块 07 · T07-10）
 *
 * <p>只出能做真数的卡：在招专业数与填报进度、行动任务概览。
 * 「红线预警专业数」「SLA 达成率」当前无数据源，由 {@code notInScope} 显式标注。
 *
 * @author yly
 */
@Schema(description = "决策驾驶舱·KPI 卡")
@Getter
@Setter
@NoArgsConstructor
public class DashboardKpiVo
{
    @Schema(description = "在招专业数（A 线 org_major，major_status=active）")
    private Integer activeMajorCount;

    @Schema(description = "填报进度·已提交（含学院审核/锁定/快照）数")
    private Integer fillSubmitted;

    @Schema(description = "填报进度·应填提报册总数")
    private Integer fillTotal;

    @Schema(description = "填报完成率（0~1，保留 2 位；总数为 0 时为 null）")
    private BigDecimal fillRate;

    @Schema(description = "行动任务总数")
    private Integer taskTotal;

    @Schema(description = "行动任务·进行中")
    private Integer taskInProgress;

    @Schema(description = "行动任务·已到期数（按期完成率分母）")
    private Integer taskDue;

    @Schema(description = "行动任务·已到期且按期完成数")
    private Integer taskOnTime;

    @Schema(description = "行动任务·已逾期未完成数")
    private Integer taskOverdue;

    @Schema(description = "任务按期完成率（0~1，保留 2 位；**无已到期任务时为 null，不返回 0 或 100%**）")
    private BigDecimal taskOnTimeRate;

    @Schema(description = "专家均分：已提交评分的 total_level 算术平均（1~5 档位；**无已评任务时为 null**，不臆造值）")
    private BigDecimal expertAvg;

    @Schema(description = "COI 锁定任务数（coi_status=hit，需教务处重新分配）")
    private Integer coiLocked;

    @Schema(description = "清单版本号（取最近锁定清单的版本；无已锁定清单时为 null）")
    private String listVersion;

    @Schema(description = "当前无数据源的卡片（redLineWarnCount 红线预警数 / slaRate SLA达成率）")
    private List<String> notInScope;
}
