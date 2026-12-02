package com.ruoyi.sztb.fill.domain.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报校验报告视图对象（模块 04）
 *
 * 硬校验与软提醒分开装，与 validate 包的 {@code FillCheckReport} 同构：
 * 提交时只拦 blocks，warns 随成功响应一起返回，让前端在「提交成功」之后仍能把黄标贴出来。
 * <p>
 * passed 是服务层算出来的快照值（等价于 blocks 为空），一并下发省得前端自己判空——
 * 但前端若要做「红标/黄标」分色渲染，仍应各取 blocks / warns，不要只看 passed。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报校验报告视图对象")
public class FillCheckReportVo
{
    /** 硬校验是否全部通过 */
    @Schema(description = "硬校验是否全部通过（blocks 为空即为 true，由服务层回填）", example = "false")
    private Boolean passed;

    /** 硬校验未通过项 */
    @Schema(description = "硬校验未通过项（非空即不允许提交，前端渲染红标）")
    private List<FillCheckItemVo> blocks;

    /** 软提醒项 */
    @Schema(description = "软提醒项（永远不阻断提交，前端渲染黄标）")
    private List<FillCheckItemVo> warns;
}
