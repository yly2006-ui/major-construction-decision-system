package com.ruoyi.sztb.output.service.impl;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.fill.mapper.FillIndustryMapMapper;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.output.convert.OutThreeListItemConvert;
import com.ruoyi.sztb.output.domain.dto.OutThreeListItemUpdate;
import com.ruoyi.sztb.output.domain.entity.OutThreeList;
import com.ruoyi.sztb.output.domain.entity.OutThreeListItem;
import com.ruoyi.sztb.output.domain.vo.OutThreeListItemVo;
import com.ruoyi.sztb.output.domain.vo.OutThreeListVo;
import com.ruoyi.sztb.output.mapper.EvalSchoolYearMapper;
import com.ruoyi.sztb.output.mapper.OutThreeListItemMapper;
import com.ruoyi.sztb.output.mapper.OutThreeListMapper;
import com.ruoyi.sztb.output.service.IOutThreeListService;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IChartSheetReadService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 三张清单服务实现（模块 07）
 *
 * <p>生成规则：取该批次<b>审定已完成</b>（final_category 非空）的结论，按 list_type 归入
 * 重点强化 / 升级培育 / 限制撤销三张清单；同一批次重复生成直接报错、不覆盖。
 * 培育观察（incubating）不进任何清单；若整批全是培育观察，一张清单都出不来，
 * 此时<b>报业务错明确告知</b>，不静默返回空数组（否则教务处会误以为系统故障）。
 *
 * <p><b>清单锁定</b>：教务处点确定后清单锁定，其他角色不可再改。
 * 「解锁申请 → 二级审批」流程不开放，锁定即不可逆。
 *
 * @author yly
 */
@Service
@Slf4j
public class OutThreeListServiceImpl implements IOutThreeListService
{
    /** 清单状态：待审议 */
    private static final String STATUS_DRAFT = "draft";

    /** 清单状态：已锁定 */
    private static final String STATUS_LOCKED = "locked";

    /** 清单类型：重点强化 */
    private static final String TYPE_KEY_BUILD = "key_build";

    /** 清单类型：升级培育 */
    private static final String TYPE_UPGRADE = "upgrade";

    /** 清单类型：限制撤销 */
    private static final String TYPE_RESTRICT = "restrict";

    /** 结论类别：结构调整（→ 限制撤销清单） */
    private static final String CAT_RESTRUCTURE = "restructure";

    /** 结论类别：重点强化（→ 重点强化清单） */
    private static final String CAT_FOCUS = "focus";

    /** 结论类别：转型升级（→ 升级培育清单） */
    private static final String CAT_TRANSFORM = "transform";

    /** 结论类别：交叉融合（→ 升级培育清单） */
    private static final String CAT_CROSS = "cross";

    /** 结论类别：培育观察（不进入任何清单） */
    private static final String CAT_INCUBATING = "incubating";

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE = "out_three_list";

    /** 导出表头（顺序即列序，勿随意调换） */
    private static final String[] EXPORT_HEADERS = {
            "排序", "专业", "学院", "结论类别", "加权分", "入清单理由",
            "建设/升级方向", "拟支持措施", "处置方式与依据", "暂停招生年份" };

    /** 导出列宽（单位：字符数，乘以 256 后交给 POI） */
    private static final int[] EXPORT_WIDTHS = { 6, 22, 26, 12, 10, 48, 28, 36, 36, 14 };

    /** 清单类型中文（dict: eval_list_type） */
    private static final Map<String, String> LIST_TYPE_NAMES = Map.of(
            "key_build", "重点强化", "upgrade", "升级培育", "restrict", "限制撤销");

    /** 清单状态中文（dict: eval_list_status） */
    private static final Map<String, String> LIST_STATUS_NAMES = Map.of(
            "draft", "待党委会审议", "approved", "已审定", "locked", "已锁定", "unlocked", "已解锁");

    /** 五类结论中文（dict: eval_verdict_category） */
    private static final Map<String, String> CATEGORY_NAMES = Map.of(
            "focus", "重点强化", "transform", "转型升级", "cross", "交叉融合",
            "incubating", "培育观察", "restructure", "结构调整");

    @Autowired
    private OutThreeListMapper listMapper;

    @Autowired
    private EvalSchoolYearMapper schoolYearMapper;

    @Autowired
    private OutThreeListItemMapper itemMapper;

    @Autowired
    private EvalVerdictMapper evalVerdictMapper;

    /** A 线册子：只读，按批次+专业找产业图，用于生成建设方向初稿 */
    @Autowired
    private EvalSubmissionMapper submissionMapper;

    /** A 线产业图：只读，取专业挂接的产业链 */
    @Autowired
    private FillIndustryMapMapper industryMapMapper;

    /** 产业链库：只读，取链名 */
    @Autowired
    private DimIndustryChainMapper industryChainMapper;

    /** 表格填报只读读取（2026-11-01 新填报模式；老表为空时方向初稿兜底） */
    @Autowired
    private IChartSheetReadService chartSheetReadService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    /** 条目实体 → 响应（导出复用同一转换，保证导出列与页面字段口径一致） */
    @Autowired
    private OutThreeListItemConvert outThreeListItemConvert;

