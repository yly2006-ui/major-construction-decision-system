package com.ruoyi.sztb.fill.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.domain.vo.PostEnterpriseVo;
import com.ruoyi.sztb.fill.domain.vo.PostMapVo;

/**
 * 岗位图核心岗位与样本企业对象转换（模块 04 / T04-3）
 *
 * <p>与 IndustryMapMapping 同构：两个实体各配 {@code toVo} / {@code toVoList}，
 * 并靠实体语义后缀（{@code toEnterpriseVo} / {@code toEnterpriseVoList}）避开擦除冲突。
 *
 * <p>PostMapVo 的 sourceFlagList 是「把逗号分隔的 sourceFlags 拆成数组」的派生物，
 * 不是实体列，此处显式 ignore；同理 chainName / linkName / eduReqLabel / enterprises
 * 与 PostEnterpriseVo 的 entName 都要服务层回填。
 *
 * <p>三个派生标记列（sourceEnoughFlag / sampleOkFlag / eduWarnFlag / biasWarnFlag）
 * 虽然是实体列，但由服务层在样本企业增删后同事务回填，本接口照常映射它们、不做特殊处理。
 *
 * @author ocy
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface PostMapMapping
{
    PostMapMapping INSTANCE = Mappers.getMapper(PostMapMapping.class);

    /**
     * 核心岗位实体转视图对象
     *
     * @param map 核心岗位实体
     * @return 核心岗位视图对象（名称类字段、来源数组与样本企业明细为空，待服务层回填）
     */
    @Mapping(target = "chainName", ignore = true)
    @Mapping(target = "linkName", ignore = true)
    @Mapping(target = "eduReqLabel", ignore = true)
    @Mapping(target = "sourceFlagList", ignore = true)
    @Mapping(target = "enterprises", ignore = true)
    PostMapVo toVo(FillPostMap map);

    /**
     * 核心岗位实体列表转视图对象列表
     *
     * @param maps 核心岗位实体列表
     * @return 核心岗位视图对象列表
     */
    List<PostMapVo> toVoList(List<FillPostMap> maps);

    /**
     * 样本企业实体转视图对象
     *
     * @param enterprise 样本企业实体
     * @return 样本企业视图对象（entName 为空，待服务层回填）
     */
    @Mapping(target = "entName", ignore = true)
    PostEnterpriseVo toEnterpriseVo(FillPostEnterprise enterprise);

    /**
     * 样本企业实体列表转视图对象列表
     *
     * @param enterprises 样本企业实体列表
     * @return 样本企业视图对象列表
     */
    List<PostEnterpriseVo> toEnterpriseVoList(List<FillPostEnterprise> enterprises);
}
