package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimSampleEnterpriseCreate;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.domain.update.DimSampleEnterpriseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimSampleEnterpriseVo;

/**
 * 样本企业库对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 * 本表无 del_flag 列（物理删除），故无删除标志字段需要处理。
 *
 * @author ocy
 */
@Mapper
public interface DimSampleEnterpriseMapping {

    DimSampleEnterpriseMapping INSTANCE = Mappers.getMapper(DimSampleEnterpriseMapping.class);

    DimSampleEnterprise to(DimSampleEnterpriseCreate create);

    DimSampleEnterprise to(DimSampleEnterpriseUpdate update);

    DimSampleEnterpriseVo to(DimSampleEnterprise dimSampleEnterprise);

    List<DimSampleEnterpriseVo> to(List<DimSampleEnterprise> dimSampleEnterprises);
}
