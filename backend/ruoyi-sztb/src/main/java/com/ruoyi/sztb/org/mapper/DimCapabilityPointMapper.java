package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimCapabilityPoint;
import org.springframework.stereotype.Repository;

/**
 * 能力点主数据 Mapper
 *
 * 说明：删除守卫查询查 fill_post_course_map（A 线 04）——能力点被三维映射引用后不允许删除。
 *
 * 自定义 SQL 见 resources/mapper/org/DimCapabilityPointMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimCapabilityPointMapper extends BaseMapper<DimCapabilityPoint>
{
    /**
     * 统计「专业+能力点名」联合键是否已存在（uk_cap_major_name，含已逻辑删除的）
     *
     * @param majorId 专业ID（0=暂未归属）
     * @param capName 能力点名称
     * @return 条数
     */
    long countByMajorName(@Param("majorId") Long majorId, @Param("capName") String capName);

    /**
     * 统计该能力点被多少条三维映射引用（删除守卫）
     *
     * @param capId 能力点ID
     * @return 条数
     */
    long countCapMapRef(@Param("capId") Long capId);
}
