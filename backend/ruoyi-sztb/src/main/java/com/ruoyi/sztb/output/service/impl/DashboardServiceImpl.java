package com.ruoyi.sztb.output.service.impl;

import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DictUtils;
import com.ruoyi.sztb.output.domain.vo.CurrentBatchVo;
import com.ruoyi.sztb.output.domain.vo.DashboardDrilldownMetaVo;
import com.ruoyi.sztb.output.domain.vo.DashboardDrilldownVo;
import com.ruoyi.sztb.output.domain.vo.DashboardKpiVo;
import com.ruoyi.sztb.output.domain.vo.ListSummaryVo;
import com.ruoyi.sztb.output.domain.vo.ReviewProgressVo;
import com.ruoyi.sztb.output.mapper.DashboardMapper;
import com.ruoyi.sztb.output.service.IDashboardService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import com.ruoyi.sztb.support.util.MapRowUtils;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

/**
 * 决策驾驶舱服务实现（模块 07 · T07-10）
 *
 * <p>统计口径随可选 yearId 收敛（详见 {@link com.ruoyi.sztb.output.service.IDashboardService}）。
 *
 * @author yly
 */
@Service
@Slf4j
public class DashboardServiceImpl implements IDashboardService
{
    /** 当前无数据源的卡片：依赖尚未落地的 L1 红线与 SLA 链 */
    private static final List<String> NOT_IN_SCOPE = Arrays.asList("redLineWarnCount", "slaRate");

    /**
     * 批次七阶段声明顺序（与设计稿 dict {@code eval_batch_stage} 的 7 值逐一对应）
     *
     * <p>顺序即进度含义，**不可随意调换**——{@code stageProgress} 直接由下标算出。
     */
    private static final List<String> BATCH_STAGES = Arrays.asList(
            "prepare", "filling", "snapshot", "reviewing", "verdict", "list_lock", "archived");

    @Autowired
    private DashboardMapper dashboardMapper;

    /** 名称回填的统一出口：本类不自行联名称表，一律经此按 ID 批量取名 */
    @Autowired
    private IOrgNameService orgNameService;

    @Override
    public DashboardKpiVo selectKpis(Long yearId)
    {
        DashboardKpiVo vo = new DashboardKpiVo();
        // 在招专业数是主数据口径，与学年无关，恒为全库（见 DashboardMapper 类注释）
        vo.setActiveMajorCount(dashboardMapper.countActiveMajors());

        int fillTotal = dashboardMapper.countSubmissions(yearId);
        int fillDone = dashboardMapper.countSubmissionsSubmitted(yearId);
        vo.setFillTotal(fillTotal);
        vo.setFillSubmitted(fillDone);
        vo.setFillRate(ratio(fillDone, fillTotal));

        vo.setTaskTotal(dashboardMapper.countTasks(yearId));
        vo.setTaskInProgress(dashboardMapper.countTasksInProgress(yearId));
        vo.setTaskDue(dashboardMapper.countTasksDue(yearId));
        vo.setTaskOnTime(dashboardMapper.countTasksOnTime(yearId));
        vo.setTaskOverdue(dashboardMapper.countTasksOverdue(yearId));
        // 复用上面已查的两个计数组装比率，不重复发 SQL
        vo.setTaskOnTimeRate(ratio(vo.getTaskOnTime(), vo.getTaskDue()));

        // 专家均分 / COI 锁定 / 清单版本三张卡
        vo.setExpertAvg(avgOf(dashboardMapper.avgExpertTotalLevel(yearId)));
        vo.setCoiLocked(dashboardMapper.countCoiLocked(yearId));
        vo.setListVersion(dashboardMapper.selectLatestListVersion(yearId));

        vo.setNotInScope(NOT_IN_SCOPE);
        log.debug("驾驶舱 KPI 已生成（yearId={}）：在招专业 {}，填报 {}/{}，任务 {} 条，专家均分 {}",
                yearId, vo.getActiveMajorCount(), fillDone, fillTotal, vo.getTaskTotal(), vo.getExpertAvg());
        return vo;
    }

