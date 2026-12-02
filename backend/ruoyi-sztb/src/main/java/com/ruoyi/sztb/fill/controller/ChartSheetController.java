package com.ruoyi.sztb.fill.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.fill.domain.create.ChartSheetSaveDto;
import com.ruoyi.sztb.fill.domain.vo.ChartSheetVo;
import com.ruoyi.sztb.fill.service.IChartSheetService;

/**
 * 产业图 / 岗位图表格填报（模块 04 · 2026-11-01 甲方需求）
 *
 * <p><b>为什么单独一个 Controller、又挂在 fill 下</b>：数据归属是填报（A 线），
 * 但业务口径与老的四图卡片填报完全不同——老接口一行一个资源、按行增删改，
 * 新接口是<b>整张表一次读写</b>。两者并存期间，路由必须能一眼分清，
 * 因此给独立前缀 {@code /sztb/fill/chartSheet}，而不是塞进
 * {@code /sztb/fill/industryMap} 里当子路径。
 *
 * <p><b>三个接口三种权限，不是一个权限打天下</b>：
 * <ul>
 *   <li>{@code list} —— 打开自己的表（专业负责人）；</li>
 *   <li>{@code edit} —— 保存（专业负责人）；</li>
 *   <li>{@code query} —— 只读查看（学院管理员、校领导、评审专家）。
 *       专家没有填报菜单，所以不能要求他们也持有 {@code list}。</li>
 * </ul>
 *
 * <p>行级隔离不在本类做：{@code get/ view} 走 {@code submissionService.visibleError}，
 * {@code save} 走 {@code editableError}，与老模块同一套口径。
 *
 * <p><b>本模块不新增菜单</b>：三个权限串作为按钮挂在既有菜单「产业图」下，
 * 前端在页面里加「卡片 / 表格」切换即可。少开一个菜单，就少一个
 * 「父菜单未授权导致叶子失效」的坑（见 102 角色当前的问题）。
 *
 * @author ocy
 */
@Tag(name = "四图表格填报", description = "产业图/岗位图的表格模式：整表读写，JSON 存储，乐观锁；老卡片填报保留不动")
@RestController
@RequestMapping("/sztb/fill/chartSheet")
public class ChartSheetController extends BaseController
{
    @Autowired
    private IChartSheetService chartSheetService;

    /**
     * 打开表格（填报端）
     *
     * @param submissionId 册子ID
     * @param sheetType    industry=产业图 / post=岗位图
     * @return 表格视图；未填过时返回空壳（version=0）
     */
    @Operation(summary = "打开表格（填报端）",
            description = "未填过时也返回对象（sheetId=null、version=0、payloadJson=null），前端据此判定新建还是续填；"
                    + "册子已提交锁定时仍可读，但要改必须先退回或解锁",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chartSheet:list')")
    @GetMapping("/{submissionId}/{sheetType}")
    public R<ChartSheetVo> get(@Parameter(description = "册子ID") @PathVariable Long submissionId,
            @Parameter(description = "表格类型：industry=产业图 / post=岗位图") @PathVariable String sheetType)
    {
        return R.ok(chartSheetService.get(submissionId, sheetType));
    }

    /**
     * 整表保存
     *
     * <p>请求体里的 {@code payloadJson} 就是用户看到的整张表，服务端原样存、不重排。
     * {@code version} 必须回传打开时拿到的值：不一致会被拒绝（提示刷新），
     * 内容一字未改时则直接返回现有行、不推进版本号。
     *
     * @param dto 入参
     * @return 保存后的完整行（含新版本号、新行数）
     */
    @Operation(summary = "整表保存",
            description = "整表覆盖语义，不是增量；带乐观锁（version 不一致则拒绝）与内容摘要短路（内容未变不推进版本）；"
                    + "只做结构校验（能否解析成对象、rows 是否为数组），不做业务校验",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chartSheet:edit')")
    @Log(title = "四图表格填报", businessType = BusinessType.UPDATE)
    @PostMapping("/save")
    public R<ChartSheetVo> save(@Validated @RequestBody ChartSheetSaveDto dto)
    {
        return chartSheetService.save(dto);
    }

    /**
     * 只读查看（院长 / 校领导 / 专家）
     *
     * <p>与 {@code get} 返回同样的结构，区别只在权限串与不过编辑守卫：
     * 册子提交锁定后仍要能看，这是「院长能审、专家能看到图」的前提。
     *
     * @param submissionId 册子ID
     * @param sheetType    industry=产业图 / post=岗位图
     * @return 表格视图
     */
    @Operation(summary = "只读查看表格（院长/校领导/专家）",
            description = "与填报端返回同一结构；不过编辑守卫，册子锁定后仍可看；行级可见性照样校验",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chartSheet:query')")
    @GetMapping("/view/{submissionId}/{sheetType}")
    public R<ChartSheetVo> view(@Parameter(description = "册子ID") @PathVariable Long submissionId,
            @Parameter(description = "表格类型：industry=产业图 / post=岗位图") @PathVariable String sheetType)
    {
        return R.ok(chartSheetService.view(submissionId, sheetType));
    }
}
