package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimAnchorScale;
import org.springframework.stereotype.Repository;

/**
 * 锚点评级量表 Mapper
 *
 * @author ocy
 */
@Repository
public interface DimAnchorScaleMapper extends BaseMapper<DimAnchorScale>
{
    /**
     * 统计「版本+维度+档位」三元组是否已存在（uk_scale_ver_dim_level）
     *
     * SQL 见 resources/mapper/org/DimAnchorScaleMapper.xml。
     *
     * @param scaleVersion 量表版本号
     * @param dimCode 维度编码
     * @param anchorLevel 档位
     * @return 条数
     */
    long countByVerDimLevel(@Param("scaleVersion") String scaleVersion, @Param("dimCode") String dimCode,
            @Param("anchorLevel") Integer anchorLevel);
}
