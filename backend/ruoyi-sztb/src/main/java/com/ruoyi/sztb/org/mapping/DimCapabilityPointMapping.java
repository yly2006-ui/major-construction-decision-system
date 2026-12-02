package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimCapabilityPointCreate;
import com.ruoyi.sztb.org.domain.entity.DimCapabilityPoint;
import com.ruoyi.sztb.org.domain.update.DimCapabilityPointUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCapabilityPointVo;

/**
 * 能力点主数据对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimCapabilityPointMapping {

    DimCapabilityPointMapping INSTANCE = Mappers.getMapper(DimCapabilityPointMapping.class);

    DimCapabilityPoint to(DimCapabilityPointCreate create);

    DimCapabilityPoint to(DimCapabilityPointUpdate update);

    DimCapabilityPointVo to(DimCapabilityPoint capPoint);

    List<DimCapabilityPointVo> to(List<DimCapabilityPoint> capPoints);
}
