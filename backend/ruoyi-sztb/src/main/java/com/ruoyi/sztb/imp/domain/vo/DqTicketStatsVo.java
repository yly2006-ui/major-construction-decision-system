package com.ruoyi.sztb.imp.domain.vo;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 脏数据工单统计（模块 03 / T03-4、BR-DQ-03「闭环率进驾驶舱」）
 *
 * 各项是互斥计数：total = open + processing + escalated + closed。
 * overdue（已超时未闭环）是 open / processing / escalated 的子集，不是第五类状态。
 *
 * closeRate 沿用驾驶舱 KPI 的口径：**一张工单都没有时返回 null，不返回 0 或 100%** ——
 * 把「没数据」显示成 0% 会被读成「一张都没闭环」。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "脏数据工单统计")
public class DqTicketStatsVo {

    /** 工单总数 */
    @Schema(description = "工单总数", example = "12")
    private Integer total;

    /** 待处理 */
    @Schema(description = "待处理（open）", example = "5")
    private Integer open;

    /** 处理中 */
    @Schema(description = "处理中（processing）", example = "2")
    private Integer processing;

    /** 已升级 */
    @Schema(description = "已升级（escalated）", example = "1")
    private Integer escalated;

    /** 已闭环 */
    @Schema(description = "已闭环（closed）", example = "4")
    private Integer closed;

    /** 已超时未闭环 */
    @Schema(description = "已超时且未闭环（open/processing/escalated 中时限已过的）", example = "3")
    private Integer overdue;

    /** 闭环率 */
    @Schema(description = "闭环率（0~1，保留 2 位；**工单总数为 0 时为 null**）", example = "0.33")
    private BigDecimal closeRate;
}
