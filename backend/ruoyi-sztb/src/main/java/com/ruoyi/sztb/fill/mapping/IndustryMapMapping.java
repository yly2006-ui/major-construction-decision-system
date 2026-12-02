package com.ruoyi.sztb.fill.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.vo.IndustryEvidenceVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryMapVo;

/**
 * 产业图挂接与链上证据企业对象转换（模块 04 / T04-2）
 *
 * <p>两个实体各配一对方法：{@code toVo} 单行、{@code toVoList} 列表。
 * 方法名带实体语义（{@code toEvidenceVo}）而不是靠重载：
 * {@code List<IndustryMapVo> toVoList(List<FillIndustryMap>)} 与
 * {@code List<IndustryEvidenceVo> toVoList(List<FillIndustryEvidence>)} 擦除后签名相同，
 * Java 编译期直接冲突，所以列表方法必须换名而不能重载。
 *
 * <p>本接口只做 entity → vo。Create/Update 入参是「补丁」，字段集比实体窄
 * （没有派生列、没有隔离键），映射成实体再 updateById 会把不该动的列刷成 null，
 * 故不提供反向方法，由服务层逐字段装配。
 *
 * <p>chainName / linkName / growthLinkName / schoolPositionList / schoolPositionLabel / evidences 与
 * entName / entRoleLabel 都是服务层 join 产业库、企业库与字典后的派生物，此处显式 ignore。
 *
 * @author ocy
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface IndustryMapMapping
{
    IndustryMapMapping INSTANCE = Mappers.getMapper(IndustryMapMapping.class);

    /**
     * 产业图挂接实体转视图对象
     *
     * @param map 产业图挂接实体
     * @return 产业图挂接视图对象（名称类字段与 evidence 明细为空，待服务层回填）
     */
    @Mapping(target = "chainName", ignore = true)
    @Mapping(target = "linkName", ignore = true)
    @Mapping(target = "growthLinkName", ignore = true)
    @Mapping(target = "schoolPositionList", ignore = true)
    @Mapping(target = "schoolPositionLabel", ignore = true)
    @Mapping(target = "evidences", ignore = true)
    IndustryMapVo toVo(FillIndustryMap map);

    /**
     * 产业图挂接实体列表转视图对象列表
     *
     * @param maps 产业图挂接实体列表
     * @return 产业图挂接视图对象列表
     */
    List<IndustryMapVo> toVoList(List<FillIndustryMap> maps);

    /**
     * 链上证据企业实体转视图对象
     *
     * @param evidence 链上证据企业实体
     * @return 链上证据企业视图对象（entName / entRoleLabel 为空，待服务层回填）
     */
    @Mapping(target = "entName", ignore = true)
    @Mapping(target = "entRoleLabel", ignore = true)
    IndustryEvidenceVo toEvidenceVo(FillIndustryEvidence evidence);

    /**
     * 链上证据企业实体列表转视图对象列表
     *
     * @param evidences 链上证据企业实体列表
     * @return 链上证据企业视图对象列表
     */
    List<IndustryEvidenceVo> toEvidenceVoList(List<FillIndustryEvidence> evidences);
}
