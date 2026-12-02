import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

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
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * 生成模块 03 的导入模板（列约定见 com.ruoyi.sztb.imp.parse.ImpTemplateColumns）。
 *
 * 产出四份 .xlsx 到 docs/templates/：
 *  - 导入模板-空白.xlsx           只有表头，给真实填报用
 *  - 导入模板-示例-招生图.xlsx    P07 四指标 × 近 5 年，20 行全通过
 *  - 导入模板-示例-就业图.xlsx    P08 四指标 × 近 3 年（带省均对标），12 行全通过
 *  - 导入模板-校验不通过示例.xlsx 12 行通过 + 3 行编码/名称错误 + 2 行越界
 *
 * <p>示例行里的专业与指标写的是<b>中文名称</b>（2026-11-01 起解析端同时认编码与名称），
 * 而不是 080902 / enroll.planCount 这类编码——甲方反馈编码看不懂。
 * 编码写法依然有效，两种都写在同一列，列数不变。
 *
 * 硬约束：解析器把第一个工作表的**第一行**当表头，所以
 *  - 数据填报表必须是 sheet 0，且表头必须是第 1 行，上面不能有标题行/说明行；
 *  - 填写说明只能放第 2 个工作表。
 *
 * 跑法（POI 与 slf4j 用 m2 仓库里的 jar，classpath 换成自己机器上的路径）：
 * <pre>
 *   javac -encoding UTF-8 -cp "&lt;poi jars&gt;" -d out docs/tools/ImportTemplateGenerator.java
 *   java -cp "out;&lt;poi jars&gt;" ImportTemplateGenerator
 * </pre>
 * 改过 ImpTemplateColumns 的列名或别名后，重跑一次让模板跟上，别让模板与解析器对不上。
 *
 * @author ocy
 */
public class ImportTemplateGenerator
{
    /** 列序号 */
    private static final int C_MAJOR = 0, C_INDICATOR = 1, C_YEAR = 2, C_DIM = 3;
    private static final int C_NUM = 4, C_TEXT = 5, C_CMP = 6, C_CMP_YEAR = 7;
    private static final int COLS = 8;

    private static final String[] HEADER = {
            "专业编码", "指标编码", "数据年份", "维度键", "数值", "文本值", "对标值", "对标年份" };

    private static final String OUT =
            "D:\\java2\\四图一表专业建设决策支持系统\\mju-major-construction-server\\docs\\templates\\";

    /**
     * 示例行里的专业写法。
     *
     * <p>2026-11-01 起模板示例统一写<b>中文名称</b>：甲方反馈编码列（080902 / enroll.planCount）
     * 看不懂，要求「Excel 里写中文、导入时自己映射成编码」。列数不变，同一列既认编码也认名称，
     * 示例跟着改成名称，顺便就是这条能力的活样板。真实填报写编码也照样能过。
     */
    private static final String SAMPLE_MAJOR = "软件工程";

    private CellStyle styleHeader, styleText, styleInt, styleNum, styleNoteTitle, styleNote;

    /** 样式是按工作簿建的，换工作簿必须重建（POI 不允许跨簿套样式） */
    private XSSFWorkbook styledWb;

    public static void main(String[] args) throws Exception
    {
        new ImportTemplateGenerator().run();
    }

    private void run() throws Exception
    {
        blank();
        enroll();
        employ();
        invalid();
        System.out.println("done -> " + OUT);
    }

    // ------------------------------------------------------------------
    // 四份模板
    // ------------------------------------------------------------------

    /** 空白模板：只有表头，给真实填报用 */
    private void blank() throws Exception
    {
        try (XSSFWorkbook wb = new XSSFWorkbook())
        {
            Sheet s = dataSheet(wb);
            writeHeader(s);
            noteSheet(wb);
            save(wb, "导入模板-空白.xlsx");
        }
    }

