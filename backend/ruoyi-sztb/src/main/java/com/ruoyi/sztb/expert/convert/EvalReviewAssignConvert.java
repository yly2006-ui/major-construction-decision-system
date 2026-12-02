package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.dto.EvalReviewAssignBo;
import com.ruoyi.sztb.expert.domain.dto.EvalReviewAssignQueryDto;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignVo;

/**
 * 专家分配（表 {@code eval_review_assign}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_review_assign 一个聚合的字段搬运；分配状态流转、
 * COI 命中后转重派等规则留在 {@code IEvalReviewAssignService}。
 *
 * <p>使用方：{@code EvalReviewAssignController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalReviewAssignConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 专家分配新增/修改入参
     * @return 待落库的分配实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalReviewAssign toEntity(EvalReviewAssignBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 分配列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalReviewAssign toQueryEntity(EvalReviewAssignQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>四个展示名称有意不映射</b>：{@code expertName} / {@code batchName} / {@code majorName} /
     * {@code collegeName} 来自 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} /
     * {@code org_major} / {@code org_college}，本实体上不存在这些字段，由 Service 在转 VO 后按 ID
     * 批量回填（见 {@code IEvalReviewAssignService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 分配实体
     * @return 分配响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "expertName", ignore = true)
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "collegeName", ignore = true)
    @Mapping(target = "scoreOverall", ignore = true)
    @Mapping(target = "conflictReason", ignore = true)
    EvalReviewAssignVo toVo(EvalReviewAssign entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 分配实体列表
     * @return 分配响应列表
     */
    @Mapping(target = "expertName", ignore = true)
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "collegeName", ignore = true)
    @Mapping(target = "scoreOverall", ignore = true)
    @Mapping(target = "conflictReason", ignore = true)
    List<EvalReviewAssignVo> toVoList(List<EvalReviewAssign> list);
}
