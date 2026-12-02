package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimChainLinkCreate;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.update.DimChainLinkUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainLinkVo;

/**
 * 产业链环节对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimChainLinkMapping {

    DimChainLinkMapping INSTANCE = Mappers.getMapper(DimChainLinkMapping.class);

    DimChainLink to(DimChainLinkCreate create);

    DimChainLink to(DimChainLinkUpdate update);

    DimChainLinkVo to(DimChainLink dimChainLink);

    List<DimChainLinkVo> to(List<DimChainLink> dimChainLinks);
}
