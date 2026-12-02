package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimIndicatorCreate;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import com.ruoyi.sztb.org.domain.update.DimIndicatorUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndicatorVo;

/**
 * 指标字典对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimIndicatorMapping {

    DimIndicatorMapping INSTANCE = Mappers.getMapper(DimIndicatorMapping.class);

    DimIndicator to(DimIndicatorCreate create);

    DimIndicator to(DimIndicatorUpdate update);

    DimIndicatorVo to(DimIndicator dimIndicator);

    List<DimIndicatorVo> to(List<DimIndicator> dimIndicators);
}
