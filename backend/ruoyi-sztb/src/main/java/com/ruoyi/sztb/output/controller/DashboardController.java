package com.ruoyi.sztb.output.controller;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.utils.file.FileUtils;
import com.ruoyi.sztb.output.domain.vo.CurrentBatchVo;
import com.ruoyi.sztb.output.domain.vo.DashboardDrilldownMetaVo;
import com.ruoyi.sztb.output.domain.vo.DashboardDrilldownVo;
import com.ruoyi.sztb.output.domain.vo.DashboardKpiVo;
import com.ruoyi.sztb.output.domain.vo.ListSummaryVo;
import com.ruoyi.sztb.output.domain.vo.ReviewProgressVo;
import com.ruoyi.sztb.output.service.IDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 决策驾驶舱（模块 07 · T07-10 / T07-11）
 *
 * <p>只读统计接口，供校领导 / 教务处看数据大屏。数据源跨 A 线（专业 / 提报册 / 批次）与 B 线（评审 / 清单 / 任务）。
 *
 * <p><b>2026-10-25 新增下钻三件套</b>（甲方反馈「驾驶舱各模块点击后无反应，无法查看明细，
 * 仅支持三张清单导出」）：
 * <ul>
 *   <li>{@code GET /drilldown-meta} —— 下钻元数据，前端据此给所有卡片挂点击；</li>
 *   <li>{@code GET /drilldown} —— 明细数据，与卡片统计同源同口径；</li>
 *   <li>{@code GET /drilldown/export} —— 明细导出 Excel。</li>
 * </ul>
 *
 * @author yly
 */
@Tag(name = "决策驾驶舱", description = "模块 07 · KPI 卡 + 三清单摘要 + 评审进度 + 当前批次状态 + 下钻明细")
@RestController
@RequestMapping("/sztb/dashboard")
@Slf4j
public class DashboardController
{
    @Autowired
    private IDashboardService dashboardService;

    @Operation(summary = "驾驶舱 KPI 卡",
            description = "在招专业数 / 填报进度 / 行动任务概览 / 专家均分 / COI 锁定任务 / 清单版本。"
                    + "可选 yearId 按学年收敛（学年为全系统唯一时间轴，见 A 线模块 02「学年主时钟」）；"
                    + "不传则统计全部学年。「在招专业数」是专业主数据口径、不随学年变化。"
                    + "「红线预警专业数」「SLA 达成率」当前无数据源，由返回体的 "
                    + "notInScope 标注；无已到期任务时 taskOnTimeRate、无已评任务时 expertAvg 返回 null，"
                    + "不臆造 0% 或 100%。")
    @PreAuthorize("@ss.hasPermi('sztb:dashboard:query')")
    @GetMapping("/kpis")
    public R<DashboardKpiVo> kpis(
            @Parameter(description = "学年ID，可选；不传则统计全部学年") @RequestParam(required = false) Long yearId)
    {
        return R.ok(dashboardService.selectKpis(yearId));
    }

    @Operation(summary = "三清单摘要",
            description = "三张清单的类型 / 状态 / 条目数 / 版本号。可选 yearId 按学年收敛；"
                    + "不传时返回全部学年的清单（按学年倒序，避免多学年同类型清单在页面混作一团）。")
    @PreAuthorize("@ss.hasPermi('sztb:dashboard:query')")
    @GetMapping("/list-summaries")
    public R<List<ListSummaryVo>> listSummaries(
            @Parameter(description = "学年ID，可选；不传则返回全部学年") @RequestParam(required = false) Long yearId)
    {
        return R.ok(dashboardService.selectListSummaries(yearId));
    }

    @Operation(summary = "评审进度摘要",
            description = "评审任务总数 / 已评 / 未评 + COI 三态分布 + 主动申报回避数。可选 yearId 按学年收敛"
                    + "（评审任务表无学年列，经提报册的学年归属收敛）；不传则统计全部学年。"
                    + "coiHit（四项命中判定）与 coiAvoid（专家主动勾选申请回避）**是两个独立维度、互不包含**，"
                    + "分别为两条进度条供数，不要相加或相互替代。")
    @PreAuthorize("@ss.hasPermi('sztb:dashboard:query')")
    @GetMapping("/review-progress-summary")
    public R<ReviewProgressVo> reviewProgressSummary(
            @Parameter(description = "学年ID，可选；不传则统计全部学年") @RequestParam(required = false) Long yearId)
    {
        return R.ok(dashboardService.selectReviewProgress(yearId));
    }

