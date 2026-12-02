package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import org.springframework.stereotype.Repository;

/**
 * 产业链环节 Mapper
 *
 * 说明：删除守卫查询查 dim_enterprise_chain——环节被企业挂接后不允许删除。
 *
 * 自定义 SQL 见 resources/mapper/org/DimChainLinkMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimChainLinkMapper extends BaseMapper<DimChainLink>
{
    /**
     * 统计同链内环节名是否已存在（uk_link_chain_name，含已逻辑删除的，因为唯一键不区分 del_flag）
     *
     * @param chainId 产业链ID
     * @param linkName 环节名称
     * @return 条数
     */
    long countByChainName(@Param("chainId") Long chainId, @Param("linkName") String linkName);

    /**
     * 统计该环节被多少家企业挂接（删除守卫）
     *
     * @param chainId 产业链ID
     * @param linkId 环节ID
     * @return 条数
     */
    long countEntChainRef(@Param("chainId") Long chainId, @Param("linkId") Long linkId);
}
