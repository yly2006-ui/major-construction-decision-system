package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.dto.EvalConflictLogBo;
import com.ruoyi.sztb.expert.domain.dto.EvalConflictLogQueryDto;
import com.ruoyi.sztb.expert.domain.entity.EvalConflictLog;
import com.ruoyi.sztb.expert.domain.vo.EvalConflictLogVo;

/**
 * 利益冲突处置留痕（表 {@code eval_conflict_log}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_conflict_log 一个聚合的字段搬运；处置动作是否合法、
 * 是否触发重派等规则留在 {@code IEvalConflictLogService}。
 *
 * <p>使用方：{@code EvalConflictLogController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalConflictLogConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 冲突留痕新增/修改入参
     * @return 待落库的留痕实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalConflictLog toEntity(EvalConflictLogBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 冲突留痕列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalConflictLog toQueryEntity(EvalConflictLogQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>三个展示名称有意不映射</b>：{@code expertName} / {@code batchName} / {@code majorName}
     * 来自 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} / {@code org_major}，本实体上不存在这些字段，
     * 由 Service 在转 VO 后按 ID 批量回填（见 {@code IEvalConflictLogService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 冲突留痕实体
     * @return 冲突留痕响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "expertName", ignore = true)
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "matchedEntName", ignore = true)
    EvalConflictLogVo toVo(EvalConflictLog entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 冲突留痕实体列表
     * @return 冲突留痕响应列表
     */
    List<EvalConflictLogVo> toVoList(List<EvalConflictLog> list);
}
