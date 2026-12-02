package com.ruoyi.sztb.org.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 企业挂链新增参数
 *
 * 主键 id 自增，不由前端传入；审计字段 createBy/createTime 由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * 跨表校验（企业/产业链是否存在、环节是否属于所选链、角色字典是否命中）在 service 层完成，此处只拦截必填与长度。
 *
 * @author ocy
 */
@Data
@Schema(description = "企业挂链新增参数")
public class DimEnterpriseChainCreate {

    /** 企业ID */
    @NotNull(message = "企业ID不能为空")
    @Schema(description = "企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;

    /** 产业链ID */
    @NotNull(message = "产业链ID不能为空")
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）", example = "1")
    private Long chainId;

    /** 所在环节ID（0=仅到链、未指定环节） */
    @Schema(description = "所在环节ID（dim_chain_link.link_id；0=仅到链、未指定环节）", example = "3")
    private Long linkId;

    /** 在本链环节中的角色 dict: eval_ent_attr */
    @Size(max = 20, message = "链上角色长度不能超过 20 个字符")
    @Schema(description = "在本链环节中的角色，字典 eval_ent_attr", example = "normal")
    private String entRole;
}
