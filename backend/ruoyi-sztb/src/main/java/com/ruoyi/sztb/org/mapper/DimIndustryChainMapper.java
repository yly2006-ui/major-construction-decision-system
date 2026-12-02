package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import org.springframework.stereotype.Repository;

/**
 * 产业链库 Mapper
 *
 * 说明：删除守卫查询覆盖三个引用方向：环节、企业挂链、新增链申请单。
 *
 * 自定义 SQL 见 resources/mapper/org/DimIndustryChainMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimIndustryChainMapper extends BaseMapper<DimIndustryChain>
{
    /**
     * 统计指定链编码是否已存在（本表无 del_flag，物理行即全量）
     *
     * @param chainCode 链编码
     * @return 条数
     */
    long countByCode(@Param("chainCode") String chainCode);

    /**
     * 统计「链名+行业代码」联合键是否已存在（uk_chain_name_gb，BR-CHAIN-01）
     *
     * @param chainName 链名
     * @param gbCode 行业代码
     * @return 条数
     */
    long countByNameGb(@Param("chainName") String chainName, @Param("gbCode") String gbCode);

    /**
     * 统计该链下有多少个环节（删除守卫）
     *
     * @param chainId 产业链ID
     * @return 条数
     */
    long countLink(@Param("chainId") Long chainId);

    /**
     * 统计该链被多少家企业挂接（删除守卫）
     *
     * @param chainId 产业链ID
     * @return 条数
     */
    long countEntChain(@Param("chainId") Long chainId);

    /**
     * 统计有多少条申请单通过审批后落地成该链（删除守卫）
     *
     * @param chainId 产业链ID
     * @return 条数
     */
    long countApplyRef(@Param("chainId") Long chainId);
}