    @Override
    public List<OutThreeList> selectList(OutThreeList query)
    {
        OutThreeList c = query == null ? new OutThreeList() : query;
        // 列表按生成时间倒序：最近生成的清单排在最前，教务处打开页面第一眼就是最新一批。
        // 同一批次的几张清单 generated_at 完全相同（生成时共用一个 now），此时再用 listId 升序兜底，
        // 让同批的「重点强化 → 升级培育 → 限制撤销」保持生成顺序，而不是被倒过来打散。
        return listMapper.selectList(Wrappers.<OutThreeList>lambdaQuery()
                .eq(c.getBatchId() != null, OutThreeList::getBatchId, c.getBatchId())
                .eq(c.getYearId() != null, OutThreeList::getYearId, c.getYearId())
                .eq(StringUtils.isNotEmpty(c.getListType()), OutThreeList::getListType, c.getListType())
                .eq(StringUtils.isNotEmpty(c.getListStatus()), OutThreeList::getListStatus, c.getListStatus())
                // 倒序：最新生成的清单排在最前。原来只按 list_type 升序，同类型内部无二级排序，
                // 分页时行序不稳定（MySQL 不保证未排序行的返回顺序），翻页可能出现重复/漏行。
                .orderByDesc(OutThreeList::getGeneratedAt)
                .orderByDesc(OutThreeList::getListId));
    }

    @Override
    public OutThreeList selectById(Long listId)
    {
        return listId == null ? null : listMapper.selectById(listId);
    }

