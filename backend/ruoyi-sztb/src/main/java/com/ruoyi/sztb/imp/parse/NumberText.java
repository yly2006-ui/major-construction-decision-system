package com.ruoyi.sztb.imp.parse;

import java.math.BigDecimal;

/**
 * 单元格文本 → 数值 的宽容解析
 *
 * Excel 里同一个数可能有多种写法，本类统一处理，让校验规则拿到干净的数字：
 * - 千分位：`1,234.5` → 1234.5
 * - 百分号：`98.5%` → 98.5（**按显示值取数**，不除以 100）
 *
 * 关于百分号要特别注意：模板里 98.5% 既可能是文本"98.5%"，也可能是数值 0.985
 * 配了百分比格式。本类的约定是「以用户在单元格里看到的为准」——
 * 解析层用 POI 的 DataFormatter 取显示文本，所以这里拿到的一定是"98.5%"，
 * 对应 dim_indicator.unit='%' 时 [0,100] 的区间判定。这样用户填 98.5 和填 98.5%
 * 落到库里都是 98.5，不会出现 100 倍的错位。
 *
 * @author ocy
 */
public class NumberText
{
    private NumberText()
    {
    }

    /**
     * 解析单元格文本为数值
     *
     * @param text 单元格文本，可为 null
     * @return 数值；空串或无法解析为数字时返回 null（由调用方决定报哪类错）
     */
    public static BigDecimal parse(String text)
    {
        if (text == null)return null;
        String value = text.trim();
        if (value.isEmpty())return null;

        // 百分号只脱掉符号，数值按显示值取（见类注释）
        if (value.endsWith("%") || value.endsWith("％"))
        {
            value = value.substring(0, value.length() - 1).trim();
        }
        // 去掉千分位分隔符与千分位空格
        value = value.replace(",", "").replace("，", "").replace(" ", "").trim();
        if (value.isEmpty())return null;

        try
        {
            return new BigDecimal(value);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }
}
