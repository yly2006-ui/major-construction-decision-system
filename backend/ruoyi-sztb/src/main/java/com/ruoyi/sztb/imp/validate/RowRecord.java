package com.ruoyi.sztb.imp.validate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Excel 里的一条数据行（解析产物，校验输入）
 *
 * 长表模板：一行 = 一个指标值。cells 存「模板列名 → 单元格文本」的原始内容，
 * 校验规则只读它，不直接碰 Excel API —— 换模板时只改解析层。
 *
 * 解析阶段还会把识别到的专业/指标回填到 resolvedXxx 三个字段上（由 DqRuleEnum 完成），
 * 服务层落库时直接取，不重复查库。
 *
 * @author ocy
 */
public class RowRecord
{
    /** 源文件物理行号（1-based，含表头行，便于用户直接定位到 Excel 的那一行） */
    private final int rowNo;

    /** 模板列名 → 原始单元格文本 */
    private final Map<String, String> cells = new LinkedHashMap<>();

    /** 识别出的专业ID；未识别时为 null */
    private Long resolvedMajorId;

    /** 识别出的指标ID；未识别时为 null */
    private Long resolvedIndicatorId;

    /** 识别出的指标编码（冗余列，落 imp_row_data.indicator_code）；未识别时为 null */
    private String resolvedIndicatorCode;

    /**
     * @param rowNo 源文件物理行号
     */
    public RowRecord(int rowNo)
    {
        this.rowNo = rowNo;
    }

    /**
     * 写入一个单元格的原始文本
     *
     * @param column 模板列名
     * @param value 单元格文本，null 会被规整为空串（避免下游到处判 null）
     */
    public void put(String column, String value)
    {
        cells.put(column, value == null ? "" : value.trim());
    }

    /**
     * 取单元格原始文本（已 trim，null 规整为空串）
     *
     * @param column 模板列名
     * @return 单元格文本，该列不存在或为空返回空串
     */
    public String get(String column)
    {
        String value = cells.get(column);
        return value == null ? "" : value;
    }

    /**
     * 取整行原始内容（写 imp_error_row.raw_json 用）
     *
     * @return 列名 → 单元格文本
     */
    public Map<String, String> getCells()
    {
        return cells;
    }

    /**
     * 整行是否全空（用于跳过模板尾部的空行）
     *
     * @return true 表示每个单元格都是空串
     */
    public boolean isBlank()
    {
        for (String value : cells.values())
        {
            if (!value.isEmpty())return false;
        }
        return true;
    }

    public int getRowNo()
    {
        return rowNo;
    }

    public Long getResolvedMajorId()
    {
        return resolvedMajorId;
    }

    public void setResolvedMajorId(Long resolvedMajorId)
    {
        this.resolvedMajorId = resolvedMajorId;
    }

    public Long getResolvedIndicatorId()
    {
        return resolvedIndicatorId;
    }

    public void setResolvedIndicatorId(Long resolvedIndicatorId)
    {
        this.resolvedIndicatorId = resolvedIndicatorId;
    }

    public String getResolvedIndicatorCode()
    {
        return resolvedIndicatorCode;
    }

    public void setResolvedIndicatorCode(String resolvedIndicatorCode)
    {
        this.resolvedIndicatorCode = resolvedIndicatorCode;
    }
}
