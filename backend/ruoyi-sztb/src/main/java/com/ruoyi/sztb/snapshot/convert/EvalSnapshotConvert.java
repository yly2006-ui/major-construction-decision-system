package com.ruoyi.sztb.snapshot.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.snapshot.domain.dto.EvalSnapshotBo;
import com.ruoyi.sztb.snapshot.domain.dto.EvalSnapshotQueryDto;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.vo.EvalSnapshotVo;

/**
 * 填报快照（表 {@code eval_snapshot}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_snapshot 一个聚合的字段搬运；冻结/解冻（freeze/unfreeze）
 * 的版本递进与内容快照生成规则留在 {@code IEvalSnapshotService}。
 *
 * <p>使用方：{@code EvalSnapshotController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalSnapshotConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 快照新增/修改入参
     * @return 待落库的快照实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalSnapshot toEntity(EvalSnapshotBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 快照列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalSnapshot toQueryEntity(EvalSnapshotQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p>{@code batchName} / {@code yearName} / {@code majorName} 这些名称字段来自其它表，
     * 本实体上不存在，由 Service 回填；显式 ignore 以避免假告警。
     *
     * @param entity 快照实体
     * @return 快照响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "yearName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    EvalSnapshotVo toVo(EvalSnapshot entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 快照实体列表
     * @return 快照响应列表
     */
    List<EvalSnapshotVo> toVoList(List<EvalSnapshot> list);
}
