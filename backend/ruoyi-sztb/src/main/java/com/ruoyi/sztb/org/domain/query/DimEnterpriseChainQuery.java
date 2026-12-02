package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 企业挂链查询参数
 *
 * 排除审计字段：createBy/createTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "企业挂链查询参数")
public class DimEnterpriseChainQuery
{
    /** 自增主键 */
    @Schema(description = "关联ID", example = "1")
    private Long id;

    /** 企业ID */
    @Schema(description = "企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;

    /** 产业链ID */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）", example = "1")
    private Long chainId;

    /** 所在环节ID（0=仅到链、未指定环节） */
    @Schema(description = "所在环节ID（dim_chain_link.link_id；0=仅到链、未指定环节）", example = "3")
    private Long linkId;
}
