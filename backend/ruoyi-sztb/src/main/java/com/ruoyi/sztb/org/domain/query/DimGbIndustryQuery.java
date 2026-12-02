package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 国标行业分类查询参数
 *
 * 排除审计字段：createTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "国标行业分类查询参数")
public class DimGbIndustryQuery
{
    /** 自增主键 */
    @Schema(description = "行业分类ID", example = "1")
    private Long gbId;

    /** GB/T 4754 行业代码（模糊查询） */
    @Schema(description = "GB/T 4754 行业代码（模糊查询）", example = "C39")
    private String gbCode;

    /** 行业名称（模糊查询） */
    @Schema(description = "行业名称（模糊查询）", example = "电子设备")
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
