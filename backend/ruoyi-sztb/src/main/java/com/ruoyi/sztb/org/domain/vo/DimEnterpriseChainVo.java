package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 企业挂链视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "企业挂链视图对象")
public class DimEnterpriseChainVo
{
    /** 自增主键 */
    @Schema(description = "关联ID", example = "1")
    private Long id;

    /** 企业ID */
    @Schema(description = "企业ID", example = "1")
    private Long entId;

    /** 产业链ID */
    @Schema(description = "产业链ID", example = "1")
    private Long chainId;

    /** 所在环节ID（0=仅到链、未指定环节） */
    @Schema(description = "所在环节ID（0=仅到链、未指定环节）", example = "3")
    private Long linkId;

    /** 在本链环节中的角色 dict: eval_ent_attr */
    @Schema(description = "在本链环节中的角色，字典 eval_ent_attr", example = "normal")
    private String entRole;
}
