package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimGbIndustryCreate;
import com.ruoyi.sztb.org.domain.entity.DimGbIndustry;
import com.ruoyi.sztb.org.domain.update.DimGbIndustryUpdate;
import com.ruoyi.sztb.org.domain.vo.DimGbIndustryVo;

/**
 * 国标行业分类对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping。
 * 本表只有 create_time 一个审计字段，且不继承 BaseEntity（无 createBy/updateBy/updateTime/remark），
 * create_time 由 SztbMetaObjectHandler 按 INSERT 策略自动填充，故 Create/Update 里都没有该字段，
 * 映射时天然为 null，不会覆盖库中原值；Vo 里的 createTime 由实体同名带出。
 *
 * @author ocy
 */
@Mapper
public interface DimGbIndustryMapping {

    DimGbIndustryMapping INSTANCE = Mappers.getMapper(DimGbIndustryMapping.class);

    DimGbIndustry to(DimGbIndustryCreate create);

    DimGbIndustry to(DimGbIndustryUpdate update);

    DimGbIndustryVo to(DimGbIndustry dimGbIndustry);

    List<DimGbIndustryVo> to(List<DimGbIndustry> dimGbIndustries);
}
