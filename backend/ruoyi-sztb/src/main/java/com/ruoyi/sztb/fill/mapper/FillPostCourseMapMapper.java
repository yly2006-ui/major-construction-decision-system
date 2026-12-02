package com.ruoyi.sztb.fill.mapper;

import java.util.Collection;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillPostCourseMap;
import org.springframework.stereotype.Repository;

/**
 * 岗位→能力点→课程三级映射 Mapper（模块 04 / T04-5）
 *
 * <p>支撑程度（support_level）为 gap 的行会被能力表的课程维度汇总读取，
 * 缺口统计与明细查询由服务层按类型化条件组装，不在本接口出方法。
 *
 * 自定义 SQL 见 resources/mapper/fill/FillPostCourseMapMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface FillPostCourseMapMapper extends BaseMapper<FillPostCourseMap>
{
    /**
     * 批量删除多个岗位的三级映射（删除岗位、重排岗位映射时先清）
     *
     * <p><b>入参由调用方保证非空</b>：空集合会拼出 {@code in ()} 这样的非法 SQL 而直接报错。
     *
     * @param postIds 岗位行ID集合，非空
     * @return 删除行数
     */
    int deleteByPostIds(@Param("postIds") Collection<Long> postIds);
}
