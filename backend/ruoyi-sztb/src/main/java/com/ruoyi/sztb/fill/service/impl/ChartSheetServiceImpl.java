package com.ruoyi.sztb.fill.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.create.ChartSheetSaveDto;
import com.ruoyi.sztb.fill.domain.entity.FillChartSheet;
import com.ruoyi.sztb.fill.domain.vo.ChartSheetVo;
import com.ruoyi.sztb.fill.mapper.FillChartSheetMapper;
import com.ruoyi.sztb.fill.service.IChartSheetService;
import com.ruoyi.sztb.fill.service.ISubmissionService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 产业图 / 岗位图表格填报服务实现（模块 04 · 2026-11-01 甲方需求）
 *
 * <p><b>保存语义是「整表覆盖」，不是增量</b>。表格没有「行 id 落库」这一层，
 * 行的身份由 JSON 里的 {@code rowId} 自己携带（前端生成，后端只当字符串存）。
 * 因此这里没有差集、没有行级 merge——这与 {@code IndustryMapServiceImpl#syncSave}
 * 处理证据企业的方式相反：那边每家企业是独立的库行、有附件挂在行上，
 * 整表重建会丢附件；这边整张表就是一行，覆盖即全部。
 *
 * <p><b>三层保护</b>，顺序不能调换：
 * <ol>
 *   <li>{@code payload_hash} 相同 → 直接返回现有行，不写库、不推进 {@code version}
 *       ——避免「两个人同时打开、一个什么都没改点了保存」被误判成冲突；</li>
 *   <li>{@code version} 不一致 → 拒绝，提示刷新重试。用
 *       {@code where sheet_id=? and version=?} 的条件更新兜底，不是先查后写
 *       （先查后写在并发下有窗口，两个请求都能查到旧版本）；</li>
 *   <li>落库后重新查一次再拼 VO，不用内存里的对象——审计字段由
 *       {@code SztbMetaObjectHandler} 填，内存对象里没有。</li>
 * </ol>
 *
 * <p><b>只做结构校验，不做业务校验</b>：纪要原文「当前仅做 CRUD 不验证」。
 * 结构校验只针对「能不能解析成对象」「rows 是不是数组」——一行坏 JSON 存进去，
 * 前端整张表打不开，这比字段填错严重得多；而「企业够不够 3 家」属于业务口径，
 * 这一轮明确不做。
 *
 * @author ocy
 */
@Service
public class ChartSheetServiceImpl implements IChartSheetService
{
    private static final Logger log = LoggerFactory.getLogger(ChartSheetServiceImpl.class);

    /** 产业图 */
    public static final String TYPE_INDUSTRY = "industry";

    /** 岗位图 */
    public static final String TYPE_POST = "post";

    /** 合法的表格类型 */
    private static final Set<String> SHEET_TYPES = Set.of(TYPE_INDUSTRY, TYPE_POST);

    /** 内容上限（字符数）。longtext 能存 4GB，但一张教学用的产业图不该超过 2MB */
    private static final int PAYLOAD_MAX_CHARS = 2 * 1024 * 1024;

    /** 业务对象类型（审计日志用） */
    private static final String BIZ_TYPE_SHEET = "fill_chart_sheet";

    /** 动作名（审计日志用） */
    private static final String ACTION_SAVE = "保存";

    @Autowired
    private FillChartSheetMapper chartSheetMapper;

    @Autowired
    private ISubmissionService submissionService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private ObjectMapper objectMapper;

    /**
     * 打开表格（填报端）
     *
     * <p>先过行级可见守卫（{@code visibleError}），再按唯一键取行。
     * 未填过时返回空壳而不是 null：前端拿 {@code version=0} 就知道是首次保存。
     */
    @Override
    public ChartSheetVo get(Long submissionId, String sheetType)
    {
        String type = normalizeType(sheetType);
        String denied = submissionService.visibleError(submissionId);
        if (StringUtils.isNotEmpty(denied))
        {
            throw new ServiceException(denied);
        }
        FillChartSheet sheet = findOne(submissionId, type);
        return sheet == null ? emptyVo(submissionId, type) : toVo(sheet);
    }

    /**
     * 整表保存
     *
     * <p>校验全部前置（第一段只判不写），落库在第二段，任何一步失败整笔回滚——
     * 这是从 {@code createEvidenceBatch} 的教训里改过来的写法：
     * 边校验边写会在中途 {@code return R.fail} 时把已写的行留在库里。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<ChartSheetVo> save(ChartSheetSaveDto dto)
    {
        // ---------- 第一段：只校验，不写库 ----------
        if (dto == null || dto.getSubmissionId() == null)
        {
            return R.fail(ACTION_SAVE + "失败，册子ID不能为空");
        }
        String type = normalizeType(dto.getSheetType());
        if (!SHEET_TYPES.contains(type))
        {
            return R.fail(ACTION_SAVE + "失败，表格类型只能是 industry 或 post");
        }
        String err = submissionService.editableError(dto.getSubmissionId());
        if (StringUtils.isNotEmpty(err))
        {
            return R.fail(err);
        }

        String payload = dto.getPayloadJson() == null ? "" : dto.getPayloadJson().trim();
        if (payload.isEmpty())
        {
            return R.fail(ACTION_SAVE + "失败，表格内容不能为空");
        }
        if (payload.length() > PAYLOAD_MAX_CHARS)
        {
            return R.fail(ACTION_SAVE + "失败，表格内容过大（超过 2MB），请精简后再保存");
        }
        JsonNode root = parsePayload(payload);
        if (root == null)
        {
            return R.fail(ACTION_SAVE + "失败，表格内容不是合法的 JSON 对象");
        }
        JsonNode rows = root.get("rows");
        if (rows != null && !rows.isArray())
        {
            return R.fail(ACTION_SAVE + "失败，表格内容里的 rows 必须是数组");
        }
        int rowCount = rows == null ? 0 : rows.size();
        String hash = sha256Hex(payload);

        // ---------- 第二段：落库 ----------
        FillChartSheet existing = findOne(dto.getSubmissionId(), type);
        if (existing != null && Objects.equals(hash, existing.getPayloadHash()))
        {
            // 内容一字未改：短路返回，不写库、不推进版本号
            log.info("表格保存短路（内容未变）：sheetId={}, sheetType={}", existing.getSheetId(), type);
            return R.ok(toVo(existing));
        }

        Long sheetId;
        if (existing == null)
        {
            // 首次保存：不传版本号或传 0 都视为新增。库里若已有行说明并发抢先了，
            // 唯一键会兜住，让这一笔直接失败而不是覆盖。
            Integer submitVersion = dto.getVersion();
            if (submitVersion != null && submitVersion > 0)
            {
                return R.fail(ACTION_SAVE + "失败，该表尚无数据，请刷新后重试");
            }
            FillChartSheet entity = new FillChartSheet();
            entity.setSubmissionId(dto.getSubmissionId());
            entity.setSheetType(type);
            entity.setPayloadJson(payload);
            entity.setRowCount(rowCount);
            entity.setPayloadHash(hash);
            entity.setVersion(1);
            if (chartSheetMapper.insert(entity) <= 0)
            {
                throw new ServiceException(StringUtils.format("新增表格失败：submissionId={}, sheetType={}",
                        dto.getSubmissionId(), type));
            }
            sheetId = entity.getSheetId();
        }
        else
        {
            sheetId = existing.getSheetId();
            Integer expected = dto.getVersion();
            if (expected == null)
            {
                return R.fail(ACTION_SAVE + "失败，缺少版本号，请刷新后重试");
            }
            if (!expected.equals(existing.getVersion()))
            {
                return R.fail(ACTION_SAVE + "失败，数据已被他人修改，请刷新后重试");
            }
            FillChartSheet patch = new FillChartSheet();
            patch.setPayloadJson(payload);
            patch.setRowCount(rowCount);
            patch.setPayloadHash(hash);
            patch.setVersion(expected + 1);
            // 版本号放进 where 而不是只做「先查后写」：并发下两个请求都会查到旧版本，
            // 只有条件更新能让后到的那个拿到 0 行受影响。
            int affected = chartSheetMapper.update(patch, new LambdaUpdateWrapper<FillChartSheet>()
                    .eq(FillChartSheet::getSheetId, sheetId)
                    .eq(FillChartSheet::getVersion, expected));
            if (affected <= 0)
            {
                return R.fail(ACTION_SAVE + "失败，数据已被他人修改，请刷新后重试");
            }
        }

        FillChartSheet saved = chartSheetMapper.selectById(sheetId);
        if (saved == null)
        {
            throw new ServiceException(StringUtils.format("保存表格后回查失败：sheetId={}", sheetId));
        }

        // 审计只记「变了多少」，不记整份 JSON——payload 可能几百 KB，塞进日志表没意义
        Map<String, Object> before = existing == null ? null : summarize(existing);
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.CHART_SHEET_SAVE,
                BIZ_TYPE_SHEET, sheetId, type, before, summarize(saved), false);

        log.info("表格保存成功：sheetId={}, sheetType={}, rowCount={}, version={}",
                sheetId, type, saved.getRowCount(), saved.getVersion());
        return R.ok(toVo(saved));
    }

    /**
     * 只读查看（院长 / 校领导 / 专家）
     *
     * <p>与 {@link #get} 的唯一区别是<b>不过编辑守卫</b>：册子提交锁定后仍要能看，
     * 这正是「院长能审、专家能看到图」的前提。行级可见性照样校验。
     */
    @Override
    public ChartSheetVo view(Long submissionId, String sheetType)
    {
        return get(submissionId, sheetType);
    }

    // ------------------------------------------------------------------
    // 私有工具
    // ------------------------------------------------------------------

    /**
     * 校验并归一化表格类型
     *
     * @param sheetType 原始入参
     * @return 小写去空后的类型；入参为空时返回空串（交由调用方判错）
     */
    private String normalizeType(String sheetType)
    {
        return sheetType == null ? "" : sheetType.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 按唯一键取一行
     *
     * @param submissionId 册子ID
     * @param sheetType    已归一化的类型
     * @return 库中行；没有时返回 null
     */
    private FillChartSheet findOne(Long submissionId, String sheetType)
    {
        return chartSheetMapper.selectOne(new LambdaQueryWrapper<FillChartSheet>()
                .eq(FillChartSheet::getSubmissionId, submissionId)
                .eq(FillChartSheet::getSheetType, sheetType)
                .last("limit 1"));
    }

    /**
     * 解析 JSON，失败返回 null（不抛异常——调用方要返回中文原因而不是 500）
     *
     * @param payload JSON 文本
     * @return 根节点；解析失败或不是一个对象时返回 null
     */
    private JsonNode parsePayload(String payload)
    {
        try
        {
            JsonNode node = objectMapper.readTree(payload);
            return node != null && node.isObject() ? node : null;
        }
        catch (Exception e)
        {
            log.warn("表格 JSON 解析失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 计算内容摘要
     *
     * @param payload JSON 文本
     * @return 64 位小写十六进制 sha256；算法不存在时返回 null（退化为不做短路）
     */
    private String sha256Hex(String payload)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes)
            {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        }
        catch (Exception e)
        {
            log.warn("计算表格内容摘要失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 审计快照：只留行数与摘要，不复制整份 JSON
     *
     * @param sheet 库中行
     * @return 可序列化的摘要
     */
    private Map<String, Object> summarize(FillChartSheet sheet)
    {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("sheetId", sheet.getSheetId());
        map.put("sheetType", sheet.getSheetType());
        map.put("rowCount", sheet.getRowCount());
        map.put("payloadHash", sheet.getPayloadHash());
        map.put("version", sheet.getVersion());
        return map;
    }

    /**
     * 未填过的空壳
     *
     * @param submissionId 册子ID
     * @param sheetType    类型
     * @return version=0、payloadJson=null 的视图
     */
    private ChartSheetVo emptyVo(Long submissionId, String sheetType)
    {
        ChartSheetVo vo = new ChartSheetVo();
        vo.setSubmissionId(submissionId);
        vo.setSheetType(sheetType);
        vo.setRowCount(0);
        vo.setVersion(0);
        return vo;
    }

    /**
     * 实体转视图
     *
     * @param sheet 库中行
     * @return 视图对象
     */
    private ChartSheetVo toVo(FillChartSheet sheet)
    {
        ChartSheetVo vo = new ChartSheetVo();
        vo.setSheetId(sheet.getSheetId());
        vo.setSubmissionId(sheet.getSubmissionId());
        vo.setSheetType(sheet.getSheetType());
        vo.setPayloadJson(sheet.getPayloadJson());
        vo.setRowCount(sheet.getRowCount());
        vo.setVersion(sheet.getVersion());
        vo.setUpdateBy(sheet.getUpdateBy());
        Date updateTime = sheet.getUpdateTime();
        vo.setUpdateTime(updateTime);
        return vo;
    }
}
