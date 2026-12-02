package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链下拉项视图对象（模块 04 填报选项）
 *
 * 只出下拉需要的四个字段，不整表下发产业库：填报页的链选择器会被反复打开，
 * 把审计字段、行业代码、来源等一并塞进去纯属浪费带宽。
 * <p>
 * 服务层只应下发 chainStatus='active' 的链（BR-CHAIN-01），停用链在历史册子里仍可只读展示，
 * 但不该出现在新挂接的下拉里。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链下拉项")
public class ChainOptionVo
{
    /** 产业链ID */
    @Schema(description = "产业链ID", example = "1")
    private Long chainId;

    /** 链名 */
    @Schema(description = "链名", example = "新一代信息技术产业链")
    private String chainName;

    /** 链编码 */
    @Schema(description = "链编码（uk_chain_code 唯一），如 IC-001", example = "IC-001")
    private String chainCode;

    /** 属性标签 dict: eval_chain_attr */
    @Schema(description = "属性标签，字典 eval_chain_attr：pillar支柱 / emerging新兴 / normal一般", example = "emerging")
    private String chainAttr;

    /** 环节数（冗余，列表展示用） */
    @Schema(description = "环节数（冗余自产业库，供下拉里附带展示）", example = "6")
    private Integer linkCount;
}
