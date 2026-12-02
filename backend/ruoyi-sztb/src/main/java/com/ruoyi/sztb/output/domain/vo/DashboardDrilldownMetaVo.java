package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策驾驶舱 · 下钻元数据（模块 07 · T07-10 · 2026-10-25 新增）
 *
 * <p><b>用途</b>：把「哪张卡点下去该看什么」这层映射交给后端下发，前端只用一张
 * {@code module -> 卡片} 的映射表就能给驾驶舱所有模块挂上点击行为，
 * 不必为每个卡片硬编码目标路由与查询参数，也不必为新增下钻点改前端。
 *
 * <p><b>两种下钻方式</b>（{@link #drillMode}）：
 * <ul>
 *   <li>{@code drawer} —— 推荐。前端在本页弹出一个通用抽屉，调
 *       {@code GET /sztb/dashboard/drilldown?module=xxx} 渲染表格，可再调
 *       {@code GET /sztb/dashboard/drilldown/export} 导出。数字与卡片严格一致，
 *       因为明细与统计同源；</li>
 *   <li>{@code route} —— 兜底。跳转到对应的完整业务台账页，适合用户要继续做操作
 *       （改状态、派任务）而不只是看明细的场景。{@link #routeQuery} 给出建议入参。</li>
 * </ul>
 *
 * @author yly
 */
@Schema(description = "决策驾驶舱·下钻元数据")
@Getter
@Setter
@NoArgsConstructor
public class DashboardDrilldownMetaVo
{
    @Schema(description = "下钻模块标识（调 /drilldown 时原样回传）")
    private String module;

    @Schema(description = "模块中文名，可直接作抽屉标题")
    private String title;

    @Schema(description = "对应驾驶舱上的卡片/分段 key（activeMajor / fillRate / expertAvg / coiLocked / "
            + "reviewScored / reviewPending / reviewBlocked / reviewAvoid / taskOverview）")
    private String cardKey;

    @Schema(description = "推荐下钻方式：drawer 弹明细抽屉（数字与卡片一致）/ route 跳业务台账")
    private String drillMode;

    @Schema(description = "drillMode=route 时的目标路由（取自 sys_menu 实际路径，如 /production/fill/submission）")
    private String route;

    @Schema(description = "drillMode=route 时的建议查询参数，前端合并当前 yearId 后直接 push")
    private Map<String, Object> routeQuery = new LinkedHashMap<String, Object>();

    @Schema(description = "是否支持 Excel 导出（本接口所有 module 均为 true）")
    private Boolean exportable;

    @Schema(description = "列定义，与 /drilldown 返回的 columns 完全一致，前端可提前渲染表头")
    private List<DashboardDrilldownVo.Column> columns;
}
