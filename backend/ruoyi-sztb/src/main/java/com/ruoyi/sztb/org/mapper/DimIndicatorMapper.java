package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import org.springframework.stereotype.Repository;

/**
 * 指标字典 Mapper
 *
 * 说明：删除守卫查询查 imp_row_data（A 线 03）——指标被导入数据引用后不允许删除。
 *
 * 自定义 SQL 见 resources/mapper/org/DimIndicatorMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimIndicatorMapper extends BaseMapper<DimIndicator>
{
    /**
     * 统计指定指标编码是否已存在（uk_indicator_code，本表无 del_flag，物理行即全量）
     *
     * @param indicatorCode 指标编码
     * @return 条数
     */
    long countByCode(@Param("indicatorCode") String indicatorCode);

    /**
     * 统计该指标被多少条导入行数据引用（删除守卫）
     *
     * @param indicatorCode 指标编码
     * @return 条数
     */
    long countImpRowRef(@Param("indicatorCode") String indicatorCode);
}
