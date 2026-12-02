package com.ruoyi.sztb.imp.parse;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.validate.RowRecord;

/**
 * 导入模板解析器（模块 03 / T03-1 第 1 步）
 *
 * 把 Excel 读成 {@link RowRecord} 列表交给校验引擎，**不做任何业务校验** ——
 * 校验一律在 imp.validate 包里，本类只负责「单元格 → 文本」。
 *
 * 三条约定的行为：
 * 1. **表头按列名认，不看列序**：用户在 Excel 里调整列顺序不影响导入；
 * 2. **取显示文本**：用 POI 的 DataFormatter 取「用户看到的字符串」，
 *    这样百分比格式的 0.985 会读成 "98.5%"，与模板上看到的数字一致
 *    （详见 NumberText 的类注释）；
 * 3. **整行全空的行跳过**：模板尾部常带若干空行，不算失败行、也不计入总行数。
 *
 * .xls 与 .xlsx 都支持（WorkbookFactory 按文件头自动识别），
 * 不依赖扩展名 —— 上传时按扩展名放行的是 biz_file 的白名单，与本类无关。
 *
 * @author ocy
 */
public class ImpExcelParser
{
    private static final Logger log = LoggerFactory.getLogger(ImpExcelParser.class);

    /**
     * 单次导入的行数上限
     *
     * 非功能需求只要求「导入 5000 行模板校验 &lt; 60s」，这里给 4 倍余量。
     * 设这道闸不是为了性能，是为了防呆：误传一份几万行的全量台账时，
     * 服务端会把它整份读进内存再校验，没有上限就会 OOM。
     */
    private static final int MAX_ROWS = 20000;

    /**
     * 解析模板
     *
     * @param in Excel 输入流（由调用方负责关闭）
     * @param fileName 源文件名，仅用于错误提示
     * @return 数据行列表（不含表头、不含全空行），永不返回 null
     * @throws ServiceException 文件打不开 / 读不到表头 / 缺必填列 / 超过行数上限
     */
    public List<RowRecord> parse(InputStream in, String fileName)
    {
        List<RowRecord> records = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(in))
        {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(sheet.getFirstRowNum());
            if (headerRow == null)
                throw new ServiceException("解析失败，模板没有表头行：" + fileName);

            Map<String, Integer> columnIndex = readHeader(headerRow, fileName);

            int lastRowNum = sheet.getLastRowNum();
            for (int i = sheet.getFirstRowNum() + 1; i <= lastRowNum; i++)
            {
                Row row = sheet.getRow(i);
                if (row == null)continue;

                RowRecord record = new RowRecord(i + 1);
                for (Map.Entry<String, Integer> entry : columnIndex.entrySet())
                {
                    Cell cell = row.getCell(entry.getValue(), Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    record.put(entry.getKey(), readCell(cell));
                }
                if (record.isBlank())continue;

                if (records.size() >= MAX_ROWS)
                    throw new ServiceException(StringUtils.format(
                            "解析失败，单次导入最多 {} 行，当前已超过上限：{}", MAX_ROWS, fileName));
                records.add(record);
            }
        }
        catch (ServiceException e)
        {
            throw e;
        }
        catch (Exception e)
        {
            log.error("解析导入模板失败：fileName={}", fileName, e);
            throw new ServiceException("解析失败，文件不是可识别的 Excel（支持 .xls / .xlsx）：" + fileName);
        }

        log.info("导入模板已解析：fileName={}, 数据行数={}", fileName, records.size());
        return records;
    }

    /**
     * 读表头，建立「规范列名 → 列序号」
     *
     * @param headerRow 表头行
     * @param fileName 源文件名，仅用于错误提示
     * @return 规范列名 → 列序号（0-based）
     * @throws ServiceException 缺必填列
     */
    private Map<String, Integer> readHeader(Row headerRow, String fileName)
    {
        Map<String, Integer> columnIndex = new LinkedHashMap<>();
        DataFormatter formatter = new DataFormatter();
        for (int c = headerRow.getFirstCellNum(); c < headerRow.getLastCellNum(); c++)
        {
            Cell cell = headerRow.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
            if (cell == null)continue;
            String canonical = ImpTemplateColumns.resolve(formatter.formatCellValue(cell));
            // 同名列以先出现的为准，重复列直接忽略（不改写已建立的下标）
            if (canonical != null)columnIndex.putIfAbsent(canonical, c);
        }

        List<String> missing = new ArrayList<>();
        for (String required : ImpTemplateColumns.requiredColumns())
        {
            if (!columnIndex.containsKey(required))missing.add(required);
        }
        if (!missing.isEmpty())
            throw new ServiceException(StringUtils.format(
                    "解析失败，模板缺少必填列 {}：{}（表头须含专业编码 / 指标编码 / 数据年份）",
                    String.join("、", missing), fileName));
        return columnIndex;
    }

    /**
     * 读单元格为文本（取用户看到的显示值）
     *
     * @param cell 单元格，可为 null
     * @return 单元格文本，空单元格返回空串
     */
    private String readCell(Cell cell)
    {
        if (cell == null)return "";
        // DataFormatter 会按单元格格式渲染：日期、百分比、千分位都能拿到「看起来的样子」
        return new DataFormatter().formatCellValue(cell).trim();
    }
}
