package com.ruoyi.sztb.fill.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.fill.domain.entity.EvalTimeCost;
import com.ruoyi.sztb.fill.domain.vo.TimeCostVo;

/**
 * 填报耗时埋点对象转换（模块 04 / T04-7）
 *
 * <p>只做 entity → vo，且<b>刻意不映射 createTime / updateTime</b>：
 * 那两列在本表里是审计语义（TimeCostVo 里根本没有对应属性），
 * 前端要看的「开始填 / 首次暂存 / 提交」由 openAt / firstSaveAt / submitAt 三个业务时间给出。
 *
 * <p>入参 TimeCostHeartbeat 携带的是两个增量秒数、不是实体字段，
 * 服务层要按 (submissionId, moduleCode) 取旧行再累加，映射成实体会丢掉累加语义，
 * 故本接口不提供反向方法。
 *
 * @author ocy
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface TimeCostMapping
{
    TimeCostMapping INSTANCE = Mappers.getMapper(TimeCostMapping.class);

    /**
     * 耗时埋点实体转视图对象
     *
     * @param timeCost 耗时埋点实体
     * @return 耗时埋点视图对象（moduleLabel 为空，待服务层回填）
     */
    @Mapping(target = "moduleLabel", ignore = true)
    TimeCostVo toVo(EvalTimeCost timeCost);

    /**
     * 耗时埋点实体列表转视图对象列表
     *
     * @param timeCosts 耗时埋点实体列表
     * @return 耗时埋点视图对象列表
     */
    List<TimeCostVo> toVoList(List<EvalTimeCost> timeCosts);
}
