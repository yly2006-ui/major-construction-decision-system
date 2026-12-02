package com.ruoyi.sztb.imp.parse;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 导入模板的列约定（模块 03 / BR-DQ-01）
 *
 * **长表模板：一行 = 一个指标值**，与 imp_row_data 逐列对应。
 * 之所以是长表而不是「专业 × 指标×年份」的宽表：甲方模板还没拿到
 * （分工文档风险项「导入模板没拿到」），长表让六类校验的实现与列一一对应，
 * 模板到位后只需在本类里补别名，不用改校验逻辑。
 *
 * 表头按**列名匹配**而非列序，所以用户调整列顺序不影响导入。
 * 每列除规范名外还认若干别名（中文口语写法 / 英文驼峰 / 英文下划线），
 * 匹配时统一做「去空格 + 去下划线 + 转小写」归一。
 *
 * @author ocy
 */
public class ImpTemplateColumns
{
    /** 专业编码（必填）：按 org_major.major_code 匹配 */
    public static final String MAJOR_CODE = "专业编码";

    /** 指标编码（必填）：按 dim_indicator.indicator_code 匹配，如 enroll.completeRate */
    public static final String INDICATOR_CODE = "指标编码";

    /** 数据年份（必填）：招生为自然年、就业为毕业年 */
    public static final String DATA_YEAR = "数据年份";

    /** 维度键（选填）：如就业去向结构中的单位类型，无则空串 */
    public static final String DIM_KEY = "维度键";

    /** 数值（选填，与文本值至少填一个） */
    public static final String VALUE_NUM = "数值";

    /** 文本值（选填，与数值至少填一个） */
    public static final String VALUE_TEXT = "文本值";

    /** 对标值（选填）：省均等 */
    public static final String COMPARE_VALUE = "对标值";

    /** 对标年份（选填）：填了对标值就必须填它（BR-GEN-02 须注明来源年份） */
    public static final String COMPARE_YEAR = "对标年份";

    /** 必填列：缺任一列直接判定整份模板不合格，不进入逐行校验 */
    private static final List<String> REQUIRED_COLUMNS =
            Collections.unmodifiableList(Arrays.asList(MAJOR_CODE, INDICATOR_CODE, DATA_YEAR));

    /** 规范列名 → 该列认的别名（归一后的小写去空格去下划线形式） */
    private static final Map<String, List<String>> ALIASES;

    static
    {
        Map<String, List<String>> map = new LinkedHashMap<>();
        map.put(MAJOR_CODE, Arrays.asList("专业编码", "专业代码", "专业号", "majorcode", "majorno"));
        map.put(INDICATOR_CODE,
                Arrays.asList("指标编码", "指标代码", "指标", "indicatorcode", "indicator"));
        map.put(DATA_YEAR, Arrays.asList("数据年份", "年份", "数据年度", "年度", "datayear", "year"));
        map.put(DIM_KEY, Arrays.asList("维度键", "维度", "维度细分", "维度细分键", "dimkey", "dim"));
        map.put(VALUE_NUM, Arrays.asList("数值", "指标值", "值", "valuenum", "value", "num"));
        map.put(VALUE_TEXT, Arrays.asList("文本值", "文本", "说明", "valuetext", "text"));
        map.put(COMPARE_VALUE, Arrays.asList("对标值", "省均值", "省平", "对标", "comparevalue", "compare"));
        map.put(COMPARE_YEAR, Arrays.asList("对标年份", "对标值年份", "省均年份", "compareyear"));
        ALIASES = Collections.unmodifiableMap(map);
    }

    private ImpTemplateColumns()
    {
    }

    /**
     * 表头归一：去首尾空格、去全部空格与下划线、转小写
     *
     * @param header 表头原文
     * @return 归一后的键，null 入参返回空串
     */
    public static String normalize(String header)
    {
        if (header == null)return "";
        return header.replace(" ", "").replace("_", "").replace("　", "").trim().toLowerCase();
    }

    /**
     * 把表头文本翻译成规范列名
     *
     * @param header 表头原文
     * @return 规范列名；认不出来返回 null（该列被忽略）
     */
    public static String resolve(String header)
    {
        String key = normalize(header);
        if (key.isEmpty())return null;
        for (Map.Entry<String, List<String>> entry : ALIASES.entrySet())
        {
            for (String alias : entry.getValue())
            {
                if (normalize(alias).equals(key))return entry.getKey();
            }
        }
        return null;
    }

    /**
     * 必填列清单
     *
     * @return 不可变的必填列名列表
     */
    public static List<String> requiredColumns()
    {
        return REQUIRED_COLUMNS;
    }
}
