package com.ruoyi.sztb.support.service.impl;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.FillChartSheet;
import com.ruoyi.sztb.fill.mapper.FillChartSheetMapper;
import com.ruoyi.sztb.support.domain.vo.ChartFileRefVo;
import com.ruoyi.sztb.support.domain.vo.ChartSheetBlockVo;
import com.ruoyi.sztb.support.service.IChartSheetReadService;

/**
 * 表格填报只读读取实现（B 线跨模块使用）
 *
 * <p>与 A 线 {@code ChartSheetServiceImpl} 的差别：那边面向填报端，带行级可见性与
 * 编辑守卫；这边面向评审/快照/清单，只做「按册子取原文」，不重复鉴权。
 *
 * <p><b>坏 JSON 不抛异常</b>：A 线保存时已做结构校验，理论上库里的 payload 可解析；
 * 但手工改库、历史脏数据仍有可能。这里解析失败只记 warning 并返回原文，
 * 让下游能选择降级展示，而不是整条评审链 500。
 *
 * @author yly
 */
@Service
public class ChartSheetReadServiceImpl implements IChartSheetReadService
{
    private static final Logger log = LoggerFactory.getLogger(ChartSheetReadServiceImpl.class);

    /** 产业图 */
    private static final String TYPE_INDUSTRY = "industry";

    /** 岗位图 */
    private static final String TYPE_POST = "post";

    @Autowired
    private FillChartSheetMapper chartSheetMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public Map<String, ChartSheetBlockVo> load(Long submissionId)
    {
        Map<String, ChartSheetBlockVo> blocks = new LinkedHashMap<>();
        blocks.put(TYPE_INDUSTRY, loadOne(submissionId, TYPE_INDUSTRY));
        blocks.put(TYPE_POST, loadOne(submissionId, TYPE_POST));
        return blocks;
    }

    @Override
    public ChartSheetBlockVo loadOne(Long submissionId, String sheetType)
    {
        String type = sheetType == null ? "" : sheetType.trim().toLowerCase(Locale.ROOT);
        ChartSheetBlockVo block = emptyBlock(submissionId, type);
        if (submissionId == null)
        {
            block.addWarning("册子ID为空，无法读取表格");
            return block;
        }
        if (!TYPE_INDUSTRY.equals(type) && !TYPE_POST.equals(type))
        {
            block.addWarning("表格类型只能是 industry 或 post");
            return block;
        }

        FillChartSheet sheet = chartSheetMapper.selectOne(new LambdaQueryWrapper<FillChartSheet>()
                .eq(FillChartSheet::getSubmissionId, submissionId)
                .eq(FillChartSheet::getSheetType, type)
                .last("limit 1"));
        if (sheet == null)
        {
            return block;
        }

        block.setPresent(true);
        block.setSheetId(sheet.getSheetId());
        block.setVersion(sheet.getVersion() == null ? 0 : sheet.getVersion());
        block.setPayloadHash(sheet.getPayloadHash());
        block.setRowCount(sheet.getRowCount() == null ? 0 : sheet.getRowCount());
        block.setUpdateBy(sheet.getUpdateBy());
        block.setUpdateTime(sheet.getUpdateTime());
        block.setPayloadJson(sheet.getPayloadJson());
        readSchema(block);
        return block;
    }

    @Override
    public Map<String, ChartSheetBlockVo> loadFromSnapshotPayload(String payloadJson)
    {
        if (StringUtils.isEmpty(payloadJson))
        {
            return null;
        }
        try
        {
            JsonNode root = objectMapper.readTree(payloadJson);
            if (root == null || !root.isObject())
            {
                return null;
            }
            JsonNode chartSheets = root.get("chartSheets");
            if (chartSheets == null || !chartSheets.isObject())
            {
                return null;
            }
            Map<String, ChartSheetBlockVo> blocks = objectMapper.convertValue(chartSheets,
                    new TypeReference<LinkedHashMap<String, ChartSheetBlockVo>>()
                    {
                    });
            if (blocks == null)
            {
                return null;
            }
            if (!blocks.containsKey(TYPE_INDUSTRY))
            {
                blocks.put(TYPE_INDUSTRY, emptyBlock(null, TYPE_INDUSTRY));
            }
            if (!blocks.containsKey(TYPE_POST))
            {
                blocks.put(TYPE_POST, emptyBlock(null, TYPE_POST));
            }
            return blocks;
        }
        catch (Exception e)
        {
            log.warn("快照 chartSheets 解析失败：{}", e.getMessage());
            return null;
        }
    }