    /** 招生图示例：P07 四个指标 × 近 5 年，招生三件套自洽（跨表校验能过） */
    private void enroll() throws Exception
    {
        int[] years = { 2021, 2022, 2023, 2024, 2025 };
        Object[][] plan = { { 120 }, { 120 }, { 130 }, { 130 }, { 140 } };
        Object[][] actual = { { 118 }, { 115 }, { 128 }, { 125 }, { 138 } };
        // 完成率 = 实际录取 / 计划 × 100，与上面两行严格自洽，差额 0 < 容差 1
        Object[][] rate = { { 98.3333 }, { 95.8333 }, { 98.4615 }, { 96.1538 }, { 98.5714 } };
        Object[][] report = { { 97.5 }, { 96.0 }, { 98.0 }, { 97.2 }, { 98.9 } };

        List<Object[]> rows = new ArrayList<>();
        addSeries(rows, years, "招生计划数", plan);
        addSeries(rows, years, "实际录取数", actual);
        addSeries(rows, years, "计划完成率", rate);
        addSeries(rows, years, "新生报到率", report);

        try (XSSFWorkbook wb = new XSSFWorkbook())
        {
            Sheet s = dataSheet(wb);
            writeHeader(s);
            writeRows(s, rows);
            noteSheet(wb);
            save(wb, "导入模板-示例-招生图.xlsx");
        }
    }

    /** 就业图示例：P08 四个指标 × 近 3 年，带省均对标值与对标年份 */
    private void employ() throws Exception
    {
        try (XSSFWorkbook wb = new XSSFWorkbook())
        {
            Sheet s = dataSheet(wb);
            writeHeader(s);
            writeRows(s, employRows());
            noteSheet(wb);
            save(wb, "导入模板-示例-就业图.xlsx");
        }
    }

    /**
     * 校验不通过示例：12 行通过 + 3 行编码错误 + 2 行数值越界。
     * 正好对上需求 3.10.3 的验收样例「上传含 3 行编码错误、2 行越界数据的就业模板，仅拦截 5 行」。
     */
    private void invalid() throws Exception
    {
        List<Object[]> rows = employRows();

        // ---- 3 行编码/名称错误（命中 enum）----
        // 前两行走「专业」这侧：一个编码不存在，一个名称对不上
        rows.add(row("090999", "专业对口率", 2025, "", 85.0, "", "", ""));
        rows.add(row("数字媒体", "专业对口率", 2025, "", 84.0, "", "", ""));
        // 第三行走「指标」这侧：名称不存在
        rows.add(row(SAMPLE_MAJOR, "就业率", 2025, "", 80.0, "", "", ""));
        // ---- 2 行数值越界（命中 range）----
        rows.add(row(SAMPLE_MAJOR, "专业对口率", 2025, "", 130, "", "", ""));
        rows.add(row(SAMPLE_MAJOR, "起薪中位数", 2025, "", -100, "", "", ""));

        try (XSSFWorkbook wb = new XSSFWorkbook())
        {
            Sheet s = dataSheet(wb);
            writeHeader(s);
            writeRows(s, rows);
            noteSheet(wb);
            save(wb, "导入模板-校验不通过示例.xlsx");
        }
    }

    /** 就业图 12 行（4 指标 × 3 年），两份就业模板共用 */
    private List<Object[]> employRows()
    {
        int[] years = { 2023, 2024, 2025 };
        List<Object[]> rows = new ArrayList<>();
        addCompareSeries(rows, years, "毕业去向落实率",
                new Object[] { 92.5, 93.1, 94.0 }, new Object[] { 90.1, 91.4, 91.9 });
        addCompareSeries(rows, years, "专业对口率",
                new Object[] { 78.0, 80.5, 82.0 }, new Object[] { 75.5, 76.2, 77.0 });
        addCompareSeries(rows, years, "起薪中位数",
                new Object[] { 6800, 7200, 7600 }, new Object[] { 6500, 6700, 6900 });
        addCompareSeries(rows, years, "升学深造率",
                new Object[] { 15.2, 16.0, 17.5 }, new Object[] { 14.0, 14.5, 15.0 });
        return rows;
    }

