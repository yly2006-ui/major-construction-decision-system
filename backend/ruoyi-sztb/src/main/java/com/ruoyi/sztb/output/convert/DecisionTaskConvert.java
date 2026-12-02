package com.ruoyi.sztb.output.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.output.domain.dto.DecisionTaskBo;
import com.ruoyi.sztb.output.domain.dto.DecisionTaskQueryDto;
import com.ruoyi.sztb.output.domain.entity.DecisionTask;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskVo;

/**
 * 决策整改任务（表 {@code decision_task}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 decision_task 一个聚合的字段搬运；任务状态流转、超期判断等规则
 * 留在 {@code IDecisionTaskService}。
 *
 * <p>使用方：{@code DecisionTaskController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface DecisionTaskConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 整改任务新增/修改入参
     * @return 待落库的任务实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    DecisionTask toEntity(DecisionTaskBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 整改任务列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    DecisionTask toQueryEntity(DecisionTaskQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>两个展示名称有意不映射</b>：{@code majorName} / {@code collegeName} 来自 A 线
     * {@code org_major} / {@code org_college}，本实体上不存在这些字段，由 Service 在转 VO 后按 ID
     * 批量回填（见 {@code IDecisionTaskService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 整改任务实体
     * @return 整改任务响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "collegeName", ignore = true)
    DecisionTaskVo toVo(DecisionTask entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * <p>逐元素委托 {@link #toVo(DecisionTask)}，展示名称同样留空待 Service 回填。
     *
     * @param list 整改任务实体列表
     * @return 整改任务响应列表
     */
    List<DecisionTaskVo> toVoList(List<DecisionTask> list);
}
