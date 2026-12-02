package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.dto.EvalCoiSurveyBo;
import com.ruoyi.sztb.expert.domain.dto.EvalCoiSurveyQueryDto;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiSurveyVo;

/**
 * COI 回避问卷（表 {@code eval_coi_survey}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_coi_survey 一个聚合的字段搬运；问卷四项强制是否填全、
 * 提交后是否可改等规则留在 {@code IEvalCoiSurveyService}。
 *
 * <p>{@code hits}（下挂比对命中明细，实体上标注
 * {@code @TableField(exist = false)}）属本聚合的一部分，随问卷一并搬运；它的
 * 「实体 → 响应」跨聚合映射交给 {@link EvalCoiHitConvert}（见注解上的 {@code uses}），
 * 不在本接口重复生成映射代码。
 *
 * <p>使用方：{@code EvalCoiSurveyController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class, uses = EvalCoiHitConvert.class)
public interface EvalCoiSurveyConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 问卷新增/修改入参
     * @return 待落库的问卷实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalCoiSurvey toEntity(EvalCoiSurveyBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 问卷列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalCoiSurvey toQueryEntity(EvalCoiSurveyQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>三个展示名称有意不映射</b>：{@code expertName} / {@code batchName} / {@code majorName}
     * 来自 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} / {@code org_major}，本实体上不存在这些字段，
     * 由 Service 在转 VO 后按 ID 批量回填（见 {@code IEvalCoiSurveyService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 问卷实体
     * @return 问卷响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "expertName", ignore = true)
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    EvalCoiSurveyVo toVo(EvalCoiSurvey entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 问卷实体列表
     * @return 问卷响应列表
     */
    List<EvalCoiSurveyVo> toVoList(List<EvalCoiSurvey> list);
}
