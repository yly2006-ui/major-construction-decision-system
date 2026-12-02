package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链环节视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链环节视图对象")
public class DimChainLinkVo
{
    /** 环节ID */
    @Schema(description = "环节ID", example = "1")
    private Long linkId;

    /** 产业链ID */
    @Schema(description = "产业链ID", example = "1")
    private Long chainId;

    /** 环节编码（链内位置码，如 L-01，非受控节点码） */
    @Schema(description = "环节编码（链内位置码，如 L-01）", example = "L-01")
    private String linkCode;

    /** 环节名称 */
    @Schema(description = "环节名称（由链自定义）", example = "晶圆制造")
    private String linkName;

    /** 环节序号（链路条展示顺序） */
    @Schema(description = "环节序号（链路条展示顺序）", example = "1")
    private Integer linkOrder;

    /** 链段层级（up上游 / mid中游 / down下游；空=未配置） */
    @Schema(description = "链段层级 dict: eval_chain_stage（up上游 mid中游 down下游），为空表示尚未配置", example = "mid")
    private String stageLevel;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
