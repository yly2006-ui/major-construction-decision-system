package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimCourse;
import org.springframework.stereotype.Repository;

/**
 * 课程主数据 Mapper
 *
 * 说明：删除守卫查询查 fill_post_course_map（A 线 04）——课程被三维映射引用后不允许删除。
 *
 * 自定义 SQL 见 resources/mapper/org/DimCourseMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimCourseMapper extends BaseMapper<DimCourse>
{
    /**
     * 统计「专业+课程编码」联合键是否已存在（uk_course_major_code，含已逻辑删除的）
     *
     * @param majorId 专业ID（0=校级公共课）
     * @param courseCode 课程编码
     * @return 条数
     */
    long countByMajorCode(@Param("majorId") Long majorId, @Param("courseCode") String courseCode);

    /**
     * 统计该课程被多少条三维映射引用（删除守卫）
     *
     * @param courseId 课程ID
     * @return 条数
     */
    long countCourseMapRef(@Param("courseId") Long courseId);
}
