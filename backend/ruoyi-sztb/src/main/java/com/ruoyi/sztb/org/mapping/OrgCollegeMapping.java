package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.OrgCollegeCreate;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.domain.update.OrgCollegeUpdate;
import com.ruoyi.sztb.org.domain.vo.OrgCollegeVo;

/**
 * 学院组织对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface OrgCollegeMapping {

    OrgCollegeMapping INSTANCE = Mappers.getMapper(OrgCollegeMapping.class);

    OrgCollege to(OrgCollegeCreate create);

    OrgCollege to(OrgCollegeUpdate update);

    OrgCollegeVo to(OrgCollege college);

    List<OrgCollegeVo> to(List<OrgCollege> colleges);
}
