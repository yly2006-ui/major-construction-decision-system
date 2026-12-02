package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimEnterpriseChainCreate;
import com.ruoyi.sztb.org.domain.entity.DimEnterpriseChain;
import com.ruoyi.sztb.org.domain.update.DimEnterpriseChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimEnterpriseChainVo;

/**
 * 企业-产业链-环节关联对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 本表只有 createBy/createTime 两个审计字段（无 update_*、无 remark），由实体自身承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimEnterpriseChainMapping {

    DimEnterpriseChainMapping INSTANCE = Mappers.getMapper(DimEnterpriseChainMapping.class);

    DimEnterpriseChain to(DimEnterpriseChainCreate create);

    DimEnterpriseChain to(DimEnterpriseChainUpdate update);

    DimEnterpriseChainVo to(DimEnterpriseChain entChain);

    List<DimEnterpriseChainVo> to(List<DimEnterpriseChain> entChains);
}
