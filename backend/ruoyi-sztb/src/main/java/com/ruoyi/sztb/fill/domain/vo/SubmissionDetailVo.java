package com.ruoyi.sztb.fill.domain.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 册子填报全集视图对象（模块 04 / T04-1）
 *
 * 填报页一次拉齐：册子头 + 四图一表的全部明细行 + 校验报告 + 运行时参数。
 * <p>
 * 为什么不拆成多个接口：填报页是「一屏多卡片」的编辑态，拆开会有 7 个并发请求
 * 且各卡片之间的红黄标要等所有请求回来才能算得准；一次给全反而是最省往返的做法。
 * <p>
 * params 随详情一起下发是刻意的：阈值（挂起判定分钟数、证据家数下限、基准线等）全部
 * 由服务端下发，前端不得硬编码，否则改参数要跟着发版。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "册子填报全集视图对象")
public class SubmissionDetailVo
{
    /** 册子头 */
    @Schema(description = "册子头（含进度）")
    private SubmissionVo submission;

    /** 产业图挂接行 */
    @Schema(description = "产业图挂接行（含每条链下的证据企业）")
    private List<IndustryMapVo> industryMaps;

    /** 核心岗位行 */
    @Schema(description = "岗位图核心岗位行（含样本企业与三级映射）")
    private List<PostMapVo> posts;

    /** 岗位→能力点→课程三级映射 */
    @Schema(description = "三级映射明细（按岗位组织时可由 posts 内嵌，本列表为扁平全量）")
    private List<PostCourseMapVo> courseMaps;

    /** 能力表五维自评 */
    @Schema(description = "能力表五维自评（固定五条，缺维表示尚未填）")
    private List<AbilitySelfVo> abilities;

    /** 校验报告 */
    @Schema(description = "校验报告（缓存的上次校验结论，供进入页面即渲染红黄标）")
    private FillCheckReportVo checkReport;

    /** 运行时参数 */
    @Schema(description = "填报运行时参数（阈值由服务端下发，前端不得硬编码）")
    private FillRuntimeParamVo params;

    /**
     * 当前登录账号能否修改本册子
     *
     * <p><b>可编辑判定由服务端唯一下发</b>：行级归属 + 批次阶段 + 册子状态三者合一
     * （口径见 {@code ISubmissionService#editableError}）。前端**不得**再自行按册子状态
     * 算一遍 —— 填报工作台与专业画像的产业图是两个入口，各算一遍必然漂移：
     * 实锤 2026-10-08，工作台按册子状态 + 批次阶段（filling）判「没有可填批次」，
     * 产业图按册子状态（draft）判「可编辑」且能落库，同一份册子给出两个答案。
     */
    @Schema(description = "当前账号能否修改本册子（服务端权威判定，前端不得自行按状态推算）", example = "true")
    private Boolean editable;

    /** 不可编辑时的原因 */
    @Schema(description = "不可编辑时的可展示原因；editable=true 时为 null", example = "批次已进入评审及之后阶段（当前阶段：reviewing）……")
    private String editableError;
}
