package com.ruoyi.sztb.snapshot.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.snapshot.domain.dto.EvalVerdictBo;
import com.ruoyi.sztb.snapshot.domain.dto.EvalVerdictQueryDto;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictVo;

/**
 * 审定结论（表 {@code eval_verdict}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_verdict 一个聚合的字段搬运；加权汇总、按分界线划三类、
 * 双闸门（college → office）流转与调整类别必填理由等规则留在 Service。
 *
 * <p>加权依据与结论字段——{@code ruleLevel}（规则分档位）、
 * {@code expertAvgLevel}（专家均分档位）、{@code weightedScore}（加权分）、{@code sysSuggest} /
 * {@code sysSuggestReason}（系统建议与理由）、越级命中（{@code l1Hit}~{@code l3Category}）
 * 以及 {@code finalCategory} / {@code adjustReason}（审定后回写）——均由服务端计算或回写，入参不带。
 *
 * <p>展示名称（{@code batchName} / {@code majorName} / {@code collegeName}）不在本实体上，
 * 来自 A 线组织与批次表，由 Service 批量回填，详见 {@code toVo} 的方法说明。
 *
 * <p>使用方：{@code EvalVerdictController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalVerdictConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 审定记录新增/修改入参
     * @return 待落库的审定实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalVerdict toEntity(EvalVerdictBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 审定记录列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalVerdict toQueryEntity(EvalVerdictQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>三个展示名称有意不映射</b>：{@code batchName} / {@code majorName} / {@code collegeName}
     * 来自 A 线 {@code eval_batch} / {@code org_major} / {@code org_college}，本实体上不存在这些字段，
     * 由 Service 在转 VO 后按 ID 批量回填（见 {@code IEvalVerdictService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 审定实体（含加权分依据、系统建议类别与最终类别）
     * @return 审定响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "collegeName", ignore = true)
    @Mapping(target = "yearName", ignore = true)
    EvalVerdictVo toVo(EvalVerdict entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * <p>逐元素委托 {@link #toVo(EvalVerdict)}，展示名称同样留空待 Service 回填。
     *
     * @param list 审定实体列表
     * @return 审定响应列表
     */
    List<EvalVerdictVo> toVoList(List<EvalVerdict> list);
}
