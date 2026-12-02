package com.ruoyi.sztb.output.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.output.domain.dto.DecisionOrderBo;
import com.ruoyi.sztb.output.domain.dto.DecisionOrderQueryDto;
import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderVo;

/**
 * 决策指令单（表 {@code decision_order}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 decision_order 一个聚合的字段搬运；指令单由审定结论驱动生成
 * （{@code generateByVerdict}）的规则判断留在 Service，不在此处。
 *
 * <p>使用方：{@code DecisionOrderController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface DecisionOrderConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 决策指令单新增/修改入参
     * @return 待落库的指令单实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    DecisionOrder toEntity(DecisionOrderBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 指令单列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    DecisionOrder toQueryEntity(DecisionOrderQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>四个展示名称有意不映射</b>：{@code batchName} / {@code yearName} / {@code majorName} /
     * {@code collegeName} 来自 A 线 {@code eval_batch} / {@code eval_school_year} / {@code org_major} /
     * {@code org_college}，本实体上不存在这些字段，由 Service 在转 VO 后按 ID 批量回填
     * （见 {@code IDecisionOrderService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 指令单实体
     * @return 指令单响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "yearName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "collegeName", ignore = true)
    DecisionOrderVo toVo(DecisionOrder entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * <p>逐元素委托 {@link #toVo(DecisionOrder)}，展示名称同样留空待 Service 回填。
     *
     * @param list 指令单实体列表
     * @return 指令单响应列表
     */
    List<DecisionOrderVo> toVoList(List<DecisionOrder> list);
}
