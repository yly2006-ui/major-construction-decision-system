package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 锚点评级量表视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "锚点评级量表视图对象")
public class DimAnchorScaleVo
{
    /** 自增主键 */
    @Schema(description = "量表条目ID", example = "1")
    private Long scaleId;

    /** 量表版本号，如 AS-1.0 */
    @Schema(description = "量表版本号", example = "AS-1.0")
    private String scaleVersion;

    /** 维度 dict: eval_ability_dim */
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    /** 档位 1-5 */
    @Schema(description = "档位 1-5", example = "5")
    private Integer anchorLevel;

    /** 档位标签，如「国家级团队」 */
    @Schema(description = "档位标签，如「国家级团队」", example = "国家级团队")
    private String levelLabel;

    /** 行为化描述 */
    @Schema(description = "行为化描述", example = "拥有国家级教学团队或国家级人才称号的教师团队")
    private String descriptor;

    /** 数据区间提示 */
    @Schema(description = "数据区间提示，如「≥2 名国家级人才」", example = "≥2 名国家级人才")
    private String rangeHint;

    /** 生效日期 */
    @Schema(description = "生效日期", example = "2026-09-01")
    private Date effectiveFrom;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
