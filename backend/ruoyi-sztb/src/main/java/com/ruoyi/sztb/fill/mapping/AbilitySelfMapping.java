package com.ruoyi.sztb.fill.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;

/**
 * 能力表五维自评对象转换（模块 04 / T04-4）
 *
 * <p>只做 entity → vo。入参 AbilitySelfItem 不带 submissionId
 * （它由外层的 AbilitySelfBatchUpdate 携带并回填），映射成实体会漏掉隔离键，
 * 故不在本接口提供反向方法。
 *
 * <p>dimLabel 是字典翻译出来的派生物，由服务层回填，此处显式 ignore；
 * sysTipFlag / sysTipText / confirmFlag 是实体列（服务端派生后落库），照常映射。
 *
 * @author ocy
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AbilitySelfMapping
{
    AbilitySelfMapping INSTANCE = Mappers.getMapper(AbilitySelfMapping.class);

    /**
     * 能力表自评实体转视图对象
     *
     * @param ability 能力表自评实体
     * @return 能力表自评视图对象（dimLabel 为空，待服务层回填）
     */
    @Mapping(target = "dimLabel", ignore = true)
    AbilitySelfVo toVo(FillAbilitySelf ability);

    /**
     * 能力表自评实体列表转视图对象列表
     *
     * @param abilities 能力表自评实体列表
     * @return 能力表自评视图对象列表
     */
    List<AbilitySelfVo> toVoList(List<FillAbilitySelf> abilities);
}