    @Override
    public Map<String, Object> selectDetail(Long listId)
    {
        OutThreeList list = selectById(listId);
        if (list == null)
        {
            throw new ServiceException("清单不存在");
        }
        List<OutThreeListItem> items = itemMapper.selectList(Wrappers.<OutThreeListItem>lambdaQuery()
                .eq(OutThreeListItem::getListId, listId)
                .orderByAsc(OutThreeListItem::getRankNo));
        // 旧数据的入清单理由里带 focus / transform 编码，详情与导出统一换成中文再出
        for (OutThreeListItem item : items)
        {
            item.setReason(localizeCategory(item.getReason()));
        }
        List<Map<String, Object>> missingFields = collectMissingFields(list, items);
        Map<String, Object> detail = new HashMap<String, Object>();
        detail.put("list", list);
        detail.put("items", items);
        // 前端据此在详情页提示「还有几项没填」，不必等点击锁定才报错
        detail.put("missingFields", missingFields);
        detail.put("canLock", !STATUS_LOCKED.equals(list.getListStatus()) && missingFields.isEmpty());
        return detail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<OutThreeList> generate(Long batchId)
    {
        if (batchId == null)
        {
            throw new ServiceException("批次ID不能为空");
        }
        // 已生成过就不重复生成（不覆盖已锁定清单）
        Long exists = listMapper.selectCount(Wrappers.<OutThreeList>lambdaQuery()
                .eq(OutThreeList::getBatchId, batchId));
        if (exists != null && exists > 0)
        {
            throw new ServiceException("该批次已生成过三张清单，不可重复生成（不支持解锁重做）");
        }
        // 取审定完成（final_category 非空）的结论
        List<EvalVerdict> verdicts = evalVerdictMapper.selectList(Wrappers.<EvalVerdict>lambdaQuery()
                .eq(EvalVerdict::getBatchId, batchId)
                .isNotNull(EvalVerdict::getFinalCategory));
        if (verdicts == null || verdicts.isEmpty())
        {
            throw new ServiceException("该批次还没有审定完成的结论，无法生成清单");
        }

        // 生成时先算好各专业的建设方向初稿：取本批次册子挂接的产业链名称，
        // 人工后续可在锁定前修改；没有挂接产业链的专业留空，由教务处补录。
        Map<Long, String> directionDrafts = buildDirectionDrafts(batchId, verdicts);

        String[] types = { TYPE_KEY_BUILD, TYPE_UPGRADE, TYPE_RESTRICT };
        List<OutThreeList> created = new ArrayList<OutThreeList>();
        Date now = DateUtils.getNowDate();
        String version = "v" + DateUtils.dateTimeNow("yyyyMMdd");
        for (String type : types)
        {
            List<EvalVerdict> members = new ArrayList<EvalVerdict>();
            for (EvalVerdict v : verdicts)
            {
                if (type.equals(resolveListType(v)))
                {
                    members.add(v);
                }
            }
            if (members.isEmpty())
            {
                continue;
            }
            OutThreeList list = new OutThreeList();
            list.setBatchId(batchId);
            list.setYearId(members.get(0).getYearId());
            list.setListType(type);
            list.setListVersion(version);
            list.setListStatus(STATUS_DRAFT);
            list.setItemCount(members.size());
            // 水印要印"2026-2027 学年…"：必须取学年编码，直接拼 yearId 会印成"1学年…"
            String yearCode = schoolYearMapper.selectYearCode(members.get(0).getYearId());
            list.setWatermarkText(StringUtils.isEmpty(yearCode)
                    ? "专业建设评审·报送版·内部"
                    : yearCode + " 学年专业建设评审·报送版·内部");
            list.setGeneratedAt(now);
            listMapper.insert(list);

            // 条目按加权分降序排名
            members.sort(java.util.Comparator.comparing(
                    (EvalVerdict v) -> v.getWeightedScore() == null ? BigDecimal.ZERO : v.getWeightedScore())
                    .reversed());
            int rank = 1;
            for (EvalVerdict v : members)
            {
                OutThreeListItem item = new OutThreeListItem();
                item.setListId(list.getListId());
                item.setMajorId(v.getMajorId());
                item.setCollegeId(v.getCollegeId());
                item.setCategory(v.getFinalCategory());
                item.setScore(v.getWeightedScore());
                item.setRankNo(rank++);
                item.setReason(localizeCategory(v.getSysSuggestReason()));
                // 方向只对重点强化/升级培育清单有意义；限制撤销清单不展示方向
                if (!TYPE_RESTRICT.equals(type))
                {
                    item.setDirection(directionDrafts.get(v.getMajorId()));
                }
                // 拟支持措施按结论类别自动带出政策文案，锁定前可改
                item.setSupportMeasure(resourcePolicyText(v.getFinalCategory()));
                // 处置方式必须由教务处在锁定前选择，暂停年份等处置方式确定后再联动生成
                itemMapper.insert(item);
            }
            created.add(list);
            bizAuditService.recordChange(SztbAuditModule.LIST, SztbAuditAction.LIST_GENERATE, BIZ_TYPE,
                    list.getListId(), type + "/" + members.size() + "条", null, list, false);
        }
        // 培育观察不进清单：统计被跳过的条数，避免静默丢数据
        int skipped = 0;
        for (EvalVerdict v : verdicts)
        {
            if (resolveListType(v) == null)
            {
                skipped++;
            }
        }
        // 整批全是培育观察 → 一张清单都没有：必须报业务错而不是返回空数组，
        // 否则教务处点了「生成」看到空结果，会把「无东西可生成」误判成系统故障
        if (created.isEmpty())
        {
            throw new ServiceException("该批次所有审定结论均为「培育观察」（按口径不进任何清单），无清单可生成；"
                    + "培育观察专业共 " + skipped + " 个，请直接推进批次阶段");
        }
        log.info("三张清单已生成：batchId={}, 共 {} 张, 跳过 {} 条（培育观察不进清单）",
                batchId, created.size(), skipped);
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateItem(Long listId, Long itemId, OutThreeListItemUpdate update)
    {
        OutThreeList list = selectById(listId);
        if (list == null)
        {
            throw new ServiceException("清单不存在");
        }
        if (STATUS_LOCKED.equals(list.getListStatus()))
        {
            throw new ServiceException("清单已锁定，条目不可修改");
        }
        OutThreeListItem before = itemMapper.selectById(itemId);
        if (before == null || !listId.equals(before.getListId()))
        {
            throw new ServiceException("清单条目不存在或不属于该清单");
        }
        OutThreeListItem change = new OutThreeListItem();
        change.setItemId(itemId);
        change.setReason(update.getReason());
        change.setDirection(update.getDirection());
        change.setSupportMeasure(update.getSupportMeasure());
        change.setDisposalType(update.getDisposalType());
        change.setPauseEnrollYear(resolvePauseEnrollYear(list, before, update));
        int rows = itemMapper.updateById(change);
        bizAuditService.recordChange(SztbAuditModule.LIST, SztbAuditAction.LIST_ITEM_UPDATE, BIZ_TYPE, listId,
                "itemId=" + itemId, before, itemMapper.selectById(itemId), false);
        log.info("清单条目已补录：listId={}, itemId={}", listId, itemId);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int lock(Long listId)
    {
        OutThreeList list = selectById(listId);
        if (list == null)
        {
            throw new ServiceException("清单不存在");
        }
        if (STATUS_LOCKED.equals(list.getListStatus()))
        {
            throw new ServiceException("清单已锁定，请勿重复锁定");
        }
        // 锁定即定稿：锁定后 1.0 没有解锁入口，必须先保证报送字段齐全
        List<OutThreeListItem> items = itemMapper.selectList(Wrappers.<OutThreeListItem>lambdaQuery()
                .eq(OutThreeListItem::getListId, listId)
                .orderByAsc(OutThreeListItem::getRankNo));
        List<Map<String, Object>> missingFields = collectMissingFields(list, items);
        if (!missingFields.isEmpty())
        {
            throw new ServiceException("清单还有 " + missingFields.size()
                    + " 项必填内容未填写（" + summarizeMissingFields(missingFields) + "），请补录后再锁定");
        }
        // 并发幂等：条件锁定（预期「未锁定」），抢不到说明已被他人处理。
        // 状态 / 锁定人 / 锁定时间在同一条 UPDATE 里写入，不会出现两个锁定人的并发双写。
        int rows = listMapper.lockIfUnlocked(listId, SecurityUtils.getUserId(), DateUtils.getNowDate());
        if (rows == 0)
        {
            throw new ServiceException("清单状态已变更（可能已被他人锁定或退回重做），请刷新后重试");
        }
        bizAuditService.recordChange(SztbAuditModule.LIST, SztbAuditAction.LIST_LOCK, BIZ_TYPE, listId,
                list.getListType() + "/" + list.getListVersion(), list, listMapper.selectById(listId), false);
        log.info("清单已锁定：listId={}, type={}", listId, list.getListType());
        return rows;
    }
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markExported(Long listId, Long fileId)
    {
        OutThreeList list = selectById(listId);
        if (list == null)
        {
            throw new ServiceException("清单不存在");
        }
        OutThreeList update = new OutThreeList();
        update.setListId(listId);
        update.setExportFileId(fileId);
        int rows = listMapper.updateById(update);
        bizAuditService.recordChange(SztbAuditModule.LIST, SztbAuditAction.LIST_EXPORT, BIZ_TYPE, listId,
                "fileId=" + fileId, list, listMapper.selectById(listId), false);
        return rows;
    }

    // 即便是只读导出也必须开启事务：审计 recordChange 的传播级别是 Propagation.MANDATORY，
    // 脱离事务调用会抛 "No existing transaction found..."，接口直接 500
    @Override
    @Transactional(rollbackFor = Exception.class)
    public byte[] exportExcel(Long listId)
    {
        OutThreeList list = selectById(listId);
        if (list == null)
        {
            throw new ServiceException("清单不存在");
        }
        List<OutThreeListItem> items = itemMapper.selectList(Wrappers.<OutThreeListItem>lambdaQuery()
                .eq(OutThreeListItem::getListId, listId)
                .orderByAsc(OutThreeListItem::getRankNo));
        // 复用页面的转换与取名逻辑：导出的列与页面看到的字段保持一致口径
        List<OutThreeListItemVo> rows = outThreeListItemConvert.toVoList(items);
        fillItemDisplayNames(rows);

        String listName = nameOf(LIST_TYPE_NAMES, list.getListType());
        String version = StringUtils.isEmpty(list.getListVersion()) ? "未锁定" : list.getListVersion();
        String watermark = StringUtils.isEmpty(list.getWatermarkText())
                ? listName + "·未标水印" : list.getWatermarkText();
        String status = nameOf(LIST_STATUS_NAMES, list.getListStatus());
        String batchName = batchNameOf(list.getBatchId());
        String lockedByName = userNameOf(list.getLockedBy());

        try (XSSFWorkbook wb = new XSSFWorkbook())
        {
            Sheet sheet = wb.createSheet(listName);
            // 页眉水印：打印时每页顶部可见，体现「报送版本带水印」
            sheet.getHeader().setCenter(watermark);
            sheet.getFooter().setCenter("第 &P 页 / 共 &N 页");

            ExportStyles styles = new ExportStyles(wb);
            int lastCol = EXPORT_HEADERS.length - 1;
            int r = 0;

            Row titleRow = sheet.createRow(r++);
            titleRow.setHeightInPoints(30);
            mergedCell(sheet, titleRow, 0, lastCol, listName + "清单（" + nvl(batchName) + "）", styles.title);

            // 报送信息行：版本号体现「报送版本带版本号」的要求
            Row infoRow = sheet.createRow(r++);
            infoRow.setHeightInPoints(22);
            mergedCell(sheet, infoRow, 0, lastCol,
                    "版本号：" + version + "　|　状态：" + nvl(status)
                            + "　|　生成时间：" + fmt(list.getGeneratedAt())
                            + "　|　锁定时间：" + fmt(list.getLockedAt())
                            + "　|　锁定人：" + nvl(lockedByName),
                    styles.info);

            // 水印行：页眉只在打印时显示，屏幕上也要看得见
            Row markRow = sheet.createRow(r++);
            markRow.setHeightInPoints(22);
            mergedCell(sheet, markRow, 0, lastCol, "水印：" + watermark, styles.watermark);

            Row headRow = sheet.createRow(r++);
            headRow.setHeightInPoints(24);
            for (int c = 0; c <= lastCol; c++)
            {
                Cell cell = headRow.createCell(c);
                cell.setCellValue(EXPORT_HEADERS[c]);
                cell.setCellStyle(styles.head);
            }

            for (OutThreeListItemVo item : rows)
            {
                Row row = sheet.createRow(r++);
                int c = 0;
                textCell(row, c++, nvl(item.getRankNo()), styles.text);
                textCell(row, c++, nvl(item.getMajorName()), styles.text);
                textCell(row, c++, nvl(item.getCollegeName()), styles.text);
                textCell(row, c++, nvl(nameOf(CATEGORY_NAMES, item.getCategory())), styles.text);
                numberCell(row, c++, item.getScore(), styles.number);
                textCell(row, c++, nvl(localizeCategory(item.getReason())), styles.wrap);
                textCell(row, c++, nvl(item.getDirection()), styles.wrap);
                textCell(row, c++, nvl(item.getSupportMeasure()), styles.wrap);
                textCell(row, c++, nvl(item.getDisposalType()), styles.wrap);
                textCell(row, c++, nvl(item.getPauseEnrollYear()), styles.text);
            }

            for (int c = 0; c <= lastCol; c++)
            {
                sheet.setColumnWidth(c, EXPORT_WIDTHS[c] * 256);
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            wb.write(out);

            // 留痕：谁在何时导出了哪个版本（导出不改数据，before/after 传同一对象）
            bizAuditService.recordChange(SztbAuditModule.LIST, SztbAuditAction.LIST_EXPORT, BIZ_TYPE, listId,
                    list.getListType() + "/" + version, list, list, false);
            log.info("清单 Excel 已导出：listId={}, type={}, version={}, 条目 {} 条",
                    listId, list.getListType(), version, rows.size());
            return out.toByteArray();
        }
        catch (IOException e)
        {
            log.error("清单 Excel 导出失败：listId={}", listId, e);
            throw new ServiceException("导出 Excel 失败：" + e.getMessage());
        }
    }

    /**
     * 取批次名（查不到返回 null，不抛错——导出不该因为一个展示名失败）
     *
     * @param batchId 批次ID
     * @return 批次名，或 null
     */
    private String batchNameOf(Long batchId)
    {
        return batchId == null ? null : orgNameService.batchNames(List.of(batchId)).get(batchId);
    }

    /**
     * 取用户姓名
     *
     * @param userId 用户ID
     * @return 姓名，或 null
     */
    private String userNameOf(Long userId)
    {
        return userId == null ? null : orgNameService.userNames(List.of(userId)).get(userId);
    }

    /**
     * 字典值转中文；未命中时**原样返回字典值**（不丢信息，比显示空白强）
     *
     * @param dict 字典映射
     * @param code 字典值
     * @return 中文名，或原值，或 null
     */
    private String nameOf(Map<String, String> dict, String code)
    {
        return StringUtils.isEmpty(code) ? null : dict.getOrDefault(code, code);
    }

    /**
     * 把判定依据里遗留的结论类别编码换成中文
     *
     * <p>模块 06 早期生成 {@code eval_verdict.sys_suggest_reason} 时写入的是
     * {@code 「transform」} 这类英文编码，清单条目原样复制、导出后报送件里就会出现英文。
     * 这里只替换「编码」这种带引号的写法，避免误改正文里恰好出现的同名单词。
     *
     * @param text 判定依据 / 入清单理由
     * @return 中文文本；null 原样返回
     */
    private String localizeCategory(String text)
    {
        if (StringUtils.isEmpty(text))
        {
            return text;
        }
        String result = text;
        for (Map.Entry<String, String> entry : CATEGORY_NAMES.entrySet())
        {
            result = result.replace("「" + entry.getKey() + "」", "「" + entry.getValue() + "」");
        }
        return result;
    }

    /**
     * 生成建设/升级方向初稿
     *
     * <p>数据来源是本批次册子挂接的产业链：专业在 A 线产业图里挂了哪些链，
     * 就写成「面向 A、B 产业链，重点强化建设」。只做初稿，锁定前允许教务处修改；
     * 没有挂接产业链的专业留空，交给人工补录，不编造方向。
     *
     * @param batchId  批次ID
     * @param verdicts 本批次审定结论
     * @return 专业ID → 方向初稿
     */
    private Map<Long, String> buildDirectionDrafts(Long batchId, List<EvalVerdict> verdicts)
    {
        Map<Long, String> drafts = new HashMap<Long, String>();
        Set<Long> majorIds = new HashSet<Long>();
        for (EvalVerdict verdict : verdicts)
        {
            if (verdict.getMajorId() != null)
            {
                majorIds.add(verdict.getMajorId());
            }
        }
        if (majorIds.isEmpty())
        {
            return drafts;
        }
        // 一个专业在一个批次只有一份册子；按批次+专业批量取，避免逐条查询
        // 用列名而不是 lambda：跨线只读查询不依赖实体元数据，单元测试也不需要初始化 MyBatis 上下文
        List<EvalSubmission> submissions = submissionMapper.selectList(Wrappers.<EvalSubmission>query()
                .eq("batch_id", batchId)
                .in("major_id", majorIds));
        if (submissions == null || submissions.isEmpty())
        {
            return drafts;
        }
        Map<Long, Long> majorBySubmission = new HashMap<Long, Long>();
        Set<Long> submissionIds = new HashSet<Long>();
        for (EvalSubmission submission : submissions)
        {
            if (submission.getSubmissionId() == null)
            {
                continue;
            }
            majorBySubmission.put(submission.getSubmissionId(), submission.getMajorId());
            submissionIds.add(submission.getSubmissionId());
        }
        if (submissionIds.isEmpty())
        {
            return drafts;
        }
        List<FillIndustryMap> industryMaps = industryMapMapper.selectList(Wrappers.<FillIndustryMap>query()
                .in("submission_id", submissionIds)
                .orderByAsc("seq_no"));
        if (industryMaps == null)
        {
            industryMaps = new ArrayList<FillIndustryMap>();
        }
        Set<Long> chainIds = new HashSet<Long>();
        for (FillIndustryMap industryMap : industryMaps)
        {
            if (industryMap.getChainId() != null)
            {
                chainIds.add(industryMap.getChainId());
            }
        }
        Map<Long, String> chainNames = new HashMap<Long, String>();
        if (!chainIds.isEmpty())
        {
            List<DimIndustryChain> chains = industryChainMapper.selectList(Wrappers.<DimIndustryChain>query()
                    .in("chain_id", chainIds)
                    .eq("del_flag", "0"));
            if (chains != null)
            {
                for (DimIndustryChain chain : chains)
                {
                    chainNames.put(chain.getChainId(), chain.getChainName());
                }
            }
        }
        Map<Long, List<String>> chainNamesByMajor = new HashMap<Long, List<String>>();
        for (FillIndustryMap industryMap : industryMaps)
        {
            Long majorId = majorBySubmission.get(industryMap.getSubmissionId());
            String chainName = chainNames.get(industryMap.getChainId());
            if (majorId == null || StringUtils.isEmpty(chainName))
            {
                continue;
            }
            List<String> names = chainNamesByMajor.computeIfAbsent(majorId, key -> new ArrayList<String>());
            if (!names.contains(chainName))
            {
                names.add(chainName);
            }
        }
        // 表格填报模式兜底（2026-11-01）：新表 fill_chart_sheet 不写 fill_industry_map，
        // 老表为空时上面的链名一个也取不到，方向初稿会整列为空。这里从产业表的「产业链」列补。
        for (Map.Entry<Long, Long> entry : majorBySubmission.entrySet())
        {
            Long majorId = entry.getValue();
            if (majorId == null)
            {
                continue;
            }
            List<String> names = chainNamesByMajor.computeIfAbsent(majorId, key -> new ArrayList<String>());
            for (String chainName : chartSheetReadService.industryChainNames(entry.getKey()))
            {
                if (StringUtils.isNotEmpty(chainName) && !names.contains(chainName))
                {
                    names.add(chainName);
                }
            }
        }
        for (EvalVerdict verdict : verdicts)
        {
            String direction = buildDirection(verdict.getFinalCategory(), chainNamesByMajor.get(verdict.getMajorId()));
            if (direction != null)
            {
                drafts.put(verdict.getMajorId(), direction);
            }
        }
        return drafts;
    }

    /**
     * 把产业链名称拼成方向初稿；超过 3 条时只列前 3 条并用「等」收尾，避免单元格过长
     *
     * @param category   结论类别
     * @param chainNames 该专业挂接的产业链名称
     * @return 方向初稿，没有产业链时返回 null
     */
    private String buildDirection(String category, List<String> chainNames)
    {
        if (chainNames == null || chainNames.isEmpty())
        {
            return null;
        }
        StringBuilder chainText = new StringBuilder();
        int count = 0;
        for (String chainName : chainNames)
        {
            if (count == 3)
            {
                chainText.append("等");
                break;
            }
            if (count > 0)
            {
                chainText.append("、");
            }
            chainText.append(chainName.endsWith("产业链") ? chainName : chainName + "产业链");
            count++;
        }
        if (count == 0)
        {
            return null;
        }
        String suffix = CAT_FOCUS.equals(category) ? "重点强化建设"
                : (CAT_CROSS.equals(category) ? "交叉融合"
                        : (CAT_TRANSFORM.equals(category) ? "转型升级" : "建设"));
        return "面向" + chainText + "，" + suffix;
    }

    /**
     * 按结论类别给拟支持措施初稿（与决策单的资源政策文案保持一致）
     *
     * @param category 结论类别
     * @return 政策文案
     */
    private String resourcePolicyText(String category)
    {
        if (CAT_FOCUS.equals(category))
        {
            return "重点强化型：生均资源系数上浮，优先支持";
        }
        if (CAT_RESTRUCTURE.equals(category))
        {
            return "结构调整型：控制招生规模，资源随规模同步调整";
        }
        if (CAT_CROSS.equals(category))
        {
            return "交叉融合型：鼓励跨专业共享课程与师资";
        }
        return "常规支持";
    }

    /**
     * 处置方式与暂停年份联动
     *
     * <p>处置方式必须人工选：系统无法判断一个专业该限制招生、暂停招生还是撤销。
     * 选了「暂停招生」且年份为空时，按清单学年自动带出下一学年（2026-2027 → 2027）；
     * 选了撤销/限制招生时清空年份，避免留下旧值。
     *
     * @param list   清单
     * @param before 修改前条目
     * @param update 修改入参
     * @return 写入数据库的暂停年份；null 表示不修改该字段
     */
    private String resolvePauseEnrollYear(OutThreeList list, OutThreeListItem before, OutThreeListItemUpdate update)
    {
        if (update.getDisposalType() == null)
        {
            return update.getPauseEnrollYear();
        }
        String disposal = update.getDisposalType().trim();
        if (disposal.contains("暂停招生"))
        {
            if (StringUtils.isNotEmpty(update.getPauseEnrollYear()))
            {
                return update.getPauseEnrollYear();
            }
            if (StringUtils.isNotEmpty(before.getPauseEnrollYear()))
            {
                return before.getPauseEnrollYear();
            }
            return nextAcademicYear(list.getYearId());
        }
        // 撤销 / 限制招生不需要暂停年份；空串用于显式清空已有旧值
        return "";
    }

    /**
     * 清单学年 → 暂停招生年份：取学年编码的后一年（2026-2027 → 2027）
     *
     * @param yearId 学年ID
     * @return 年份，无法解析时返回 null（交给人工补录）
     */
    private String nextAcademicYear(Long yearId)
    {
        String yearCode = yearId == null ? null : schoolYearMapper.selectYearCode(yearId);
        if (StringUtils.isEmpty(yearCode))
        {
            return null;
        }
        String code = yearCode.trim();
        try
        {
            int dash = code.indexOf('-');
            if (dash >= 0 && code.length() >= dash + 5)
            {
                return String.valueOf(Integer.parseInt(code.substring(dash + 1, dash + 5)));
            }
            if (code.length() >= 4)
            {
                return String.valueOf(Integer.parseInt(code.substring(0, 4)) + 1);
            }
        }
        catch (NumberFormatException e)
        {
            log.warn("学年编码无法解析，暂停年份留空：{}", yearCode);
        }
        return null;
    }

    /**
     * 收集必填但为空的字段（详情页提示 + 锁定校验共用同一口径）
     *
     * @param list  清单
     * @param items 清单条目
     * @return 缺项列表，每项含 itemId / majorId / field / label
     */
    private List<Map<String, Object>> collectMissingFields(OutThreeList list, List<OutThreeListItem> items)
    {
        List<Map<String, Object>> missing = new ArrayList<Map<String, Object>>();
        if (list == null || items == null)
        {
            return missing;
        }
        String type = list.getListType();
        for (OutThreeListItem item : items)
        {
            if (TYPE_KEY_BUILD.equals(type))
            {
                addMissingField(missing, item, "direction", "建设/升级方向", item.getDirection());
                addMissingField(missing, item, "supportMeasure", "拟支持措施", item.getSupportMeasure());
            }
            else if (TYPE_UPGRADE.equals(type))
            {
                addMissingField(missing, item, "direction", "建设/升级方向", item.getDirection());
            }
            else if (TYPE_RESTRICT.equals(type))
            {
                addMissingField(missing, item, "disposalType", "处置方式与依据", item.getDisposalType());
                if (StringUtils.isNotEmpty(item.getDisposalType())
                        && item.getDisposalType().contains("暂停招生"))
                {
                    addMissingField(missing, item, "pauseEnrollYear", "暂停招生年份", item.getPauseEnrollYear());
                }
            }
        }
        return missing;
    }

    /**
     * 追加一条缺项
     */
    private void addMissingField(List<Map<String, Object>> missing, OutThreeListItem item,
            String field, String label, String value)
    {
        if (StringUtils.isNotEmpty(value))
        {
            return;
        }
        Map<String, Object> entry = new LinkedHashMap<String, Object>();
        entry.put("itemId", item.getItemId());
        entry.put("majorId", item.getMajorId());
        entry.put("field", field);
        entry.put("label", label);
        missing.add(entry);
    }

    /**
     * 把缺项按字段汇总成“建设/升级方向 2 项、拟支持措施 1 项”，用于锁定报错
     */
    private String summarizeMissingFields(List<Map<String, Object>> missing)
    {
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        for (Map<String, Object> entry : missing)
        {
            String label = (String) entry.get("label");
            counts.merge(label, 1, Integer::sum);
        }
        StringBuilder summary = new StringBuilder();
        for (Map.Entry<String, Integer> entry : counts.entrySet())
        {
            if (summary.length() > 0)
            {
                summary.append("、");
            }
            summary.append(entry.getKey()).append(" ").append(entry.getValue()).append(" 项");
        }
        return summary.toString();
    }

    /**
     * null 安全转字符串（导出单元格用，避免出现字面量 "null"）
     *
     * @param value 任意值
     * @return 字符串，null 转空串
     */
    private String nvl(Object value)
    {
        return value == null ? "" : value.toString();
    }

    /**
     * 时间格式化
     *
     * @param date 时间
     * @return 格式化结果，null 转空串
     */
    private String fmt(Date date)
    {
        return date == null ? "" : DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD_HH_MM_SS, date);
    }

    /**
     * 写一行合并单元格（跨列）
     *
     * @param sheet    工作表
     * @param row      行
     * @param firstCol 起始列
     * @param lastCol  结束列
     * @param value    值
     * @param style    样式
     */
    private void mergedCell(Sheet sheet, Row row, int firstCol, int lastCol, String value, CellStyle style)
    {
        Cell cell = row.createCell(firstCol);
        cell.setCellValue(value);
        cell.setCellStyle(style);
        for (int c = firstCol + 1; c <= lastCol; c++)
        {
            row.createCell(c).setCellStyle(style);
        }
        if (lastCol > firstCol)
        {
            sheet.addMergedRegion(new CellRangeAddress(row.getRowNum(), row.getRowNum(), firstCol, lastCol));
        }
    }

    /**
     * 写文本单元格
     *
     * @param row   行
     * @param col   列
     * @param value 值
     * @param style 样式
     */
    private void textCell(Row row, int col, String value, CellStyle style)
    {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    /**
     * 写数字单元格（**值为 null 时留空**，不写 0——加权分缺失与 0 分是两回事）
     *
     * @param row   行
     * @param col   列
     * @param value 值
     * @param style 样式
     */
    private void numberCell(Row row, int col, BigDecimal value, CellStyle style)
    {
        Cell cell = row.createCell(col);
        if (value != null)
        {
            cell.setCellValue(value.doubleValue());
        }
        cell.setCellStyle(style);
    }

    /**
     * 导出样式集合
     *
     * <p>⚠️ POI 的 {@link CellStyle} **绑定在具体 Workbook 上、不能跨 Workbook 复用**，
     * 所以每次导出都新建一套——不要把它抽成 static 常量。
     */
    private static class ExportStyles
    {
        final CellStyle title;
        final CellStyle info;
        final CellStyle watermark;
        final CellStyle head;
        final CellStyle text;
        final CellStyle wrap;
        final CellStyle number;

        ExportStyles(XSSFWorkbook wb)
        {
            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 16);

            Font headFont = wb.createFont();
            headFont.setBold(true);
            headFont.setFontHeightInPoints((short) 11);

            Font normalFont = wb.createFont();
            normalFont.setFontHeightInPoints((short) 10);

            Font markFont = wb.createFont();
            markFont.setFontHeightInPoints((short) 10);
            markFont.setItalic(true);
            markFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());

            title = base(wb, titleFont, HorizontalAlignment.CENTER, false);
            info = base(wb, normalFont, HorizontalAlignment.LEFT, false);
            watermark = base(wb, markFont, HorizontalAlignment.LEFT, false);
            text = base(wb, normalFont, HorizontalAlignment.LEFT, true);
            wrap = base(wb, normalFont, HorizontalAlignment.LEFT, true);
            wrap.setWrapText(true);
            number = base(wb, normalFont, HorizontalAlignment.RIGHT, true);

            head = base(wb, headFont, HorizontalAlignment.CENTER, true);
            head.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            head.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        }

        /**
         * 统一样式底：指定字体与水平对齐，可选细边框
         *
         * @param wb     workbook
         * @param font   字体
         * @param align  水平对齐
         * @param border 是否加细边框
         * @return 样式
         */
        private static CellStyle base(XSSFWorkbook wb, Font font, HorizontalAlignment align, boolean border)
        {
            CellStyle style = wb.createCellStyle();
            style.setFont(font);
            style.setAlignment(align);
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            if (border)
            {
                style.setBorderTop(BorderStyle.THIN);
                style.setBorderBottom(BorderStyle.THIN);
                style.setBorderLeft(BorderStyle.THIN);
                style.setBorderRight(BorderStyle.THIN);
            }
            return style;
        }
    }

    @Override
    public void fillListDisplayNames(List<OutThreeListVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> batchIds = new HashSet<>();
        Set<Long> yearIds = new HashSet<>();
        Set<Long> lockedByIds = new HashSet<>();
        for (OutThreeListVo row : rows)
        {
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
            if (row.getYearId() != null)
            {
                yearIds.add(row.getYearId());
            }
            if (row.getLockedBy() != null)
            {
                lockedByIds.add(row.getLockedBy());
            }
        }
        // 三次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> yearNames = orgNameService.yearNames(yearIds);
        // 锁定人是裸用户ID，前端无法显示——按 ID 批量取姓名（名称回填统一走 OrgNameService）
        Map<Long, String> lockedByNames = orgNameService.userNames(lockedByIds);
        for (OutThreeListVo row : rows)
        {
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setYearName(yearNames.get(row.getYearId()));
            row.setLockedByName(lockedByNames.get(row.getLockedBy()));
        }
    }

    @Override
    public void fillItemDisplayNames(List<OutThreeListItemVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> majorIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        for (OutThreeListItemVo row : rows)
        {
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
            if (row.getCollegeId() != null)
            {
                collegeIds.add(row.getCollegeId());
            }
        }
        // 两次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> collegeNames = orgNameService.collegeNames(collegeIds);
        for (OutThreeListItemVo row : rows)
        {
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setCollegeName(collegeNames.get(row.getCollegeId()));
        }
    }

    /**
     * 结论 → 三张清单类型
     *
     * <p>优先用审定记录里已映射的 list_type；没映射时按类别兜底：
     * 重点强化 → key_build，结构调整 → restrict，转型升级/交叉融合 → upgrade；
     * <b>培育观察（incubating）不进任何清单</b>，返回 {@code null}。
     *
     * <p>⚠️ 这里的兜底必须与模块 06 的 {@code EvalVerdictServiceImpl.listTypeOf} 保持一致：
     * 06 对 incubating 返回 null，若此处兜底落到「其余 → upgrade」，
     * 培育观察的专业会被塞进「升级培育清单」。
     *
     * @param verdict 审定记录
     * @return 清单类型；培育观察返回 null，表示不进清单
     */
    private String resolveListType(EvalVerdict verdict)
    {
        if (StringUtils.isNotEmpty(verdict.getListType()))
        {
            return verdict.getListType();
        }
        String category = verdict.getFinalCategory();
        if (CAT_FOCUS.equals(category))
        {
            return TYPE_KEY_BUILD;
        }
        if (CAT_RESTRUCTURE.equals(category))
        {
            return TYPE_RESTRICT;
        }
        if (CAT_INCUBATING.equals(category))
        {
            // 培育观察不进清单（与模块 06 listTypeOf 口径一致，勿并入 upgrade 兜底）
            return null;
        }
        return TYPE_UPGRADE;
    }
}
