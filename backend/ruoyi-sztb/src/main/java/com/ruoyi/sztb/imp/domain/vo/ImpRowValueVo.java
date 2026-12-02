package com.ruoyi.sztb.imp.domain.vo;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入行「业务键 + 数值」（内部用）
 *
 * 与 {@link ImpRowKeyVo} 同一套路，只是多带一个 value_num：环比突变校验
 * （BR-DQ-02 的 mutation）要拿上一期数据年份的值当基准，光有键不够。
 *
 * 一次把候选基准全取回来、在内存里比对，理由与 ImpRowKeyVo 相同 ——
 * 5000 行导入逐行查库会撞上「校验 &lt; 60s」的非功能要求。
 *
 * 这是内部查询结果的载体，不作为接口响应下发。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入行业务键与数值（内部用）")
public class ImpRowValueVo {

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 指标ID */
    @Schema(description = "指标ID", example = "8009")
    private Long indicatorId;

    /** 数据年份 */
    @Schema(description = "数据年份", example = "2024")
    private Integer dataYear;

    /** 维度细分键 */
    @Schema(description = "维度细分键，无则为空串", example = "")
    private String dimKey;

    /** 数值 */
    @Schema(description = "数值；只有文本值的行取不到，为 null", example = "98.500000")
    private BigDecimal valueNum;
}
