package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimAnchorScaleCreate;
import com.ruoyi.sztb.org.domain.entity.DimAnchorScale;
import com.ruoyi.sztb.org.domain.update.DimAnchorScaleUpdate;
import com.ruoyi.sztb.org.domain.vo.DimAnchorScaleVo;
import org.springframework.stereotype.Repository;

/**
 * 锚点评级量表对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimAnchorScaleMapping {

    DimAnchorScaleMapping INSTANCE = Mappers.getMapper(DimAnchorScaleMapping.class);

    DimAnchorScale to(DimAnchorScaleCreate create);

    DimAnchorScale to(DimAnchorScaleUpdate update);

    DimAnchorScaleVo to(DimAnchorScale dimAnchorScale);

    List<DimAnchorScaleVo> to(List<DimAnchorScale> dimAnchorScales);
}
