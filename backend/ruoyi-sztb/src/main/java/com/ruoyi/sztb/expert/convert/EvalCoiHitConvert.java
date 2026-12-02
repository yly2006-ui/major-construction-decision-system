package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiHit;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiHitVo;

/**
 * COI 命中明细（表 {@code eval_coi_hit}）的实体 / 响应映射
 *
 * <p>无独立端点、也不单独收增改入参：命中明细随回避问卷一起提交（{@code EvalCoiSurveyBo.hits}），
 * 由 {@code EvalCoiSurveyServiceImpl} 的问卷保存链路先删后插落库；比对动作
 * {@code EvalCoiMatchServiceImpl} 是纯只读计算（只查不改），不写本表。
 * 因此本接口只有输出方向的方法。
 *
 * <p>本接口没有独立端点，但<b>不是死代码</b>：
 * {@link EvalCoiSurveyConvert} 通过 {@code uses = EvalCoiHitConvert.class} 引用本接口，
 * 把 {@code EvalCoiSurveyVo.hits}（{@code List<EvalCoiHit>} → {@code List<EvalCoiHitVo>}）
 * 这一段跨聚合映射接过来，保证命中明细的字段映射在本项目里只有一份。
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalCoiHitConvert
{
    /**
     * 输出路径：实体 → 响应
     *
     * <p>{@code matchedEntName} 来自共享企业库，本实体上不存在该字段，由
     * {@code EvalCoiSurveyServiceImpl#fillDisplayNames} 随问卷一起批量回填，
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity COI 命中实体
     * @return COI 命中响应
     */
    @Mapping(target = "matchedEntName", ignore = true)
    EvalCoiHitVo toVo(EvalCoiHit entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list COI 命中实体列表
     * @return COI 命中响应列表
     */
    List<EvalCoiHitVo> toVoList(List<EvalCoiHit> list);
}
