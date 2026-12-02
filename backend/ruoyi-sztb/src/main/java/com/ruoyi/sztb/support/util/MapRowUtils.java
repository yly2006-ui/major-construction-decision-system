package com.ruoyi.sztb.support.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * MyBatis {@code Map} 结果的行取值工具（模块 08 · 横切 B 线）
 *
 * <p><b>为什么需要它</b>：B 线多处用 {@code @Select} 返回 {@code Map<String, Object>}
 * （跨线只读查询不建实体、聚合统计列不定型），取值的类型转换逻辑就容易各写一份。
 * 其中 {@link #asDate(Object)} 有一个**会静默出错的坑**（见下），必须只有一份实现。
 *
 * <p><b>那个坑</b>：MySQL Connector/J 8.x 的 {@code ResultSet.getObject()} 对 DATETIME 列
 * 默认返回 {@link LocalDateTime}，**它不是 {@link Date} 的子类**。
 * 早期代码只判 {@code instanceof Date}，结果库里有值、接口却静默下发 null。
 * 2026-09-21 实测踩中：{@code eval_batch.planned_lock_at = '2026-12-25'} 却返回 remainDays=null，
 * 一度被误判成「这条数据没填」。
 *
 * @author yly
 */
public final class MapRowUtils
{
    private MapRowUtils()
    {
    }

    /**
     * 取 Long（JDBC 的 COUNT / 主键可能给 Integer、Long 或 BigInteger，统一收口）
     *
     * @param value 原始值
     * @return Long，或 null
     */
    public static Long asLong(Object value)
    {
        return value instanceof Number ? ((Number) value).longValue() : null;
    }

    /**
     * 取 Integer
     *
     * @param value 原始值
     * @return Integer，或 null
     */
    public static Integer asInteger(Object value)
    {
        return value instanceof Number ? ((Number) value).intValue() : null;
    }

    /**
     * 取 String
     *
     * @param value 原始值
     * @return 字符串，或 null
     */
    public static String asString(Object value)
    {
        return value == null ? null : value.toString();
    }

    /**
     * 取 Date，**兼容 {@link LocalDateTime} / {@link LocalDate}**
     *
     * <p>三者任一都按 JVM 默认时区换算；其它类型返回 null（不抛异常，避免一行脏数据打挂整个接口）。
     *
     * @param value 原始值
     * @return Date，或 null
     */
    public static Date asDate(Object value)
    {
        if (value instanceof Date)
        {
            return (Date) value;
        }
        if (value instanceof LocalDateTime)
        {
            return Date.from(((LocalDateTime) value).atZone(ZoneId.systemDefault()).toInstant());
        }
        if (value instanceof LocalDate)
        {
            return Date.from(((LocalDate) value).atStartOfDay(ZoneId.systemDefault()).toInstant());
        }
        return null;
    }
}
