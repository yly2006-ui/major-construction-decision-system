package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 产业链环节更新参数
 *
 * 只传需要变更的字段，未传字段保持原值；chainId 不可变更（传了必须与原值一致）。
 * 审计字段由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业链环节更新参数")
public class DimChainLinkUpdate {

    /** 环节ID */
    @NotNull(message = "环节ID不能为空")
    @Schema(description = "环节ID", example = "1")
    private Long linkId;

    /** 产业链ID */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）", example = "1")
    private Long chainId;

    /** 环节编码（链内位置码，如 L-01，非受控节点码） */
    @Size(max = 24, message = "环节编码长度不能超过 24 个字符")
    @Schema(description = "环节编码（链内位置码，如 L-01；同一链内不重复）", example = "L-01")
    private String linkCode;

    /** 环节名称 */
    @Size(max = 50, message = "环节名称长度不能超过 50 个字符")
    @Schema(description = "环节名称（同链内唯一 uk_link_chain_name，由链自定义）", example = "晶圆制造")
    private String linkName;

    /** 环节序号（链路条展示顺序） */
    @Schema(description = "环节序号（链路条展示顺序）", example = "1")
    private Integer linkOrder;

    /** 链段层级 dict: eval_chain_stage（up上游 mid中游 down下游），不传表示未配置 */
    @Size(max = 20, message = "链段层级长度不能超过 20 个字符")
    @Schema(description = "链段层级，字典 eval_chain_stage：up上游 / mid中游 / down下游；不传表示未变更，服务层校验字典值", example = "mid")
    private String stageLevel;

    /** 状态（0正常 1停用） */
    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
