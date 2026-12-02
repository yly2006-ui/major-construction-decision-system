package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.dto.EvalScoreBo;
import com.ruoyi.sztb.expert.domain.dto.EvalScoreQueryDto;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.expert.domain.vo.EvalScoreVo;

/**
 * 专家评分（表 {@code eval_score}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_score 一个聚合的字段搬运；评语字数下限、引用页码、
 * 五维锚点评分、材料不完整页面提醒（不限制结论类别）等业务规则留在 {@code IEvalScoreService}。
 *
 * <p>几处需留意的字段：
 * <ul>
 *   <li>{@code totalLevel}（五维汇总档位）、{@code scoreStatus} / {@code submitTime}（提交动作写入）、
 *       {@code isOutlierFlag} / {@code outlierZ}（离群标记，预留字段）由服务端维护。</li>
 *   <li>{@code dims}（下挂五维明细）在实体上标注了 {@code @TableField(exist = false)}，
 *       不是本表列，但属于本聚合的一部分，故随主表一并搬运，写库时由 Service 拆开单独落
 *       {@code eval_score_dim}。</li>
 *   <li>{@code dims} 的「实体 → 响应」<b>不在本接口重复生成映射代码</b>：实体侧是
 *       {@code List<EvalScoreDim>}、响应侧是 {@code List<EvalScoreDimVo>}，跨聚合的那一段
 *       交给 {@link EvalScoreDimConvert}（见注解上的 {@code uses}），保证每个聚合的字段映射
 *       只有一份。拆分转换层前它靠「同一个大接口里的 toVo 重载」隐式生效，接口拆开后
 *       必须显式声明，否则 MapStruct 会在本类里另生成一份重复的子映射方法。</li>
 * </ul>
 *
 * <p>使用方：{@code EvalScoreController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class, uses = EvalScoreDimConvert.class)
public interface EvalScoreConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 评分新增/修改入参
     * @return 待落库的评分实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalScore toEntity(EvalScoreBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 评分列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalScore toQueryEntity(EvalScoreQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>三个展示名称有意不映射</b>：{@code expertName} / {@code batchName} / {@code majorName}
     * 来自 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} / {@code org_major}，本实体上不存在这些字段，
     * 由 Service 在转 VO 后按 ID 批量回填（见 {@code IEvalScoreService#fillDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 评分实体
     * @return 评分响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "expertName", ignore = true)
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    EvalScoreVo toVo(EvalScore entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 评分实体列表
     * @return 评分响应列表
     */
    List<EvalScoreVo> toVoList(List<EvalScore> list);
}
