package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 一条填报校验结论视图对象（模块 04）
 *
 * 与 validate 包的 {@code FillCheckItem} 一一对应，唯一差别是 level：
 * 那边是 {@code FillCheckLevel} 枚举，这边落成字符串<b>BLOCK / WARN</b>——
 * 全项目 Vo 的字典类字段一律是 String（见 OrgMajorVo 等），VO 是下线格式，
 * 前端本来就按字符串比对；服务层转换时取 {@code item.getLevel().name()}。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报校验结论视图对象")
public class FillCheckItemVo
{
    /** 校验码，见 CheckCodes */
    @Schema(description = "校验码，见 CheckCodes，如 industry.evidence", example = "industry.evidence")
    private String code;

    /** 级别：BLOCK 阻断提交 / WARN 只提醒不阻断 */
    @Schema(description = "级别：BLOCK阻断提交 / WARN只提醒不阻断（由服务层从枚举名落成字符串）", example = "BLOCK")
    private String level;

    /** 给用户看的中文说明 */
    @Schema(description = "给用户看的中文说明", example = "第 1 条链「集成电路」的证据企业只有 2 家，至少需要 3 家")
    private String message;

    /** 定位串 */
    @Schema(description = "定位串（形如 industry:1 / post:嵌入式软件工程师 / ability:faculty），"
            + "前端据此把红黄标贴到对应卡片/行", example = "industry:1")
    private String target;
}
