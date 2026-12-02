package com.ruoyi.sztb.fill.validate;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 一条填报校验结论（模块 04）
 *
 * <p>与模块 03 的 {@code RowVerdict} 不同：那边是一条 Excel 行一个结论、只报首个失败；
 * 这边是<b>一次把全部不通过项都报出来</b>，且硬校验与软提醒并存，
 * 前端据此在同一屏里同时渲染红标与黄标。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报校验结论")
public class FillCheckItem
{
    /** 校验码，见 CheckCodes */
    @Schema(description = "校验码，见 CheckCodes", example = "industry.evidence")
    private String code;

    /** 级别：BLOCK 阻断提交 / WARN 软提醒 */
    @Schema(description = "级别：BLOCK 阻断提交 / WARN 只提醒不阻断", example = "BLOCK")
    private FillCheckLevel level;

    /** 给用户看的中文说明 */
    @Schema(description = "给用户看的中文说明", example = "第 1 条链「集成电路」的证据企业只有 2 家，至少需要 3 家")
    private String message;

    /**
     * 定位串，告诉前端这条结论挂在页面的哪个位置
     *
     * <p>形如 {@code industry:1}（第 1 条挂接链）、{@code post:嵌入式软件工程师}、
     * {@code ability:faculty}。前端按它把红黄标贴到对应的卡片/行上，避免只给一句笼统提示。
     */
    @Schema(description = "定位串，前端据此把标记贴到对应卡片/行", example = "industry:1")
    private String target;
}
