package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 国标行业分类视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "国标行业分类视图对象")
public class DimGbIndustryVo
{
    /** 自增主键 */
    @Schema(description = "行业分类ID", example = "1")
    private Long gbId;

    /** GB/T 4754 行业代码，如 C3962 */
    @Schema(description = "GB/T 4754 行业代码", example = "C3962")
    private String gbCode;

    /** 行业名称 */
    @Schema(description = "行业名称", example = "计算机、通信和其他电子设备制造业")
    private String gbName;

    /** 层级 dict: eval_gb_level（section门类 division大类） */
    @Schema(description = "层级，字典 eval_gb_level：section门类 / division大类", example = "division")
    private String gbLevel;

    /** 父级ID（大类挂门类） */
    @Schema(description = "父级ID（大类挂门类）", example = "1")
    private Long parentId;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
