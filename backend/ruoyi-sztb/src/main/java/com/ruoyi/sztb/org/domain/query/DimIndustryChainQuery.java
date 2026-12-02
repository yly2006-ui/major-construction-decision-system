package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链库查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链库查询参数")
public class DimIndustryChainQuery
{
    /** 产业链ID */
    @Schema(description = "产业链ID", example = "1")
    private Long chainId;

    /** 链编码（模糊查询） */
    @Schema(description = "链编码（模糊查询）", example = "IC-0")
    private String chainCode;

    /** 链名（模糊查询） */
    @Schema(description = "链名（模糊查询）", example = "信息技术")
    private String chainName;

    /** 行业分类ID */
    @Schema(description = "行业分类ID（dim_gb_industry.gb_id）", example = "1")
    private Long gbId;

    /** 属性标签 dict: eval_chain_attr */
    @Schema(description = "属性标签，字典 eval_chain_attr：pillar支柱 / emerging新兴 / normal一般", example = "emerging")
    private String chainAttr;

    /** 链状态 dict: eval_chain_status */
    @Schema(description = "链状态，字典 eval_chain_status：active生效 / inactive停用", example = "active")
    private String chainStatus;

    /** 来源 dict: eval_chain_source */
    @Schema(description = "来源，字典 eval_chain_source：office教务处建 / major_apply专业提报", example = "office")
    private String sourceType;
}
