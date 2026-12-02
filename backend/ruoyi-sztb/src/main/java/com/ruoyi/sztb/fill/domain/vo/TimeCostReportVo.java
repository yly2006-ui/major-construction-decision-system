package com.ruoyi.sztb.fill.domain.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 册子填报耗时报告视图对象（模块 04 / T04-7）
 *
 * 册子级汇总 + 各模块明细。elapsedBaseline 与 helpFlag 一并下发是刻意的：
 * 「超基准线」这个结论必须能自证——前端要把 elapsedBaseline 画成基准线、
 * 把 totalNetMinutes 画成柱，用户才知道为什么标了帮扶。
 * <p>
 * <b>本报告只出耗时，不出人</b>：BR-FILL-07 明写耗时不入个人考核，
 * 所以这里没有专业负责人姓名，全项目的耗时汇总接口也不出个人排行。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "册子填报耗时报告视图对象")
public class TimeCostReportVo
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 净编辑总时长（分钟） */
    @Schema(description = "净编辑总时长（分钟，三模块 net_minutes 之和）", example = "420")
    private Integer totalNetMinutes;

    /** 挂起总时长（分钟） */
    @Schema(description = "被剔除的挂起总时长（分钟，三模块 idle_minutes 之和）", example = "95")
    private Integer totalIdleMinutes;

    /** 暂存总次数 */
    @Schema(description = "暂存总次数（三模块 save_count 之和，疑难度代理指标）", example = "31")
    private Integer totalSaveCount;

    /** 各模块明细 */
    @Schema(description = "各模块明细（P05产业图 / P06岗位图 / P09能力表；未填的模块可能没有行）")
    private List<TimeCostVo> modules;

    /** 填报耗时基准线（分钟） */
    @Schema(description = "填报耗时基准线（分钟，参数值，由服务端下发；前端据此画基准线）", example = "600")
    private Integer elapsedBaseline;

    /** 超基准线标记（1是） */
    @Schema(description = "超填报基准线标记（1是，BR-FILL-08 派帮扶工单依据）", example = "0")
    private String helpFlag;
}