    @Override
    public List<ListSummaryVo> selectListSummaries(Long yearId)
    {
        List<ListSummaryVo> list = new ArrayList<ListSummaryVo>();
        for (Map<String, Object> row : dashboardMapper.selectListSummaries(yearId))
        {
            ListSummaryVo v = new ListSummaryVo();
            v.setListType((String) row.get("listType"));
            v.setListStatus((String) row.get("listStatus"));
            Object cnt = row.get("itemCount");
            v.setItemCount(cnt == null ? null : Integer.valueOf(cnt.toString()));
            v.setListVersion((String) row.get("listVersion"));
            list.add(v);
        }
        return list;
    }

    @Override
    public ReviewProgressVo selectReviewProgress(Long yearId)
    {
        ReviewProgressVo vo = new ReviewProgressVo();
        int total = dashboardMapper.countAssigns(yearId);
        int scored = dashboardMapper.countAssignsSubmitted(yearId);
        // 冲突锁定：既没提交、也不该催办，必须从待评中剔除（否则四类相加会超过 total）
        int blocked = dashboardMapper.countAssignsCoiLocked(yearId);
        vo.setTotal(total);
        vo.setScored(scored);
        // 四类互斥可加和：pending = total - scored - blocked
        vo.setPending(Math.max(total - scored - blocked, 0));
        vo.setBlocked(blocked);
        // 锁定按来源拆分（互斥四段：scored + pending + conflict + avoid = total）：
        // avoid = 锁定任务中存在已提交回避申报问卷的；conflict = 其余（管理端冲突日志确认锁定的）
        int lockedAvoid = dashboardMapper.countAssignsCoiLockedAvoid(yearId);
        vo.setCoiLockedAvoid(Math.min(lockedAvoid, blocked));
        vo.setCoiLockedConflict(blocked - vo.getCoiLockedAvoid());
        vo.setCoiHit(dashboardMapper.countAssignsCoiHit(yearId));
        vo.setCoiCleared(dashboardMapper.countAssignsCoiCleared(yearId));
        vo.setCoiUnfilled(dashboardMapper.countAssignsCoiUnfilled(yearId));
        // 主动申报回避：与 coiHit 独立统计（hit 是四项命中判定，本项是专家主动申请），见 Mapper 注释
        vo.setCoiAvoid(dashboardMapper.countCoiAvoid(yearId));
        return vo;
    }

    @Override
    public CurrentBatchVo selectCurrentBatch(Long yearId)
    {
        CurrentBatchVo vo = new CurrentBatchVo();
        Map<String, Object> row = dashboardMapper.selectCurrentBatch(yearId);
        if (row == null || row.isEmpty())
        {
            // 无候选批次：下发空对象，前端据 batchId == null 判「暂无批次」
            log.debug("驾驶舱当前批次：无候选批次（yearId={}）", yearId);
            return vo;
        }
        vo.setBatchId(MapRowUtils.asLong(row.get("batchId")));
        vo.setBatchCode(MapRowUtils.asString(row.get("batchCode")));
        vo.setBatchName(MapRowUtils.asString(row.get("batchName")));
        vo.setYearId(MapRowUtils.asLong(row.get("yearId")));
        // 学年名按 ID 回填：只下学年 ID 前端无法显示，名称走 OrgNameService（不在此联表）
        if (vo.getYearId() != null)
        {
            vo.setYearName(orgNameService.yearNames(Collections.singleton(vo.getYearId())).get(vo.getYearId()));
        }
        String stage = MapRowUtils.asString(row.get("stage"));
        vo.setStage(stage);
        vo.setStageEnteredAt(MapRowUtils.asDate(row.get("stageEnteredAt")));
        vo.setFillDeadline(MapRowUtils.asDate(row.get("fillDeadline")));
        vo.setPlannedLockAt(MapRowUtils.asDate(row.get("plannedLockAt")));
        // 剩余天数 = 距**填报截止**（fill_deadline）的自然日差，由 SQL 的 DATEDIFF 直接算出：
        // 以**数据库时区**为准，避免应用服务器与数据库时区不一致导致「剩余天数差一天」这类静默错误。
        // 未填填报截止时为 null —— 不臆造 0，也不回落到别的日期（口径见 DashboardMapper#selectCurrentBatch）
        vo.setRemainDays(MapRowUtils.asLong(row.get("remainDays")));

        // 阶段序位与进度：以 eval_batch_stage 字典的声明顺序为准（七阶段状态机）
        int idx = BATCH_STAGES.indexOf(stage);
        vo.setStageIndex(idx < 0 ? null : idx + 1);
        vo.setStageTotal(BATCH_STAGES.size());
        vo.setStageProgress(progressOf(idx));
        log.debug("驾驶舱当前批次：{} / {} / 距填报截止 {} 天", vo.getBatchName(), stage, vo.getRemainDays());
        return vo;
    }