    // ------------------------------------------------------------------
    // 造行
    // ------------------------------------------------------------------

    /** 一个指标 × 若干年，无对标 */
    private void addSeries(List<Object[]> rows, int[] years, String indicator, Object[][] values)
    {
        for (int i = 0; i < years.length; i++)
            rows.add(row(SAMPLE_MAJOR, indicator, years[i], "", values[i][0], "", "", ""));
    }

    /** 一个指标 × 若干年，带对标值 + 对标年份 */
    private void addCompareSeries(List<Object[]> rows, int[] years, String indicator,
            Object[] values, Object[] compare)
    {
        for (int i = 0; i < years.length; i++)
            rows.add(row(SAMPLE_MAJOR, indicator, years[i], "", values[i], "", compare[i], 2025));
    }

    private Object[] row(Object major, Object indicator, Object year, Object dim,
            Object num, Object text, Object cmp, Object cmpYear)
    {
        return new Object[] { major, indicator, year, dim, num, text, cmp, cmpYear };
    }

    // ------------------------------------------------------------------
    // 写表
    // ------------------------------------------------------------------

    /** 各列宽度（字符数）。POI 单列上限 255。 */
    private static final int[] WIDTH = { 14, 26, 12, 14, 12, 24, 12, 12 };

    private Sheet dataSheet(XSSFWorkbook wb)
    {
        Sheet s = wb.createSheet(WorkbookUtil.createSafeSheetName("数据填报"));
        for (int i = 0; i < COLS; i++)
            s.setColumnWidth(i, WIDTH[i] * 256);
        s.createFreezePane(0, 1);
        return s;
    }

    private void writeHeader(Sheet s)
    {
        ensureStyles((XSSFWorkbook) s.getWorkbook());
        Row r = s.createRow(0);
        r.setHeightInPoints(22);
        for (int i = 0; i < COLS; i++)
        {
            Cell c = r.createCell(i);
            c.setCellValue(HEADER[i]);
            c.setCellStyle(styleHeader);
        }
    }

    private void writeRows(Sheet s, List<Object[]> rows)
    {
        ensureStyles((XSSFWorkbook) s.getWorkbook());
        for (int i = 0; i < rows.size(); i++)
            writeRow(s.createRow(i + 1), rows.get(i));
    }

    private void writeRow(Row r, Object[] v)
    {
        for (int i = 0; i < COLS; i++)
        {
            Cell c = r.createCell(i);
            Object value = v[i];
            if (value == null || "".equals(value))
            {
                // 留空格子，仍套样式，用户填进来就是对的格式
                c.setCellStyle(styleFor(i));
                continue;
            }
            // 年份与数值列写数字，其余（编码 / 维度键 / 文本值）写字符串
            if (i == C_YEAR || i == C_CMP_YEAR || i == C_NUM || i == C_CMP)
                c.setCellValue(Double.parseDouble(String.valueOf(value)));
            else
                c.setCellValue(String.valueOf(value));
            c.setCellStyle(styleFor(i));
        }
    }

    /**
     * 编码列与文本列用文本格式：否则 Excel 会把 080902 前导 0 吃掉变 80902，
     * 导入时枚举校验必然报「专业编码不存在」。
     */
    private CellStyle styleFor(int col)
    {
        switch (col)
        {
            case C_YEAR:
            case C_CMP_YEAR:
                return styleInt;
            case C_NUM:
            case C_CMP:
                return styleNum;
            default:
                return styleText;
        }
    }

