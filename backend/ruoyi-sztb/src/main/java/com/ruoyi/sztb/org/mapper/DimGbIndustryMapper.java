package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimGbIndustry;
import org.springframework.stereotype.Repository;

/**
 * 国标行业分类 Mapper
 *
 * 说明：删除守卫查询覆盖三个引用方向：下级大类（自引用）、产业链、样本企业。
 *
 * 自定义 SQL 见 resources/mapper/org/DimGbIndustryMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimGbIndustryMapper extends BaseMapper<DimGbIndustry>
{
    /**
     * 统计指定行业代码是否已存在
     *
     * @param gbCode 行业代码
     * @return 条数
     */
    long countByCode(@Param("gbCode") String gbCode);

    /**
     * 统计该分类下有多少个下级分类（删除守卫）
     *
     * @param gbId 行业分类ID
     * @return 条数
     */
    long countChild(@Param("gbId") Long gbId);

    /**
     * 统计该分类被多少条产业链引用（删除守卫）
     *
     * @param gbId 行业分类ID
     * @return 条数
     */
    long countChainRef(@Param("gbId") Long gbId);

    /**
     * 统计该分类被多少家企业引用（删除守卫）
     *
     * @param gbId 行业分类ID
     * @return 条数
     */
    long countEntRef(@Param("gbId") Long gbId);
}
