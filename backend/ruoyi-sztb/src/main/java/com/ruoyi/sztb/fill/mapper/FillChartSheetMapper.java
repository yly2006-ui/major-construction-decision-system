package com.ruoyi.sztb.fill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillChartSheet;
import org.springframework.stereotype.Repository;

/**
 * 产业图 / 岗位图表格填报 Mapper（模块 04 · 2026-11-01 甲方需求）
 *
 * <p>本表<b>没有自定义 SQL</b>：唯一键查询、乐观锁更新都能用 MyBatis-Plus 的
 * {@code LambdaQueryWrapper} / {@code LambdaUpdateWrapper} 表达，
 * 因此不建 {@code resources/mapper/fill/FillChartSheetMapper.xml}——
 * 这与本模块其它 Mapper 不同，那些都有多表 join，本表只有单表读写。
 *
 * @author ocy
 */
@Repository
public interface FillChartSheetMapper extends BaseMapper<FillChartSheet>
{
}