    @Override
    public boolean anyPresent(Map<String, ChartSheetBlockVo> blocks)
    {
        if (blocks == null || blocks.isEmpty())
        {
            return false;
        }
        for (ChartSheetBlockVo block : blocks.values())
        {
            if (block != null && block.isPresent())
            {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<ChartFileRefVo> collectFileRefs(Map<String, ChartSheetBlockVo> blocks)
    {
        Map<Long, ChartFileRefVo> refs = new LinkedHashMap<>();
        if (blocks == null)
        {
            return new ArrayList<>();
        }
        for (Map.Entry<String, ChartSheetBlockVo> entry : blocks.entrySet())
        {
            ChartSheetBlockVo block = entry.getValue();
            if (block == null || !block.isPresent())
            {
                continue;
            }
            JsonNode rows = readRows(block);
            if (rows == null)
            {
                continue;
            }
            for (JsonNode row : rows)
            {
                String rowId = row.path("rowId").asText("");
                JsonNode cells = row.get("cells");
                if (cells == null || !cells.isObject())
                {
                    continue;
                }
                Iterator<Map.Entry<String, JsonNode>> cellFields = cells.fields();
                while (cellFields.hasNext())
                {
                    Map.Entry<String, JsonNode> cell = cellFields.next();
                    if (!cell.getValue().isArray())
                    {
                        continue;
                    }
                    for (JsonNode item : cell.getValue())
                    {
                        JsonNode files = item.get("files");
                        if (files == null || !files.isArray())
                        {
                            continue;
                        }
                        for (JsonNode file : files)
                        {
                            Long fileId = file.path("fileId").asLong(0);
                            if (fileId <= 0 || refs.containsKey(fileId))
                            {
                                continue;
                            }
                            ChartFileRefVo ref = new ChartFileRefVo();
                            ref.setFileId(fileId);
                            String fileName = file.path("fileName").asText("");
                            ref.setFileName(fileName);
                            int dot = fileName.lastIndexOf('.');
                            ref.setFileExt(dot >= 0 ? fileName.substring(dot + 1).toLowerCase(Locale.ROOT) : "");
                            ref.setFileSize(file.path("fileSize").asLong(0));
                            ref.setSheetType(block.getSheetType());
                            ref.setRowId(rowId);
                            ref.setCellKey(cell.getKey());
                            ref.setItemName(item.path("name").asText(""));
                            refs.put(fileId, ref);
                        }
                    }
                }
            }
        }
        return new ArrayList<>(refs.values());
    }

    @Override
    public List<String> industryChainNames(Long submissionId)
    {
        JsonNode rows = readRows(loadOne(submissionId, TYPE_INDUSTRY));
        if (rows == null)
        {
            return new ArrayList<>();
        }
        Set<String> names = new LinkedHashSet<>();
        for (JsonNode row : rows)
        {
            String name = row.path("name").asText("");
            if (StringUtils.isNotEmpty(name))
            {
                names.add(name.trim());
            }
        }
        return new ArrayList<>(names);
    }

    @Override
    public List<String> industryEnterpriseNames(Long submissionId)
    {
        JsonNode rows = readRows(loadOne(submissionId, TYPE_INDUSTRY));
        if (rows == null)
        {
            return new ArrayList<>();
        }
        Set<String> names = new LinkedHashSet<>();
        for (JsonNode row : rows)
        {
            JsonNode cells = row.get("cells");
            if (cells == null || !cells.isObject())
            {
                continue;
            }
            JsonNode enterprises = cells.get("enterprise");
            if (enterprises == null || !enterprises.isArray())
            {
                continue;
            }
            for (JsonNode enterprise : enterprises)
            {
                String name = enterprise.path("name").asText("");
                if (StringUtils.isNotEmpty(name))
                {
                    names.add(name.trim());
                }
            }
        }
        return new ArrayList<>(names);
    }

    /**
     * 空块（未填过 / 入参非法）
     *
     * @param submissionId 册子ID
     * @param sheetType    表格类型
     * @return present=false、version=0 的块
     */
    private ChartSheetBlockVo emptyBlock(Long submissionId, String sheetType)
    {
        ChartSheetBlockVo block = new ChartSheetBlockVo();
        block.setSubmissionId(submissionId);
        block.setSheetType(sheetType);
        block.setPresent(false);
        block.setVersion(0);
        block.setRowCount(0);
        return block;
    }

    /**
     * 从 payload 里读取结构版本与 rows 形态，只做轻量校验
     *
     * @param block 待填充的块
     */
    private void readSchema(ChartSheetBlockVo block)
    {
        String payload = block.getPayloadJson();
        if (StringUtils.isEmpty(payload))
        {
            block.addWarning("表格 payload_json 为空");
            return;
        }
        try
        {
            JsonNode root = objectMapper.readTree(payload);
            if (root == null || !root.isObject())
            {
                block.addWarning("表格 payload_json 不是 JSON 对象");
                return;
            }
            block.setSchema(root.path("schema").asText(""));
            JsonNode rows = root.get("rows");
            if (rows != null && !rows.isArray())
            {
                block.addWarning("表格 payload_json 的 rows 不是数组");
            }
        }
        catch (Exception e)
        {
            log.warn("读取表格 JSON 失败：sheetId={}, sheetType={}, error={}", block.getSheetId(), block.getSheetType(),
                    e.getMessage());
            block.addWarning("表格 payload_json 解析失败：" + e.getMessage());
        }
    }

    /**
     * 取表格块里的 rows 数组
     *
     * @param block 表格块
     * @return rows 数组；未填、解析失败或不是数组时返回 null
     */
    private JsonNode readRows(ChartSheetBlockVo block)
    {
        if (block == null || !block.isPresent() || StringUtils.isEmpty(block.getPayloadJson()))
        {
            return null;
        }
        try
        {
            JsonNode root = objectMapper.readTree(block.getPayloadJson());
            if (root == null || !root.isObject())
            {
                return null;
            }
            JsonNode rows = root.get("rows");
            return rows != null && rows.isArray() ? rows : null;
        }
        catch (Exception e)
        {
            log.warn("解析表格 rows 失败：sheetId={}, sheetType={}, error={}", block.getSheetId(), block.getSheetType(),
                    e.getMessage());
            return null;
        }
    }
}
