package com.ruoyi.sztb.fill.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.fill.domain.entity.FillPostCourseMap;
import com.ruoyi.sztb.fill.domain.vo.PostCourseMapVo;

/**
 * 岗位→能力点→课程三级映射对象转换（模块 04 / T04-5）
 *
 * <p>只做 entity → vo。Create/Update 入参不含 isGapFlag（派生列）与 submissionId / postId / capId
 * 这类归属键，直接映射成实体再落库会把派生列刷成 null，所以反向转换交给服务层逐字段装配。
 *
 * <p>capName / courseName 是主数据的当前名（要现查能力点库与课程库），
 * supportLevelLabel 是字典翻译，三者都由服务层回填，此处显式 ignore；
 * capNameSnap / courseNameSnap 是实体自己的快照列，照常映射。
 *
 * @author ocy
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PostCourseMapMapping
{
    PostCourseMapMapping INSTANCE = Mappers.getMapper(PostCourseMapMapping.class);

    /**
     * 三级映射实体转视图对象
     *
     * @param map 三级映射实体
     * @return 三级映射视图对象（capName / courseName / supportLevelLabel 为空，待服务层回填）
     */
    @Mapping(target = "capName", ignore = true)
    @Mapping(target = "courseName", ignore = true)
    @Mapping(target = "supportLevelLabel", ignore = true)
    PostCourseMapVo toVo(FillPostCourseMap map);

    /**
     * 三级映射实体列表转视图对象列表
     *
     * @param maps 三级映射实体列表
     * @return 三级映射视图对象列表
     */
    List<PostCourseMapVo> toVoList(List<FillPostCourseMap> maps);
}
