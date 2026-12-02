package com.ruoyi.sztb.org.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.org.domain.create.DimCourseCreate;
import com.ruoyi.sztb.org.domain.entity.DimCourse;
import com.ruoyi.sztb.org.domain.update.DimCourseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCourseVo;

/**
 * 课程主数据对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping；
 * 审计字段（createBy/createTime/updateBy/updateTime/remark）由实体基类承载，一并映射。
 *
 * @author ocy
 */
@Mapper
public interface DimCourseMapping {

    DimCourseMapping INSTANCE = Mappers.getMapper(DimCourseMapping.class);

    DimCourse to(DimCourseCreate create);

    DimCourse to(DimCourseUpdate update);

    DimCourseVo to(DimCourse dimCourse);

    List<DimCourseVo> to(List<DimCourse> dimCourses);
}
