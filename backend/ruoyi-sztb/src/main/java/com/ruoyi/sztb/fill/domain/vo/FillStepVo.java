package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报向导一步视图对象（模块 04 / T04-1）
 *
 * title 是中文标题而不是让前端硬编码：步骤集合由服务端下发，顺序也由服务端定，
 * 前端只按数组渲染，将来增删组件不必改前端。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报向导一步")
public class FillStepVo
{
    /** 步骤键，如 industry / post / capability */
    @Schema(description = "步骤键（前端据此定位到对应组件区块）", example = "industry")
    private String key;

    /** 步骤中文标题 */
    @Schema(description = "步骤中文标题（由服务层下发，前端不硬编码）", example = "产业图")
    private String title;

    /** 该步是否已完成 */
    @Schema(description = "该步是否已完成", example = "true")
    private Boolean done;
}
