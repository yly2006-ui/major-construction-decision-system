package com.ruoyi.sztb.org.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimEnterpriseChain;
import org.springframework.stereotype.Repository;

/**
 * 企业-产业链-环节关联 Mapper
 *
 * 自定义 SQL 见 resources/mapper/org/DimEnterpriseChainMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DimEnterpriseChainMapper extends BaseMapper<DimEnterpriseChain>
{
    /**
     * 统计「企业+链+环节」三元组是否已存在（uk_ec_ent_chain_link）
     *
     * @param entId 企业ID
     * @param chainId 产业链ID
     * @param linkId 环节ID（0=仅到链）
     * @return 条数
     */
    long countByUnique(@Param("entId") Long entId, @Param("chainId") Long chainId, @Param("linkId") Long linkId);

    /**
     * 查询挂在该产业链下的企业ID集合（del_flag='0'）
     *
     * <p>与 {@code FillOptionMapper.selectEnterpriseOptions} 的那条 exists 子查询同源，但用途不同：
     * 那条是「给下拉出候选」，本条是「给填报落库判归属」——产业图的证据企业必须是本链企业，
     * 判定要在服务层做，故这里只回 ID（不需要企业名，报错信息由服务层按 entId 取名）。
     *
     * <p>同一家企业可能在本链下挂多个环节（uk_ec_ent_chain_link 是三元唯一），
     * 所以 distinct 是必需的，否则调用方拿到的池子里会有重复项、size() 也就不能当「企业数」用。
     *
     * @param chainId 产业链ID
     * @return 企业ID集合，无挂接时返回空集合
     */
    List<Long> selectEntIdsByChain(@Param("chainId") Long chainId);
}