    @Operation(summary = "当前批次状态",
            description = "批次名 / 阶段 / 阶段序位 / 阶段进度 / 剩余天数，支撑驾驶舱「当前批次状态」卡"
                    + "（阶段步进条 + 剩余天数 + 百分比）。数据取自 A 线 eval_batch，**只读**。"
                    + "「当前」= 非归档批次中优先 is_current 学年、再取最近创建的一个；"
                    + "无候选批次时返回 batchId 为 null 的空对象（不臆造批次）。"
                    + "⚠️ 进度请用 stageProgress（= (阶段序位-1)/7），**不要拿 kpis 的 fillRate 代替**："
                    + "前者是「流程走到第几步」，后者是「册子交了几成」，两者语义无关。"
                    + "剩余天数以 **fillDeadline（填报截止）** 为基准，未填填报截止时为 null（不臆造 0）、"
                    + "已过期为负数；它是「计划填报截止」，真实的填报闸门是按阶段 stage=filling 判的，"
                    + "手拨阶段晚了会与实际能否提交短暂不一致。"
                    + "阶段中文名请前端查字典 eval_batch_stage，后端只下发字典值。")
    @PreAuthorize("@ss.hasPermi('sztb:dashboard:query')")
    @GetMapping("/current-batch")
    public R<CurrentBatchVo> currentBatch(
            @Parameter(description = "学年ID，可选；不传则优先当前学年") @RequestParam(required = false) Long yearId)
    {
        return R.ok(dashboardService.selectCurrentBatch(yearId));
    }

    @Operation(summary = "下钻元数据（有哪些模块可下钻）",
            description = "返回 10 个下钻点的 module 标识 / 中文名 / 对应卡片 cardKey / 推荐下钻方式 / "
                    + "兜底跳转路由 + 列定义。前端据此给驾驶舱每张卡片挂上点击行为，"
                    + "**无需为每个下钻点硬编码路由**；后端新增下钻点时前端不必改代码。"
                    + "\\n\\ndrillMode=drawer 表示推荐在本页弹明细抽屉（调 /drilldown，数字与卡片同源必然一致）；"
                    + "drillMode=route 的兜底路由取自 sys_menu 实际路径，前端需自行合并当前 yearId 后再跳转。")
    @PreAuthorize("@ss.hasPermi('sztb:dashboard:query')")
    @GetMapping("/drilldown-meta")
    public R<List<DashboardDrilldownMetaVo>> drilldownMeta()
    {
        return R.ok(dashboardService.selectDrilldownMetas());
    }

    @Operation(summary = "下钻明细",
            description = "按 module 返回明细行 + 列定义 + 总行数。**与驾驶舱卡片统计同源同口径**"
                    + "（同一张表、同一套 WHERE），故「卡片写 11、点进去 11 行」可直接自校验。"
                    + "\\n\\n可用 module：activeMajor 在招专业 / fillRate 全部提报册 / fillPending 未填报册子 / "
                    + "expertAvg 专家评分 / coiLocked COI 命中任务 / reviewScored 已评 / reviewPending 待评 / "
                    + "reviewBlocked COI 锁定（冲突确认）/ reviewAvoid 主动回避 / taskOverview 行动任务。"
                    + "\\n\\n**不分页**（学年过滤后单模块最多数千行），前端一次取全后本地筛选；"
                    + "字典列在 columns 里带 dictType，用 DictTag 翻译即可。"
                    + "\\n\\n⚠️ 为什么不复用各业务台账接口：驾驶舱按 **yearId 学年** 聚合，台账页按 "
                    + "**batchId 批次** 过滤，自 2026-10-25 放开同学年多批次并行后两者不再等价，"
                    + "拿 yearId 去查台账会出现数字对不上账。")
    @PreAuthorize("@ss.hasPermi('sztb:dashboard:query')")
    @GetMapping("/drilldown")
    public R<DashboardDrilldownVo> drilldown(
            @Parameter(description = "下钻模块标识，见 /drilldown-meta") @RequestParam String module,
            @Parameter(description = "学年ID，可选；不传则不限学年") @RequestParam(required = false) Long yearId)
    {
        return R.ok(dashboardService.selectDrilldown(module, yearId));
    }

