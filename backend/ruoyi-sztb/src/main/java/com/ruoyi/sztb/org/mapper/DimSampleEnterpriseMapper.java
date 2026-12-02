package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import org.springframework.stereotype.Repository;

/**
 * 样本企业库 Mapper
 *
 * 说明：删除守卫查询覆盖四个引用方向：企业挂链（A 线）、专家企业关系（B 线只读）、
 * 岗位样本企业、产业证据企业（A 线 04，当前无数据）。
 *
 * 自定义 SQL 见 resources/mapper/org/DimSampleEnterpriseMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimSampleEnterpriseMapper extends BaseMapper<DimSampleEnterprise>
{
    /**
     * 统计指定企业编码是否已存在（本表无 del_flag，物理行即全量）
     *
     * @param entCode 企业编码
     * @return 条数
     */
    long countByCode(@Param("entCode") String entCode);

    /**
     * 统计指定统一社会信用代码是否已存在（uk_ent_uscc，本表无 del_flag，物理行即全量）
     *
     * @param uscc 统一社会信用代码
     * @return 条数
     */
    long countByUscc(@Param("uscc") String uscc);

    /**
     * 统计该企业被多少条挂链关系引用（删除守卫）
     *
     * @param entId 企业ID
     * @return 条数
     */
    long countEntChainRef(@Param("entId") Long entId);

    /**
     * 统计该企业被多少条专家企业关系引用（删除守卫，B 线表只读）
     *
     * @param entId 企业ID
     * @return 条数
     */
    long countExpertRelationRef(@Param("entId") Long entId);

    /**
     * 统计该企业被多少条岗位样本记录引用（删除守卫，A 线 04）
     *
     * @param entId 企业ID
     * @return 条数
     */
    long countPostEntRef(@Param("entId") Long entId);

    /**
     * 统计该企业被多少条产业证据记录引用（删除守卫，A 线 04）
     *
     * @param entId 企业ID
     * @return 条数
     */
    long countIndustryEvidenceRef(@Param("entId") Long entId);
}
