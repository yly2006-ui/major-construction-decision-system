package com.ruoyi.sztb.fill.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.fill.domain.vo.ChartVo;
import com.ruoyi.sztb.fill.service.IChartService;

/**
 * 四图渲染出口（甲方 2026-09-29 需求）
 *
 * <p>把「填报完成后输出四张图」做成一个只读聚合端点。路径刻意挂在
 * {@code /sztb/fill/submission/chart} 下，与册子详情 {@code /detail/{submissionId}}
 * 同一段 URL 空间 —— 调用的前置条件也一样（先有册子，才有图）。
 *
 * <p><b>为什么单独一个 Controller 而不是塞进 SubmissionController</b>：
 * 那边的 14 个端点都是册子的状态流转（提交/初审/驳回/解锁），
 * 这个端点不碰状态、只读渲染，混进去会让那个类更难读。URL 空间仍然统一。
 *
 * <p><b>后端只出数据，不出图</b>：返回的是直接可渲染的行列结构与趋势序列，
 * 不生成 ECharts option、不生成图片（1.0 不做白皮书/PDF）。
 *
 * @author ocy
 */
@Tag(name = "四图渲染", description = "专业填报完成后的四张分析图（产业图 / 岗位图 / 招生图 / 就业图）的只读渲染载荷")
@RestController
@RequestMapping("/sztb/fill/submission/chart")
public class ChartController extends BaseController {

    @Autowired
    private IChartService iChartService;

    // 角色：专业负责人/教务处/学院管理员/评审专家 —— 与 /detail/{id} 同一条 sztb:submission:query
    //      （校领导同样没有该串，与册子详情保持一致）
    // 行级：服务层调 FillPermissionSupport.visibleError，按 专业/学院/专家 三分支收窄 ——
    //      图里含岗位样本企业、课程与能力点，是册子正文的一部分，
    //      少了这一道，换个 submissionId 就能把别专业的四张图拉走（/package 有过同样的教训）
    @Operation(summary = "渲染四图", description = "一次返回四张图所需的行列数据与趋势序列。**不带 type 返回四张全部**；带 type 时只返回指定图"
            + "（逗号分隔，可选 industry 产业图 / post 岗位图 / enroll 招生图 / employ 就业图），type 取值非法直接失败而不是静默忽略。"
            + "产业图一个环节一行、岗位图一个链段一行，两图同源所以数字自洽。"
            + "招生图与就业图挂在**专业**上（数据来自导入的指标），所以同一个专业换批次看这两张图是一样的，只有前两张会随册子变。"
            + "已锁定/已快照的册子照常可渲染。返回载荷里的 tips 给出数据缺失类提示，应展示给用户而不是当错误"
            , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:submission:query')")
    @GetMapping("/{submissionId}")
    public R<ChartVo> chart(
            @Parameter(description = "册子ID") @PathVariable Long submissionId,
            @Parameter(description = "图类型，逗号分隔：industry 产业图 / post 岗位图 / enroll 招生图 / employ 就业图；不传返回四张全部")
            @RequestParam(value = "type", required = false) String type) {
        return iChartService.render(submissionId, type);
    }
}
