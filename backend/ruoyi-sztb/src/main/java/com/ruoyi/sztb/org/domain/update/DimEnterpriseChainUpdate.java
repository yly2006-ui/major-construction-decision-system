package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 企业挂链更新参数
 *
 * 只传需要变更的字段，未传字段保持原值；id 必填，不可变。
 * 审计字段 createBy/createTime 由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 *
 * @author ocy
 */
@Data
@Schema(description = "企业挂链更新参数")
public class DimEnterpriseChainUpdate {

    /** 自增主键 */
    @NotNull(message = "关联ID不能为空")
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

    /** 在本链环节中的角色 dict: eval_ent_attr */
    @Size(max = 20, message = "链上角色长度不能超过 20 个字符")
    @Schema(description = "在本链环节中的角色，字典 eval_ent_attr", example = "normal")
    private String entRole;
}
