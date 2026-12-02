package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 样本企业库查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "样本企业库查询参数")
public class DimSampleEnterpriseQuery
{
    /** 企业ID */
    @Schema(description = "企业ID", example = "1")
    private Long entId;

    /** 企业编码（模糊查询） */
    @Schema(description = "企业编码（模糊查询）", example = "E-0")
    private String entCode;

    /** 企业名称（模糊查询） */
    @Schema(description = "企业名称（模糊查询）", example = "科技")
    private String entName;

    /** 统一社会信用代码（模糊查询） */
    @Schema(description = "统一社会信用代码（模糊查询）", example = "91350100")
    private String uscc;

    /** 企业属性 dict: eval_ent_attr */
    @Schema(description = "企业属性，字典 eval_ent_attr：dragon链上龙头 / dragon_support龙头配套 / normal一般", example = "normal")
    private String entAttr;

    /** 来源 dict: eval_ent_source */
    @Schema(description = "来源，字典 eval_ent_source：office教务处维护 / import导入 / apply专业申报", example = "office")
    private String sourceType;

    /** 状态 dict: eval_ent_status */
    @Schema(description = "状态，字典 eval_ent_status：active正常 / inactive注销 / pending待核验", example = "active")
    private String entStatus;
}
