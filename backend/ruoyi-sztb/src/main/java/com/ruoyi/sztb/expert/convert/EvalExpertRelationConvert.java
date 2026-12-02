package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertRelationBo;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertRelationQueryDto;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertRelationVo;

/**
 * 专家关联关系（表 {@code eval_expert_relation}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_expert_relation 一个聚合的字段搬运；关联类型是否合法、
 * 同一专家是否重复关联等规则留在 {@code IEvalExpertRelationService}。
 *
 * <p>使用方：{@code EvalExpertRelationController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalExpertRelationConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 专家关系新增/修改入参
     * @return 待落库的关系实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalExpertRelation toEntity(EvalExpertRelationBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 专家关系列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalExpertRelation toQueryEntity(EvalExpertRelationQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>展示名称有意不映射</b>：{@code expertName} 来自 B 线 {@code eval_expert}，
     * 本实体上不存在该字段，由 Service 在转 VO 后按 ID 批量回填
     * （见 {@code IEvalExpertRelationService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 专家关系实体
     * @return 专家关系响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "expertCode", ignore = true)
    @Mapping(target = "expertName", ignore = true)
    @Mapping(target = "entName", ignore = true)
    EvalExpertRelationVo toVo(EvalExpertRelation entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 专家关系实体列表
     * @return 专家关系响应列表
     */
    List<EvalExpertRelationVo> toVoList(List<EvalExpertRelation> list);
}
