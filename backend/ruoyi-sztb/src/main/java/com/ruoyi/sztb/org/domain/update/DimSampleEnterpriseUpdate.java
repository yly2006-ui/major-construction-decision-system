package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 样本企业库更新参数
 *
 * 只传需要变更的字段，未传字段保持原值；entCode 与 uscc 不可变更（传了必须与原值一致）；
 * 本表无 del_flag 列。排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@Schema(description = "样本企业库更新参数")
public class DimSampleEnterpriseUpdate
{
    /** 企业ID */
    @NotNull(message = "企业ID不能为空")
    @Schema(description = "企业ID", example = "1")
    private Long entId;

    /** 企业编码，如 E-001 */
    @Size(max = 32, message = "企业编码长度不能超过 32 个字符")
    @Schema(description = "企业编码（uk_ent_code 唯一），如 E-001", example = "E-001")
    private String entCode;

    /** 企业名称 */
    @Size(max = 200, message = "企业名称长度不能超过 200 个字符")
    @Schema(description = "企业名称", example = "某某科技有限公司")
    private String entName;

    /** 统一社会信用代码（唯一键，BR-ENT-01） */
    @Size(max = 32, message = "统一社会信用代码长度不能超过 32 个字符")
    @Schema(description = "统一社会信用代码（uk_ent_uscc 唯一，BR-ENT-01）", example = "91350100M000100Y43")
    private String uscc;

    /** 曾用名/别名数组（COI 模糊匹配用）。入库为 json 列，必须是 JSON 数组文本；留空或 "" 表示不变更，清空传 "[]" */
    @Schema(description = "曾用名/别名数组，COI 模糊匹配用。必须是 JSON 数组文本；留空或 \"\" 表示不变更，清空传 \"[]\"",
            example = "[\"某某软件公司\"]")
    private String aliasNames;

    /** 所属行业分类ID */
    @Schema(description = "所属行业分类ID（dim_gb_industry.gb_id）", example = "1")
    private Long gbId;

    /** 行业代码 */
    @Size(max = 16, message = "行业代码长度不能超过 16 个字符")
    @Schema(description = "行业代码", example = "C3962")
    private String gbCode;

    /** 企业属性 dict: eval_ent_attr */
    @Size(max = 20, message = "企业属性长度不能超过 20 个字符")
    @Schema(description = "企业属性，字典 eval_ent_attr：dragon链上龙头 / dragon_support龙头配套 / normal一般", example = "normal")
    private String entAttr;

    /** 规模 dict: eval_ent_scale */
    @Size(max = 20, message = "规模长度不能超过 20 个字符")
    @Schema(description = "规模，字典 eval_ent_scale", example = "large")
    private String entScale;

    /** 来源 dict: eval_ent_source */
    @Size(max = 20, message = "来源长度不能超过 20 个字符")
    @Schema(description = "来源，字典 eval_ent_source：office教务处维护 / import导入 / apply专业申报", example = "office")
    private String sourceType;

    /** 状态 dict: eval_ent_status */
    @Size(max = 20, message = "状态长度不能超过 20 个字符")
    @Schema(description = "状态，字典 eval_ent_status：active正常 / inactive注销 / pending待核验", example = "active")
    private String entStatus;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
