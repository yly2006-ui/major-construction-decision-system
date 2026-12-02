package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 锚点量表档位视图对象（模块 04 填报选项）
 *
 * 能力表自评的档位选择器据此渲染：每维 5 档，每档带标签、行为化描述与数据区间提示。
 * 自评与校评共用同一张量表（dim_anchor_scale），但<b>版本可以不同</b>，
 * 所以下拉是按维度 + 版本取的，不能假定只有一个版本（BR-DICT-05）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "锚点量表档位视图对象")
public class AnchorScaleOptionVo
{
    /** 档位 1-5 */
    @Schema(description = "档位 1-5", example = "5")
    private Integer anchorLevel;

    /** 档位标签 */
    @Schema(description = "档位标签", example = "国家级团队")
    private String levelLabel;

    /** 行为化描述 */
    @Schema(description = "行为化描述", example = "拥有国家级教学团队或国家级人才称号的教师团队")
    private String descriptor;

    /** 数据区间提示 */
    @Schema(description = "数据区间提示", example = "≥2 名国家级人才")
    private String rangeHint;
}
