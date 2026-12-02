package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入指标明细视图对象（展示用，不含审计字段）
 *
 * 只读：行数据由导入引擎产生，不开放手工增删改。
 * P07 招生图 / P08 就业图取数走同一形状。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入指标明细视图对象")
public class ImpRowDataVo {

    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    private Long id;

    /** 导入批次ID */
    @Schema(description = "导入批次ID", example = "1")
    private Long importId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 指标ID */
    @Schema(description = "指标ID", example = "8009")
    private Long indicatorId;

    /** 指标编码 */
    @Schema(description = "指标编码（接口与导出仍保留，页面不展示）", example = "enroll.completeRate")
    private String indicatorCode;

    /**
     * 指标名称（字典 dim_indicator 的中文名）
     *
     * <p>2026-11-01 补：甲方反馈「指标编码是定死的字典值，就该显示中文」，
     * 「导入指标明细」页的指标列因此改显示本字段，编码退居接口层。
     * 指标被删除（如历史行对应的 8025）时回填不到，前端按编码兜底。
     */
    @Schema(description = "指标名称（中文，页面展示用）", example = "计划完成率")
    private String indicatorName;

    /** 数据年份 */
    @Schema(description = "数据年份", example = "2025")
    private Integer dataYear;

    /** 维度细分键 */
    @Schema(description = "维度细分键，无则为空串", example = "")
    private String dimKey;

    /** 数值 */
    @Schema(description = "数值", example = "98.500000")
    private BigDecimal valueNum;

    /** 文本值 */
    @Schema(description = "文本值", example = "")
    private String valueText;

    /** 对标值 */
    @Schema(description = "对标值（省均等）", example = "95.200000")
    private BigDecimal compareValue;

    /** 对标值来源年份 */
    @Schema(description = "对标值来源年份", example = "2025")
    private Integer compareYear;

    /** 数据质量标签 dict: eval_quality_tag */
    @Schema(description = "数据质量标签，字典 eval_quality_tag", example = "auto_verified")
    private String qualityTag;

    /** 行状态 dict: eval_row_status */
    @Schema(description = "行状态，字典 eval_row_status；本表只存 ok", example = "ok")
    private String rowStatus;

    /** 源文件行号 */
    @Schema(description = "源文件行号", example = "12")
    private Integer sourceRowNo;
}