    private void ensureStyles(XSSFWorkbook wb)
    {
        if (wb == styledWb) return;
        styledWb = wb;

        Font bold = wb.createFont();
        bold.setBold(true);
        bold.setColor(IndexedColors.WHITE.getIndex());

        styleHeader = wb.createCellStyle();
        styleHeader.setFont(bold);
        styleHeader.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        styleHeader.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        styleHeader.setAlignment(HorizontalAlignment.CENTER);
        styleHeader.setVerticalAlignment(VerticalAlignment.CENTER);
        border(styleHeader);

        styleText = wb.createCellStyle();
        styleText.setDataFormat(wb.createDataFormat().getFormat("@"));
        styleText.setVerticalAlignment(VerticalAlignment.CENTER);
        border(styleText);

        styleInt = wb.createCellStyle();
        styleInt.setDataFormat(wb.createDataFormat().getFormat("0"));
        styleInt.setAlignment(HorizontalAlignment.CENTER);
        styleInt.setVerticalAlignment(VerticalAlignment.CENTER);
        border(styleInt);

        styleNum = wb.createCellStyle();
        styleNum.setDataFormat(wb.createDataFormat().getFormat("General"));
        styleNum.setAlignment(HorizontalAlignment.RIGHT);
        styleNum.setVerticalAlignment(VerticalAlignment.CENTER);
        border(styleNum);

        Font noteTitleFont = wb.createFont();
        noteTitleFont.setBold(true);
        noteTitleFont.setFontHeightInPoints((short) 13);
        styleNoteTitle = wb.createCellStyle();
        styleNoteTitle.setFont(noteTitleFont);

        styleNote = wb.createCellStyle();
        styleNote.setVerticalAlignment(VerticalAlignment.CENTER);
    }

    private void border(CellStyle st)
    {
        st.setBorderTop(BorderStyle.THIN);
        st.setBorderBottom(BorderStyle.THIN);
        st.setBorderLeft(BorderStyle.THIN);
        st.setBorderRight(BorderStyle.THIN);
    }

