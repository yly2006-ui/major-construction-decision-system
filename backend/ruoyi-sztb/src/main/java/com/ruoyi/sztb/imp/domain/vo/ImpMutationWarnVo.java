package com.ruoyi.sztb.imp.domain.vo;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 环比突变提醒（模块 03 / BR-DQ-02 的 mutation，六类校验之六）
 *
 * **它不是失败行**：命中只往差异报告里记一条提醒，行照常落 imp_row_data。
 * 所以本对象只在 imp_batch.diff_json 里出现，对应的表是 imp_error_row 的对照面 ——
 * 那边是「拦下来的」，这边是「放过去但请你看一眼的」。
 *
 * message 与结构化字段刻意冗余，同 ImpDiffReportVo 的理由：diff_json 是给人看的，
 * 列表页不点进明细也得能读懂；结构化字段留给前端做「按变动幅度排序」这类加工。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "环比突变提醒（软提醒，不影响入库）")
public class ImpMutationWarnVo {

    /** 源文件行号（含表头的物理行号，与 imp_error_row.source_row_no 同一口径） */
    @Schema(description = "源文件行号（含表头的物理行号）", example = "12")
    private Integer sourceRowNo;

    /** 专业编码（模板原文） */
    @Schema(description = "专业编码（模板原文）", example = "080902")
    private String majorCode;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 指标编码 */
    @Schema(description = "指标编码", example = "employ.matchRate")
    private String indicatorCode;

    /** 本期数据年份 */
    @Schema(description = "本期数据年份", example = "2025")
    private Integer dataYear;

    /** 维度细分键 */
    @Schema(description = "维度细分键，无则为空串", example = "")
    private String dimKey;

    /** 本期值 */
    @Schema(description = "本期值", example = "45.000000")
    private BigDecimal valueNum;

    /** 上一期数据年份 */
    @Schema(description = "上一期数据年份（本期年份 - 1）", example = "2024")
    private Integer baselineYear;

    /** 上一期值（基准） */
    @Schema(description = "上一期值（基准）", example = "100.000000")
    private BigDecimal baselineValue;

    /** 变动幅度（%，已取绝对值） */
    @Schema(description = "变动幅度（%，已取绝对值）", example = "55.00")
    private BigDecimal changeRate;

    /** 提醒阈值（%，来自参数 imp.mutationThreshold） */
    @Schema(description = "提醒阈值（%），参数 imp.mutationThreshold", example = "15")
    private BigDecimal threshold;

    /** 可读提醒（中文，可直接展示） */
    @Schema(description = "可读提醒（中文，可直接展示）",
            example = "第 12 行：专业 080902 指标 employ.matchRate 的 2025 年为 45，较 2024 年的 100 变动 55%（超过阈值 15%），请人工复核")
    private String message;
}
