package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链库视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链库视图对象")
public class DimIndustryChainVo
{
    /** 产业链ID */
    @Schema(description = "产业链ID", example = "1")
    private Long chainId;

    /** 链编码，如 IC-001 */
    @Schema(description = "链编码", example = "IC-001")
    private String chainCode;

    /** 链名 */
    @Schema(description = "链名", example = "新一代信息技术产业链")
    private String chainName;

    /** 行业分类ID */
    @Schema(description = "行业分类ID", example = "1")
    private Long gbId;

    /** 行业代码 */
    @Schema(description = "行业代码", example = "C3962")
    private String gbCode;

    /** 属性标签 dict: eval_chain_attr */
    @Schema(description = "属性标签，字典 eval_chain_attr：pillar支柱 / emerging新兴 / normal一般", example = "emerging")
    private String chainAttr;

    /** 链状态 dict: eval_chain_status */
    @Schema(description = "链状态，字典 eval_chain_status：active生效 / inactive停用", example = "active")
    private String chainStatus;

    /** 来源 dict: eval_chain_source */
    @Schema(description = "来源，字典 eval_chain_source：office教务处建 / major_apply专业提报", example = "office")
    private String sourceType;

    /** 环节数（冗余，列表展示用） */
    @Schema(description = "环节数（冗余，列表展示用）", example = "6")
    private Integer linkCount;

    /** 关联专业数 */
    @Schema(description = "关联专业数（BR-CHAIN-02 属性标签附带）", example = "3")
    private Integer majorCount;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
