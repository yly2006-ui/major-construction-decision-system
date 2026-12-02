package com.ruoyi.sztb.fill.mapper;

import java.util.Collection;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import org.springframework.stereotype.Repository;

/**
 * 产业图链上证据企业 Mapper（模块 04 / T04-2）
 *
 * <p><b>本表没有 submission_id</b>，一切「按册子」的统计都必须先经父表 fill_industry_map
 * 取到 mapId 再进本表，不能假设直取，否则会跨册子串数据。
 *
 * 自定义 SQL 见 resources/mapper/fill/FillIndustryEvidenceMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface FillIndustryEvidenceMapper extends BaseMapper<FillIndustryEvidence>
{
    /**
     * 统计某条挂接链下的证据企业数（BR-FILL-02「每链 ≥3 家」）
     *
     * @param mapId 产业图挂接行ID
     * @return 证据企业条数
     */
    long countByMap(@Param("mapId") Long mapId);

    /**
     * 统计某条挂接链下的龙头/龙头配套企业数（BR-FILL-02「含龙头或配套 ≥1」）
     *
     * @param mapId 产业图挂接行ID
     * @return 角色为 dragon / dragon_support 的条数
     */
    long countDragonByMap(@Param("mapId") Long mapId);

    /**
     * 按挂接行批量删除证据企业（重挂产业链、删除挂接时先清证据）
     *
     * <p><b>入参由调用方保证非空</b>：空集合会拼出 {@code in ()} 这样的非法 SQL 而直接报错；
     * 服务层在调用前先判断列表是否为空。
     *
     * @param mapIds 产业图挂接行ID集合，非空
     * @return 删除行数
     */
    int deleteByMapIds(@Param("mapIds") Collection<Long> mapIds);
}
