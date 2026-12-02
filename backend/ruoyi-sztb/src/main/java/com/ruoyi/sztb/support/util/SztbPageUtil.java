package com.ruoyi.sztb.support.util;

import java.util.List;
import com.ruoyi.common.constant.HttpStatus;
import com.ruoyi.common.core.page.TableDataInfo;

/**
 * 分页响应装配
 *
 * service 层需要直接返回分页数据时使用（分页本身由 controller 的 startPage 控制）。
 * BaseController#getDataTable 是 protected，service 拿不到，故在此复刻其输出：
 * code=200、msg=查询成功。TableDataInfo 的两参构造只装 rows/total，漏设这两个字段
 * 会导致前端按 code 判定失败。
 *
 * @author ocy
 */
public final class SztbPageUtil {

    private SztbPageUtil() {
    }

    /**
     * 装配表格分页响应体
     *
     * @param rows  当前页数据
     * @param total 总记录数
     * @param <T>   行对象类型
     * @return 表格分页响应体
     */
    public static <T> TableDataInfo<T> page(List<T> rows, long total) {
        TableDataInfo<T> data = new TableDataInfo<>(rows, total);
        data.setCode(HttpStatus.SUCCESS);
        data.setMsg("查询成功");
        return data;
    }
}
