package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimIndustryChainCreate;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.domain.update.DimIndustryChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndustryChainVo;

/**
 * 产业链库对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimIndustryChainMapping {

    DimIndustryChainMapping INSTANCE = Mappers.getMapper(DimIndustryChainMapping.class);

    DimIndustryChain to(DimIndustryChainCreate create);

    DimIndustryChain to(DimIndustryChainUpdate update);

    DimIndustryChainVo to(DimIndustryChain dimIndustryChain);

    List<DimIndustryChainVo> to(List<DimIndustryChain> dimIndustryChains);
}
