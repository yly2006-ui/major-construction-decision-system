package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链环节下拉项视图对象（模块 04 填报选项）
 *
 * 按链下发：填报页选了链之后才拉环节，所以 chainId 必带，服务层据此过滤（BR-CHAIN-02）。
 * linkOrder 是链路条的展示顺序，前端按它排不要自己按主键排——主键顺序与业务顺序无关。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链环节下拉项")
public class ChainLinkOptionVo
{
    /** 环节ID */
    @Schema(description = "环节ID", example = "1")
    private Long linkId;

    /** 产业链ID */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id，按链过滤用）", example = "1")
    private Long chainId;

    /** 环节名称 */
    @Schema(description = "环节名称", example = "研发设计")
    private String linkName;

    /** 环节编码（受控节点） */
    @Schema(description = "环节编码（受控节点），如 L-01", example = "L-01")
    private String linkCode;

    /** 环节序号 */
    @Schema(description = "环节序号（链路条展示顺序，前端按它排）", example = "1")
    private Integer linkOrder;
}
