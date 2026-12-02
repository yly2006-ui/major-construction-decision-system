package com.ruoyi.sztb.fill.domain.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 册子填报进度视图对象（模块 04 / T04-1）
 *
 * 四图一表的「填报度」是<b>按组件粗粒度</b>算的（产业图 / 岗位图 / 能力表三个用户可编辑组件，
 * 招生图与就业图来自模块 03 导入，不计入进度），percent 就是这个粗粒度进度条的值。
 * 细粒度的通过与否是提交校验的事（返回红黄标列表），不要把两者混成一个数。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "册子填报进度视图对象")
public class SubmissionProgressVo
{
    /** 产业图是否已完成 */
    @Schema(description = "产业图是否已完成（挂了至少 2 条链且证据达标，由服务层回填）", example = "true")
    private Boolean industryDone;

    /** 岗位图是否已完成 */
    @Schema(description = "岗位图是否已完成（岗位非空且必填齐全，由服务层回填）", example = "false")
    private Boolean postDone;

    /** 能力表是否已完成 */
    @Schema(description = "能力表是否已完成（五维齐全，由服务层回填）", example = "false")
    private Boolean capabilityDone;

    /** 完成百分比 */
    @Schema(description = "完成百分比（0-100 整数，三个组件已完成的占数，由服务层回填）", example = "33")
    private Integer percent;

    /** 步骤明细 */
    @Schema(description = "步骤明细（前端渲染向导条用，由服务层回填）")
    private List<FillStepVo> steps;
}