    /** 第二个工作表：填写说明。解析器只读 sheet 0，放这里不会干扰导入。 */
    private void noteSheet(XSSFWorkbook wb)
    {
        Sheet s = wb.createSheet(WorkbookUtil.createSafeSheetName("填写说明"));
        s.setColumnWidth(0, 16 * 256);
        s.setColumnWidth(1, 10 * 256);
        s.setColumnWidth(2, 100 * 256);

        int r = 0;
        r = note(s, r, "数据导入模板 · 填写说明", styleNoteTitle);
        r = note(s, r, "（本表只是说明，导入时只读「数据填报」表；表头必须在第 1 行，请勿在上方插入标题行）", null);
        r++;

        r = note(s, r, "一、列说明", styleNoteTitle);
        r = note(s, r, "列名", "必填", "说明");
        r = note(s, r, "专业编码", "是", "填专业编码（如 080902）或专业名称（如 软件工程），系统自动换算。本列须为文本格式，否则前导 0 会被 Excel 吃掉；遇到同名专业（如两条「数字媒体艺术」）请写成「专业名称（学院）」，如 数字媒体艺术（大数据与人工智能学院）");
        r = note(s, r, "指标编码", "是", "填指标编码（如 enroll.planCount）或指标名称（如 招生计划数），系统自动换算");
        r = note(s, r, "数据年份", "是", "4 位年份纯数字，如 2025。不要写成 2025-01-01 或 2025 年");
        r = note(s, r, "维度键", "否", "仅分维度指标需要（如就业去向结构里的单位类型）；不需要就留空");
        r = note(s, r, "数值", "二选一", "与「文本值」至少填一个。不得为负；单位为 % 的不超过 100，单位为「星」的不超过 5");
        r = note(s, r, "文本值", "二选一", "与「数值」至少填一个，用于定性描述类数据");
        r = note(s, r, "对标值", "否", "省均等参照值，区间要求同「数值」");
        r = note(s, r, "对标年份", "条件必填", "填了「对标值」就必须填本列（对标值须注明来源年份）");
        r++;

        r = note(s, r, "二、表头别名（写这些写法也能认）", styleNoteTitle);
        r = note(s, r, "专业编码", "", "专业代码 / 专业号 / majorCode / majorNo");
        r = note(s, r, "指标编码", "", "指标代码 / 指标 / indicatorCode / indicator");
        r = note(s, r, "数据年份", "", "年份 / 数据年度 / 年度 / dataYear / year");
        r = note(s, r, "维度键", "", "维度 / 维度细分 / 维度细分键 / dimKey / dim");
        r = note(s, r, "数值", "", "指标值 / 值 / valueNum / value / num");
        r = note(s, r, "文本值", "", "文本 / 说明 / valueText / text");
        r = note(s, r, "对标值", "", "省均值 / 省平 / 对标 / compareValue / compare");
        r = note(s, r, "对标年份", "", "对标值年份 / 省均年份 / compareYear");
        r++;

        r = note(s, r, "三、数据年份可接受区间", styleNoteTitle);
        r = note(s, r, "当前学年 2026-2027，可接受的数据年份为 2021 ~ 2026（近 5 年趋势 + 本学年起始年）；", null);
        r = note(s, r, "学年推进后区间会自动顺延，无需改模板。", null);
        r++;

        r = note(s, r, "四、其它约定", styleNoteTitle);
        r = note(s, r, "· 一行 = 一个指标值（长表），不是「专业 × 指标」的宽表；", null);
        r = note(s, r, "· 专业列与指标列都支持「编码」或「中文名称」两种写法，填熟了哪种用哪种；", null);
        r = note(s, r, "· 列的顺序可以调整，系统按列名认列，不看列序；", null);
        r = note(s, r, "· 整行全空的行会被跳过，模板尾部留空行不影响；", null);
        r = note(s, r, "· 单次导入最多 20000 行；", null);
        r = note(s, r, "· 同一「专业编码 + 指标编码 + 数据年份 + 维度键」只能出现一次，重复组合整批拒绝；", null);
        r = note(s, r, "· 同专业同年的招生计划数 / 实际录取数 / 计划完成率三者须自洽，完成率偏差不超过 1 个百分点。", null);
        r++;

        r = note(s, r, "五、常见的被打回原因", styleNoteTitle);
        r = note(s, r, "· 专业 / 指标在系统里不存在或已删除（含写错、含前导 0 被 Excel 吃掉、含名称多了或少了字）；", null);
        r = note(s, r, "· 数值越界：百分比超过 100、星数超过 5、出现负数；", null);
        r = note(s, r, "· 数值与文本值都没填；", null);
        r = note(s, r, "· 填了对标值却漏填对标年份；", null);
        r = note(s, r, "· 数据年份超出可接受区间，或写成了日期格式。", null);
    }

    private int note(Sheet s, int rowIdx, String a)
    {
        return note(s, rowIdx, a, (CellStyle) null);
    }

    private int note(Sheet s, int rowIdx, String a, CellStyle st)
    {
        Row r = s.createRow(rowIdx);
        Cell c = r.createCell(0);
        c.setCellValue(a);
        if (st != null) c.setCellStyle(st);
        return rowIdx + 1;
    }

    private int note(Sheet s, int rowIdx, String a, String b, String c)
    {
        Row r = s.createRow(rowIdx);
        Cell c0 = r.createCell(0);
        c0.setCellValue(a);
        r.createCell(1).setCellValue(b);
        r.createCell(2).setCellValue(c);
        // 表头行（"列名/必填/说明"）加粗
        if ("列名".equals(a))
        {
            ensureStyles((XSSFWorkbook) s.getWorkbook());
            for (int i = 0; i < 3; i++)
                r.getCell(i).setCellStyle(styleNoteTitle);
        }
        return rowIdx + 1;
    }

    private void save(XSSFWorkbook wb, String name) throws Exception
    {
        try (FileOutputStream out = new FileOutputStream(OUT + name))
        {
            wb.write(out);
        }
        System.out.println("wrote " + name);
    }
}
