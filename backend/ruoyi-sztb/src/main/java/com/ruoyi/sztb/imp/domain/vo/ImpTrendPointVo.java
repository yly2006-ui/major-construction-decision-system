package com.ruoyi.sztb.imp.domain.vo;

import java.math.BigDecimal;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 趋势序列上的一个数据点（某一年）
 *
 * 招生图 / 就业图的曲线由若干点连成，一个点 = imp_row_data 的一行。
 * 展示用对象，不含审计字段。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "趋势数据点（某一年）")
public class ImpTrendPointVo
{
    /** 数据年份 */
    @Schema(description = "数据年份；招生为自然年、就业为毕业年", example = "2025")
    private Integer dataYear;

    /** 数值 */
    @Schema(description = "数值；与 valueText 至少有一个非空", example = "98.500000")
    private BigDecimal valueNum;

    /** 文本值 */
    @Schema(description = "文本值（口径备注等非数值场景）", example = "")
    private String valueText;

    /** 对标值（省均等） */
    @Schema(description = "对标值（省均等），就业图对标注明的来源值；无对标时为 null", example = "95.200000")
    private BigDecimal compareValue;

    /** 对标值来源年份 */
    @Schema(description = "对标值来源年份（BR-GEN-02 要求必须注明来源年份）", example = "2025")
    private Integer compareYear;

    /** 维度细分键 */
    @Schema(description = "维度细分键（如就业去向结构中的单位类型），无则为空串", example = "")
    private String dimKey;

    /** 数据质量标签 dict: eval_quality_tag */
    @Schema(description = "数据质量标签，字典 eval_quality_tag：auto_verified系统直取已校验 / manual人工填报 / suspect存疑待核", example = "auto_verified")
    private String qualityTag;
}
