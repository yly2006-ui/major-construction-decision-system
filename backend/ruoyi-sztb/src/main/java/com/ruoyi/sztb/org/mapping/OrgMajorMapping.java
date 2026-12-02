package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.OrgMajorCreate;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.domain.update.OrgMajorUpdate;
import com.ruoyi.sztb.org.domain.vo.MajorOptionVo;
import com.ruoyi.sztb.org.domain.vo.OrgMajorVo;

/**
 * 专业档案对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface OrgMajorMapping {

    OrgMajorMapping INSTANCE = Mappers.getMapper(OrgMajorMapping.class);

    OrgMajor to(OrgMajorCreate create);

    OrgMajor to(OrgMajorUpdate update);

    OrgMajorVo to(OrgMajor orgMajor);

    List<OrgMajorVo> to(List<OrgMajor> orgMajors);

    /** 专业下拉选项（只映射 value/label/学院三项，招生完成率那类展示字段不在其中） */
    MajorOptionVo toOption(OrgMajor orgMajor);

    List<MajorOptionVo> toOptions(List<OrgMajor> orgMajors);
}
