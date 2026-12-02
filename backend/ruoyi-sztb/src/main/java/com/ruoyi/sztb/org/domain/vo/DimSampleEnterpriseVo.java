package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 样本企业库视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "样本企业库视图对象")
public class DimSampleEnterpriseVo
{
    /** 企业ID */
    @Schema(description = "企业ID", example = "1")
    private Long entId;

    /** 企业编码，如 E-001 */
    @Schema(description = "企业编码", example = "E-001")
    private String entCode;

    /** 企业名称 */
    @Schema(description = "企业名称", example = "某某科技有限公司")
    private String entName;

    /** 统一社会信用代码 */
    @Schema(description = "统一社会信用代码", example = "91350100M000100Y43")
    private String uscc;

    /** 曾用名/别名数组（COI 模糊匹配用） */
    @Schema(description = "曾用名/别名数组（json）", example = "[\"某某软件公司\"]")
    private String aliasNames;

    /** 所属行业分类ID */
    @Schema(description = "所属行业分类ID", example = "1")
    private Long gbId;

    /** 行业代码 */
    @Schema(description = "行业代码", example = "C3962")
    private String gbCode;

    /** 企业属性 dict: eval_ent_attr */
    @Schema(description = "企业属性，字典 eval_ent_attr：dragon链上龙头 / dragon_support龙头配套 / normal一般", example = "normal")
    private String entAttr;

    /** 规模 dict: eval_ent_scale */
    @Schema(description = "规模，字典 eval_ent_scale", example = "large")
    private String entScale;

    /** 来源 dict: eval_ent_source */
    @Schema(description = "来源，字典 eval_ent_source：office教务处维护 / import导入 / apply专业申报", example = "office")
    private String sourceType;

    /** 状态 dict: eval_ent_status */
    @Schema(description = "状态，字典 eval_ent_status：active正常 / inactive注销 / pending待核验", example = "active")
    private String entStatus;

    /** 工商核验标记 */
    @Schema(description = "工商核验标记（1已核验 0未核验）", example = "0")
    private String checkFlag;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