    /**
     * 阶段进度：(阶段序位 - 1) / 总阶段数
     *
     * <p>口径说明：第 1 阶段（prepare）为 **0%**——刚进流程还没走完任何阶段。
     * 不要写成 {@code index / 7}：0-based 索引直接除会把 prepare 阶段显示成 1/7≈14%。
     *
     * @param index 0-based 阶段索引；-1 表示阶段值不在字典内
     * @return 保留 2 位的进度，或 null（阶段值不认识时不臆造）
     */
    private BigDecimal progressOf(int index)
    {
        if (index < 0)
        {
            return null;
        }
        return BigDecimal.valueOf(index)
                .divide(BigDecimal.valueOf(BATCH_STAGES.size()), 2, RoundingMode.HALF_UP);
    }

    /**
     * 比率计算：**分母为 0 时返回 null**，不臆造 0% 或 100%
     *
     * @param numerator 分子
     * @param denominator 分母
     * @return 保留 2 位的比率，或 null
     */
    private BigDecimal ratio(int numerator, int denominator)
    {
        if (denominator <= 0)
        {
            return null;
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    /**
     * 均分归一：保留 2 位；**无样本（null）时原样返回 null**，不臆造值
     *
     * @param avg 聚合得到的平均值，可能为 null
     * @return 保留 2 位的均分，或 null
     */
    private BigDecimal avgOf(BigDecimal avg)
    {
        return avg == null ? null : avg.setScale(2, RoundingMode.HALF_UP);
    }

    // ==================================================================================
    // 下钻（模块 07 · T07-11 · 2026-10-25 新增）
    //
    // 背景：甲方反馈「驾驶舱中各个模块点击后无反应，无法进一步查看明细」。
    // 驾驶舱原有接口全是聚合，一行明细都不返回；而业务台账页是按 batchId 过滤的，
    // 与驾驶舱的 yearId 口径不等价（同学年多批次并行已放开），故下钻必须由驾驶舱自己出。
    //
    // 设计取舍：**不分页**。一个学年过滤后单模块最多数千行，一次取全让前端
    // 「先看全貌再本地筛选」，同时保证 total 与卡片数字同源、可自校验。
    // ==================================================================================

    /** 下钻模块：在招专业（KPI 卡 activeMajor） */
    private static final String M_ACTIVE_MAJOR = "activeMajor";
    /** 下钻模块：全部提报册（KPI 卡 fillRate 的分母口径） */
    private static final String M_FILL_RATE = "fillRate";
    /** 下钻模块：未填报提报册（KPI 卡 fillRate 的「未填报 N 份」） */
    private static final String M_FILL_PENDING = "fillPending";
    /** 下钻模块：专家评分明细（KPI 卡 expertAvg） */
    private static final String M_EXPERT_AVG = "expertAvg";
    /** 下钻模块：COI 命中任务（KPI 卡 coiLocked） */
    private static final String M_COI_LOCKED = "coiLocked";
    /** 下钻模块：已评任务（进度环 scored） */
    private static final String M_REVIEW_SCORED = "reviewScored";
    /** 下钻模块：待评任务（进度环 pending） */
    private static final String M_REVIEW_PENDING = "reviewPending";
    /** 下钻模块：COI 锁定（冲突确认来源，进度环 blocked 减去回避部分） */
    private static final String M_REVIEW_BLOCKED = "reviewBlocked";
    /** 下钻模块：主动回避（进度环 avoid） */
    private static final String M_REVIEW_AVOID = "reviewAvoid";
    /** 下钻模块：行动任务（行动任务概览） */
    private static final String M_TASK_OVERVIEW = "taskOverview";

    /** 布尔列的字典类型哨兵：值存 '1'/'0'，展示为「是」/「否」 */
    private static final String DICT_FLAG = "__flag__";

    @Override
    public DashboardDrilldownVo selectDrilldown(String module, Long yearId)
    {
        String m = module == null ? "" : module.trim();
        List<Map<String, Object>> rows = queryDrilldownRows(m, yearId);
        DashboardDrilldownVo vo = new DashboardDrilldownVo();
        vo.setModule(m);
        vo.setTitle(titleOf(m));
        vo.setColumns(columnsOf(m));
        vo.setRows(rows);
        vo.setTotal(rows.size());
        log.debug("驾驶舱下钻：module={}，yearId={}，明细 {} 行", m, yearId, rows.size());
        return vo;
    }

    @Override
    public List<DashboardDrilldownMetaVo> selectDrilldownMetas()
    {
        List<DashboardDrilldownMetaVo> list = new ArrayList<DashboardDrilldownMetaVo>();
        // 顺序即页面建议顺序：先 KPI 四张卡，再评审进度四段，最后行动任务
        list.add(meta(M_ACTIVE_MAJOR, "activeMajor", "/org/major", query("majorStatus", "active")));
        list.add(meta(M_FILL_RATE, "fillRate", "/production/fill/submission", query(null, null)));
        list.add(meta(M_FILL_PENDING, "fillRate", "/production/fill/submission", query(null, null)));
        list.add(meta(M_EXPERT_AVG, "expertAvg", "/expertList/score", query(null, null)));
        list.add(meta(M_COI_LOCKED, "coiLocked", "/assign", query("coiStatus", "hit")));
        list.add(meta(M_REVIEW_SCORED, "reviewScored", "/assign", query("assignStatus", "submitted")));
        list.add(meta(M_REVIEW_PENDING, "reviewPending", "/assign", query(null, null)));
        list.add(meta(M_REVIEW_BLOCKED, "reviewBlocked", "/assign", query("assignStatus", "coi_locked")));
        list.add(meta(M_REVIEW_AVOID, "reviewAvoid", "/assign", query("assignStatus", "coi_locked")));
        list.add(meta(M_TASK_OVERVIEW, "taskOverview", "/task", query(null, null)));
        return list;
    }

    @Override
    public byte[] exportDrilldownExcel(String module, Long yearId)
    {
        DashboardDrilldownVo data = selectDrilldown(module, yearId);
        List<DashboardDrilldownVo.Column> columns = data.getColumns();
        String yearText = yearNameOf(yearId);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        try (XSSFWorkbook wb = new XSSFWorkbook())
        {
            Sheet sheet = wb.createSheet(sheetNameOf(data.getTitle()));
            sheet.getFooter().setCenter("第 &P 页 / 共 &N 页");

            CellStyle titleStyle = buildStyle(wb, 14, true, IndexedColors.WHITE);
            CellStyle infoStyle = buildStyle(wb, 10, false, IndexedColors.WHITE);
            CellStyle headStyle = buildStyle(wb, 10, true, IndexedColors.GREY_25_PERCENT);
            CellStyle textStyle = buildStyle(wb, 10, false, IndexedColors.WHITE);
            CellStyle numberStyle = buildStyle(wb, 10, false, IndexedColors.WHITE);
            numberStyle.setAlignment(HorizontalAlignment.RIGHT);

            int lastCol = Math.max(columns.size() - 1, 0);
            int r = 0;

            Row titleRow = sheet.createRow(r++);
            titleRow.setHeightInPoints(26);
            mergedCell(sheet, titleRow, lastCol, data.getTitle(), titleStyle);

            // 信息行把「口径来源」写在表头之上：拿这张表跟驾驶舱核数的人，第一眼要看到
            // 它是按学年口径取的、与卡片同源，而不是某个批次的台账
            Row infoRow = sheet.createRow(r++);
            infoRow.setHeightInPoints(20);
            mergedCell(sheet, infoRow, lastCol,
                    "学年：" + yearText + "　|　共 " + data.getTotal() + " 行"
                            + "　|　导出时间：" + sdf.format(new Date())
                            + "　|　数据口径与驾驶舱卡片一致（按学年聚合）",
                    infoStyle);

            Row headRow = sheet.createRow(r++);
            headRow.setHeightInPoints(22);
            for (int c = 0; c < columns.size(); c++)
            {
                Cell cell = headRow.createCell(c);
                cell.setCellValue(str(columns.get(c).getLabel()));
                cell.setCellStyle(headStyle);
            }

            for (Map<String, Object> row : data.getRows())
            {
                Row xr = sheet.createRow(r++);
                for (int c = 0; c < columns.size(); c++)
                {
                    DashboardDrilldownVo.Column col = columns.get(c);
                    Cell cell = xr.createCell(c);
                    Object v = row.get(col.getKey());
                    cell.setCellStyle(Boolean.TRUE.equals(col.getNumeric()) ? numberStyle : textStyle);
                    writeCell(cell, v, col.getDictType());
                }
            }

            for (int c = 0; c < columns.size(); c++)
            {
                Integer w = columns.get(c).getWidth();
                sheet.setColumnWidth(c, (w == null ? 14 : w) * 256);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);
            log.info("驾驶舱下钻明细已导出：module={}，yearId={}，{} 行", module, yearId, data.getTotal());
            return out.toByteArray();
        }
        catch (Exception e)
        {
            log.error("驾驶舱下钻明细导出失败：module={}，yearId={}", module, yearId, e);
            throw new ServiceException("导出失败：" + e.getMessage());
        }
    }

    /**
     * 按模块取明细行（含模块合法性校验）
     *
     * <p>每个分支对应的 Mapper SQL 与同名 count 方法同源，改动时务必成对修改，
     * 否则「卡片数字 = 明细行数」这条自校验会失效。
     *
     * @param module 模块标识
     * @param yearId 学年ID，可空
     * @return 明细行
     */
    private List<Map<String, Object>> queryDrilldownRows(String module, Long yearId)
    {
        List<Map<String, Object>> rows = switch (module)
        {
            case M_ACTIVE_MAJOR -> dashboardMapper.selectDrilldownMajors();
            case M_FILL_RATE -> dashboardMapper.selectDrilldownSubmissions(yearId, false);
            case M_FILL_PENDING -> dashboardMapper.selectDrilldownSubmissions(yearId, true);
            case M_EXPERT_AVG -> dashboardMapper.selectDrilldownScores(yearId);
            case M_COI_LOCKED -> dashboardMapper.selectDrilldownAssigns(yearId, "coiHit");
            case M_REVIEW_SCORED -> dashboardMapper.selectDrilldownAssigns(yearId, "scored");
            case M_REVIEW_PENDING -> dashboardMapper.selectDrilldownAssigns(yearId, "pending");
            case M_REVIEW_BLOCKED -> dashboardMapper.selectDrilldownAssigns(yearId, "blocked");
            case M_REVIEW_AVOID -> dashboardMapper.selectDrilldownAssigns(yearId, "avoid");
            case M_TASK_OVERVIEW -> dashboardMapper.selectDrilldownTasks(yearId);
            default -> throw new ServiceException("不支持下钻的模块：" + module
                    + "（可选：activeMajor / fillRate / fillPending / expertAvg / coiLocked / "
                    + "reviewScored / reviewPending / reviewBlocked / reviewAvoid / taskOverview）");
        };
        return rows == null ? new ArrayList<Map<String, Object>>() : rows;
    }

    /**
     * 模块中文名（导出文件名、抽屉标题、Sheet 名共用一处，避免三处各写一份）
     *
     * @param module 模块标识
     * @return 中文名；未知模块原样返回
     */
    private static String titleOf(String module)
    {
        return switch (module)
        {
            case M_ACTIVE_MAJOR -> "在招专业明细";
            case M_FILL_RATE -> "提报册填报明细";
            case M_FILL_PENDING -> "未填报提报册明细";
            case M_EXPERT_AVG -> "专家评分明细";
            case M_COI_LOCKED -> "COI 命中任务明细";
            case M_REVIEW_SCORED -> "已评任务明细";
            case M_REVIEW_PENDING -> "待评任务明细";
            case M_REVIEW_BLOCKED -> "COI 锁定任务明细";
            case M_REVIEW_AVOID -> "主动回避任务明细";
            case M_TASK_OVERVIEW -> "行动任务明细";
            default -> module;
        };
    }

    /**
     * 列定义
     *
     * <p>列头与 key 随接口下发，前端用同一个通用表格就能渲染全部 10 个模块，
     * 不必为每个下钻点各写一张表格。字典列带 dictType，前端用 DictTag 翻译、导出时后端翻。
     *
     * @param module 模块标识
     * @return 列定义
     */
    private static List<DashboardDrilldownVo.Column> columnsOf(String module)
    {
        return switch (module)
        {
            case M_ACTIVE_MAJOR -> List.of(
                    DashboardDrilldownVo.Column.text("majorCode", "专业代码", 18),
                    DashboardDrilldownVo.Column.text("majorName", "专业名称", 26),
                    DashboardDrilldownVo.Column.text("collegeName", "所属学院", 24),
                    DashboardDrilldownVo.Column.dict("majorStatus", "专业状态", 12, "eval_major_status"),
                    DashboardDrilldownVo.Column.dict("degreeType", "学位类型", 12, "eval_degree_type"),
                    DashboardDrilldownVo.Column.number("setupYear", "设立年份", 10),
                    DashboardDrilldownVo.Column.flag("evalFlag", "参评标记", 10));
            case M_FILL_RATE, M_FILL_PENDING -> List.of(
                    DashboardDrilldownVo.Column.text("submissionCode", "册子编号", 26),
                    DashboardDrilldownVo.Column.text("majorName", "专业", 24),
                    DashboardDrilldownVo.Column.text("collegeName", "学院", 24),
                    DashboardDrilldownVo.Column.text("batchName", "批次", 28),
                    DashboardDrilldownVo.Column.dict("status", "册子状态", 12, "eval_submission_status"),
                    DashboardDrilldownVo.Column.text("submitTime", "提交时间", 20),
                    DashboardDrilldownVo.Column.number("elapsedMinutes", "填报耗时(分钟)", 14),
                    DashboardDrilldownVo.Column.flag("helpFlag", "超填报基准线", 12));
            case M_EXPERT_AVG -> List.of(
                    DashboardDrilldownVo.Column.text("majorName", "专业", 24),
                    DashboardDrilldownVo.Column.text("collegeName", "学院", 22),
                    DashboardDrilldownVo.Column.text("expertName", "专家", 14),
                    DashboardDrilldownVo.Column.number("totalLevel", "总分档位", 10),
                    DashboardDrilldownVo.Column.text("overallJudge", "总体评价", 40),
                    DashboardDrilldownVo.Column.dict("scoreStatus", "评分状态", 12, "eval_score_status"),
                    DashboardDrilldownVo.Column.text("submitTime", "提交时间", 20));
            case M_COI_LOCKED, M_REVIEW_SCORED, M_REVIEW_PENDING, M_REVIEW_BLOCKED, M_REVIEW_AVOID -> List.of(
                    DashboardDrilldownVo.Column.text("assignCode", "任务编号", 22),
                    DashboardDrilldownVo.Column.number("roundNo", "轮次", 8),
                    DashboardDrilldownVo.Column.text("majorName", "专业", 24),
                    DashboardDrilldownVo.Column.text("collegeName", "学院", 22),
                    DashboardDrilldownVo.Column.text("expertName", "专家", 14),
                    DashboardDrilldownVo.Column.dict("assignStatus", "任务状态", 12, "eval_assign_status"),
                    DashboardDrilldownVo.Column.dict("coiStatus", "COI 状态", 12, "eval_coi_status"),
                    DashboardDrilldownVo.Column.text("deadlineAt", "截止时间", 20),
                    DashboardDrilldownVo.Column.text("submitTime", "提交时间", 20));
            case M_TASK_OVERVIEW -> List.of(
                    DashboardDrilldownVo.Column.text("taskCode", "任务编号", 22),
                    DashboardDrilldownVo.Column.text("title", "任务名称", 36),
                    DashboardDrilldownVo.Column.dict("taskCategory", "任务类别", 12, "eval_task_category"),
                    DashboardDrilldownVo.Column.dict("taskStatus", "任务状态", 12, "eval_task_status"),
                    DashboardDrilldownVo.Column.dict("ownerType", "责任主体", 12, "eval_decision_owner_type"),
                    DashboardDrilldownVo.Column.text("majorName", "专业", 22),
                    DashboardDrilldownVo.Column.text("collegeName", "学院", 22),
                    DashboardDrilldownVo.Column.text("dueAt", "截止时间", 20),
                    DashboardDrilldownVo.Column.number("progress", "进度(%)", 10),
                    DashboardDrilldownVo.Column.flag("overdueFlag", "是否逾期", 10));
            default -> List.of();
        };
    }

    /**
     * 组装一条下钻元数据
     *
     * @param module     模块标识
     * @param cardKey    对应驾驶舱卡片 key
     * @param route      兜底跳转的业务台账路由（取自 sys_menu 实际路径）
     * @param routeQuery 建议查询参数（前端须再合并当前 yearId）
     * @return 元数据
     */
    private static DashboardDrilldownMetaVo meta(String module, String cardKey, String route,
            Map<String, Object> routeQuery)
    {
        DashboardDrilldownMetaVo v = new DashboardDrilldownMetaVo();
        v.setModule(module);
        v.setTitle(titleOf(module));
        v.setCardKey(cardKey);
        // 默认推荐抽屉：明细与卡片同源，数字必然一致；跳台账留给「要继续操作」的场景
        v.setDrillMode("drawer");
        v.setRoute(route);
        v.setRouteQuery(routeQuery);
        v.setExportable(Boolean.TRUE);
        v.setColumns(columnsOf(module));
        return v;
    }

    /**
     * 构造单键查询参数（空键返回空 Map，供无筛选条件的模块用）
     */
    private static Map<String, Object> query(String key, Object value)
    {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        if (key != null)
        {
            map.put(key, value);
        }
        return map;
    }

    /**
     * 写单元格：字典列翻中文、布尔列写是/否、数字写数值、日期格式化、其余按文本
     *
     * @param cell     目标单元格
     * @param v        原始值
     * @param dictType 字典类型（{@link #DICT_FLAG} 表示布尔列），可空
     */
    private static void writeCell(Cell cell, Object v, String dictType)
    {
        if (v == null)
        {
            cell.setCellValue("");
            return;
        }
        if (DICT_FLAG.equals(dictType))
        {
            // 库里存 '1'/'0'，人工看表要看到「是」/「否」而不是裸编码
            cell.setCellValue("1".equals(String.valueOf(v)) ? "是" : "否");
            return;
        }
        if (dictType != null)
        {
            String label = DictUtils.getDictLabel(dictType, String.valueOf(v));
            // 字典里查不到时保留原值：宁可露出编码，也不要静默变空白
            cell.setCellValue(label == null || label.isEmpty() ? String.valueOf(v) : label);
            return;
        }
        if (v instanceof Date d)
        {
            cell.setCellValue(new SimpleDateFormat("yyyy-MM-dd HH:mm").format(d));
            return;
        }
        cell.setCellValue(String.valueOf(v));
    }

    /**
     * 带底纹的单元格样式
     *
     * @param wb    工作簿
     * @param size  字号
     * @param bold  是否加粗
     * @param color 背景色（{@code IndexedColors.WHITE} 表示无底纹）
     * @return 样式
     */
    private static CellStyle buildStyle(XSSFWorkbook wb, int size, boolean bold, IndexedColors color)
    {
        CellStyle style = wb.createCellStyle();
        Font font = wb.createFont();
        font.setFontHeightInPoints((short) size);
        font.setBold(bold);
        style.setFont(font);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setAlignment(HorizontalAlignment.LEFT);
        if (color != IndexedColors.WHITE)
        {
            style.setFillForegroundColor(color.getIndex());
            style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    /**
     * 合并第 0 行到第 lastCol 列的单元格并写值
     *
     * @param sheet   工作表
     * @param row     行
     * @param lastCol 末列下标（&lt; 0 时不合并，直接写 A 列）
     * @param value   文本
     * @param style   样式
     */
    private static void mergedCell(Sheet sheet, Row row, int lastCol, String value, CellStyle style)
    {
        Cell cell = row.createCell(0);
        cell.setCellValue(str(value));
        cell.setCellStyle(style);
        if (lastCol > 0)
        {
            for (int c = 1; c <= lastCol; c++)
            {
                row.createCell(c).setCellStyle(style);
            }
            sheet.addMergedRegion(new CellRangeAddress(row.getRowNum(), row.getRowNum(), 0, lastCol));
        }
    }

    /**
     * 学年显示名（导出信息行用；未传 yearId 时写「全部学年」）
     *
     * <p>取不到名称时回落到 ID，不静默留空。
     */
    private String yearNameOf(Long yearId)
    {
        if (yearId == null)
        {
            return "全部学年";
        }
        String name = orgNameService.yearNames(Collections.singleton(yearId)).get(yearId);
        return name == null || name.isEmpty() ? String.valueOf(yearId) : name;
    }

    /**
     * Excel 页签名：去掉非法字符并截断到 31 字符（Excel 硬限制，超长会直接抛异常）
     */
    private static String sheetNameOf(String title)
    {
        String name = str(title).replaceAll("[\\[\\]:*?/\\\\]", "_");
        return name.length() > 31 ? name.substring(0, 31) : name;
    }

    /**
     * 空安全的字符串化（null → 空串）
     */
    private static String str(Object v)
    {
        return v == null ? "" : String.valueOf(v);
    }
}
