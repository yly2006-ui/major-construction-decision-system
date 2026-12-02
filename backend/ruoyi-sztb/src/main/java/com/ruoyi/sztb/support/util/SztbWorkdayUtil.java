package com.ruoyi.sztb.support.util;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

/**
 * 工作日推算（SLA 时限口径）
 *
 * <p>需求里的时限大多按「工作日」给（口径异议 5 个工作日、学院审核 15 个工作日、
 * 教务处审定 10 个工作日），落库的却是 {@code datetime}。本类负责把
 * 「起算时刻 + N 个工作日」换成到期时刻，供 dq_ticket / dq_objection 这类
 * 有 SLA 的待办算 {@code sla_due_at}。
 *
 * <p><b>只跳周末，不算法定节假日</b>：库中没有节假日日历表，1.0 不引入这张表。
 * 春节、国庆这类长假会让实际到期日偏早，属于已知口径简化 —— 时限本身是提醒用的，
 * 超时也只触发升级提醒、不阻断任何操作。要精确到节假日得先有日历表，届时应在本类
 * 内部改，调用方不用动。
 *
 * <p><b>时刻取整点语义</b>：从起算时刻往后数，第 N 个工作日的**同一时刻**为到期时刻。
 * 例：周五 16:00 起算 1 个工作日 → 下周一 16:00（不是周六）。
 *
 * @author ocy
 */
public final class SztbWorkdayUtil
{
    private SztbWorkdayUtil()
    {
    }

    /**
     * 推算「起算时刻 + N 个工作日」的到期时刻
     *
     * @param start 起算时刻；为 null 时原样返回 null（调用方自行决定是否兜底）
     * @param workdays 工作日数；&lt;= 0 时原样返回起算时刻（含 0 与负数，不抛异常）
     * @return 到期时刻
     */
    public static Date plusWorkdays(Date start, int workdays)
    {
        if (start == null || workdays <= 0)return start;

        LocalDateTime cursor = LocalDateTime.ofInstant(start.toInstant(), ZoneId.systemDefault());
        int added = 0;
        while (added < workdays)
        {
            cursor = cursor.plusDays(1);
            if (isWorkday(cursor.getDayOfWeek()))added++;
        }
        return Date.from(cursor.atZone(ZoneId.systemDefault()).toInstant());
    }

    /**
     * 是否为工作日（周一至周五）
     *
     * @param dayOfWeek 星期
     * @return 周六周日返回 false，其余 true
     */
    private static boolean isWorkday(DayOfWeek dayOfWeek)
    {
        return dayOfWeek != DayOfWeek.SATURDAY && dayOfWeek != DayOfWeek.SUNDAY;
    }
}
