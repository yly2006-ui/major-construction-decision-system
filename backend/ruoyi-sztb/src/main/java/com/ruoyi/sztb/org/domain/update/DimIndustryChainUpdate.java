package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 产业链库更新参数
 *
 * 只传需要变更的字段，未传字段保持原值；chainCode 不可变更（传了必须与原值一致）。
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业链库更新参数")
public class DimIndustryChainUpdate
{
    /** 产业链ID */
    @NotNull(message = "产业链ID不能为空")
    @Schema(description = "产业链ID", example = "1")
    private Long chainId;

    /** 链编码，如 IC-001 */
    @Size(max = 32, message = "链编码长度不能超过 32 个字符")
    @Schema(description = "链编码（uk_chain_code 唯一），如 IC-001", example = "IC-001")
    private String chainCode;

    /** 链名 */
    @Size(max = 100, message = "链名长度不能超过 100 个字符")
    @Schema(description = "链名（与 gb_code 联合唯一 uk_chain_name_gb）", example = "新一代信息技术产业链")
    private String chainName;

    /** 行业分类ID（强制外键，BR-CHAIN-01） */
    @Schema(description = "行业分类ID（dim_gb_industry.gb_id，强制外键语义）", example = "1")
    private Long gbId;

    /** 行业代码（冗余，联合唯一用） */
    @Size(max = 16, message = "行业代码长度不能超过 16 个字符")
    @Schema(description = "行业代码（冗余，uk_chain_name_gb 联合唯一用）", example = "C3962")
    private String gbCode;

    /** 属性标签 dict: eval_chain_attr（pillar支柱 emerging新兴 normal一般） */
    @Size(max = 20, message = "属性标签长度不能超过 20 个字符")
    @Schema(description = "属性标签，字典 eval_chain_attr：pillar支柱 / emerging新兴 / normal一般", example = "emerging")
    private String chainAttr;

    /** 链状态 dict: eval_chain_status（active生效 inactive停用） */
    @Size(max = 20, message = "链状态长度不能超过 20 个字符")
    @Schema(description = "链状态，字典 eval_chain_status：active生效 / inactive停用", example = "active")
    private String chainStatus;

    /** 来源 dict: eval_chain_source（office教务处建 major_apply专业提报） */
    @Size(max = 20, message = "来源长度不能超过 20 个字符")
    @Schema(description = "来源，字典 eval_chain_source：office教务处建 / major_apply专业提报", example = "office")
    private String sourceType;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