    @Operation(summary = "下钻明细导出 Excel",
            description = "回应甲方「仅支持三张清单导出」：每个下钻模块的明细都能导出为 .xlsx，"
                    + "字典列已翻成中文（不出现 focus/transform 这类编码），表头之上附学年与导出口径说明。"
                    + "内容与 /drilldown 完全一致（同一次查询），导出的行数与卡片数字同源。"
                    + "\\n\\n⚠️ 失败时返回的是 **JSON 不是文件**，前端请按 Content-Type 判断，"
                    + "别把错误 JSON 存成 .xlsx。")
    @PreAuthorize("@ss.hasPermi('sztb:dashboard:query')")
    @GetMapping("/drilldown/export")
    public void drilldownExport(
            @Parameter(description = "下钻模块标识，见 /drilldown-meta") @RequestParam String module,
            @Parameter(description = "学年ID，可选；不传则不限学年") @RequestParam(required = false) Long yearId,
            HttpServletResponse response)
    {
        try
        {
            byte[] content = dashboardService.exportDrilldownExcel(module, yearId);
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("UTF-8");
            FileUtils.setAttachmentResponseHeader(response, exportFileName(module));
            response.setContentLength(content.length);
            response.getOutputStream().write(content);
            response.getOutputStream().flush();
        }
        catch (IOException e)
        {
            log.error("驾驶舱下钻明细导出失败：module={}，yearId={}", module, yearId, e);
            try
            {
                // 响应可能已被写入部分内容，再写状态会抛 IllegalStateException，尽力而为
                writeJsonError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "导出失败");
            }
            catch (Exception ignored)
            {
                log.warn("响应状态写入失败：module={}", module);
            }
        }
        catch (RuntimeException e)
        {
            // 模块非法等业务异常：同样回 JSON 而不是半截文件，前端据 Content-Type 识别
            log.warn("驾驶舱下钻明细导出被拒绝：module={}，原因={}", module, e.getMessage());
            try
            {
                writeJsonError(response, HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
            }
            catch (IOException ex)
            {
                log.warn("响应状态写入失败：module={}", module);
            }
        }
    }

    /**
     * 导出文件名：{模块中文名}_{时间戳}.xlsx
     *
     * <p>文件名的中文部分由 {@code FileUtils.setAttachmentResponseHeader} 做 URL 编码，
     * 故这里只负责拼名、不自行 encode（自行 encode 会被二次编码成乱码）。
     *
     * @param module 模块标识
     * @return 文件名
     */
    private String exportFileName(String module)
    {
        String title;
        try
        {
            title = dashboardService.selectDrilldown(module, null).getTitle();
        }
        catch (RuntimeException e)
        {
            title = module;
        }
        String stamp = new java.text.SimpleDateFormat("yyyyMMddHHmm").format(new java.util.Date());
        return title + "_" + stamp + ".xlsx";
    }

    /**
     * 下载失败的 JSON 应答。**不用 sendError**：Spring Boot 会把它转发到 /error，
     * 若依安全链把 /error 当未认证请求处理，客户端实际收到 200 + code=401，
     * 真实的 4xx/5xx 被吞掉（前端会把空文件当下载成功）。与 {@code OutThreeListController} 同一姿势。
     *
     * @param response HTTP 响应
     * @param status   HTTP 状态码
     * @param msg      提示
     * @throws IOException 写响应异常
     */
    private void writeJsonError(HttpServletResponse response, int status, String msg) throws IOException
    {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        String safe = msg == null ? "导出失败" : msg.replace("\"", "'");
        response.getWriter().write("{\"code\":" + status + ",\"msg\":\"" + safe + "\"}");
    }
}
