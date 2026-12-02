package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimChainApplyCreate;
import com.ruoyi.sztb.org.domain.entity.DimChainApply;
import com.ruoyi.sztb.org.domain.update.DimChainApplyUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainApplyVo;

/**
 * 产业链新增申请单对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimChainApplyMapping {

    DimChainApplyMapping INSTANCE = Mappers.getMapper(DimChainApplyMapping.class);

    DimChainApply to(DimChainApplyCreate create);

    DimChainApply to(DimChainApplyUpdate update);

    DimChainApplyVo to(DimChainApply dimChainApply);

    List<DimChainApplyVo> to(List<DimChainApply> dimChainApplies);
}
