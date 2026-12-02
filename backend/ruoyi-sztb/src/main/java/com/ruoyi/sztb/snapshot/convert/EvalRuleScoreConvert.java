package com.ruoyi.sztb.snapshot.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.snapshot.domain.dto.EvalRuleScoreQueryDto;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.vo.EvalRuleScoreVo;

/**
 * 规则分计算留痕（表 {@code eval_rule_score}）的查询条件 / 实体 / 响应映射
 *
 * <p>只读聚合：规则分由 {@code calcRuleScore} 服务端计算落库（一册只留一条留痕），
 * 外部不提供新增/修改入参，因此只有查询条件转换，没有 {@code toEntity(Bo)}。
 *
 * <p>五维档位（{@code facultyLevel} / {@code courseLevel} /
 * {@code trainingLevel} / {@code enterpriseLevel} / {@code costLevel}）、招生与就业图档位
 * （{@code enrollLevel} / {@code employLevel}）、规则分档位值 {@code ruleLevel}
 * 以及量表与参数版本号（{@code scaleVersion} / {@code paramVersion}）全部由服务端计算写入，入参不带。
 *
 * <p>使用方：{@code EvalVerdictController}（计算规则分、规则分列表）
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalRuleScoreConvert
{
    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 规则分列表查询条件（批次 / 专业 / 提报册）
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalRuleScore toQueryEntity(EvalRuleScoreQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>两个展示名称有意不映射</b>：{@code batchName} / {@code majorName}
     * 来自 A 线 {@code eval_batch} / {@code org_major}，本实体上不存在这些字段，
     * 由 Service 在转 VO 后按 ID 批量回填（见 {@code IEvalVerdictService#fillRuleScoreNames}）。
     * 这些名称字段来自其它表，本实体上不存在，由 Service 回填；显式 ignore 以避免假告警。
     *
     * @param entity 规则分实体
     * @return 规则分响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    EvalRuleScoreVo toVo(EvalRuleScore entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 规则分实体列表
     * @return 规则分响应列表
     */
    List<EvalRuleScoreVo> toVoList(List<EvalRuleScore> list);
}
