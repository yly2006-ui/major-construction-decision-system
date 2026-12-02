package com.ruoyi.sztb.fill.domain.vo;

import java.util.ArrayList;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;

/**
 * 四张图的渲染载荷（甲方 2026-09-29 需求）
 *
 * <p>一次请求返回四张图所需的一切，四块都可以为 null —— 带 {@code type} 参数时
 * 只返回要的那一块，不带就四块都给。
 *
 * <p><b>四块的数据来源与性质不同，别混为一谈</b>：
 * <ul>
 *   <li>{@link #industry} / {@link #post} —— 来源是**本册子的填报内容**
 *       （fill_industry_map / fill_post_map / fill_post_enterprise /
 *       fill_post_course_map），册子之间互不相干，快照前后口径一致；</li>
 *   <li>{@link #enroll} / {@link #employ} —— 来源是**导入的指标数据**
 *       （imp_row_data），挂在**专业**上而不是册子上，所以同一个专业换批次看，
 *       这两块是一样的。册子只提供「是哪个专业」这一条线索。</li>
 * </ul>
 *
 * <p>正是因为这个差别，切换册子时只有前两张图会变；后两张图的不变量是"专业"。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "四图渲染载荷")
public class ChartVo
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 专业ID */
    @Schema(description = "专业ID（招生图/就业图按它取数，与册子无关）", example = "1")
    private Long majorId;

    /** 专业名称 */
    @Schema(description = "专业名称", example = "集成电路工程技术")
    private String majorName;

    /** 产业图 */
    @Schema(description = "产业图：一个环节一行。请求未包含 industry 类型时为 null")
    private List<ChartRowVo> industry;

    /** 岗位图 */
    @Schema(description = "岗位图：一个链段一行，按 上游 → 中游 → 下游 → 未配置 排序。请求未包含 post 类型时为 null")
    private List<ChartStageVo> post;

    /** 招生图 */
    @Schema(description = "招生图：P07 页面上全部启用指标的趋势序列。请求未包含 enroll 类型时为 null")
    private List<ImpTrendVo> enroll;

    /** 就业图 */
    @Schema(description = "就业图：P08 页面上全部启用指标的趋势序列，含政策红线阈值。请求未包含 employ 类型时为 null")
    private List<ImpTrendVo> employ;

    /** 未配置分段的环节提示 */
    @Schema(description = "岗位图里有环节尚未配置链段（stage_level 为空）时置 true，"
            + "前端应提示「请教务处到产业链环节维护里补充分段」，而不是渲染一个空白分组")
    private boolean hasUnstagedLinks;

    /** 空数据提示 */
    @Schema(description = "提示信息列表（如「该专业尚未导入招生数据」）；无提示时为空列表，不是 null")
    private List<String> tips = new ArrayList<>();
}
