package com.ruoyi.sztb.expert.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertBo;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertQueryDto;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertVo;

/**
 * 专家库（表 {@code eval_expert}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_expert 一个聚合的字段搬运；专家编码查重、状态校验、
 * 建号联动等规则留在 {@code IEvalExpertService}。
 *
 * <p>实体与 Bo/VO 字段名一致，全部按名自动映射。
 *
 * <p>使用方：{@code EvalExpertController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalExpertConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * <p>主键 expertId 允许为空：新增由 MP 自增，修改由入参携带。
     *
     * @param bo 专家新增/修改入参
     * @return 待落库的专家实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalExpert toEntity(EvalExpertBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * <p>仅作为 MP 的 WHERE 条件载体，不落库。
     *
     * @param query 专家列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalExpert toQueryEntity(EvalExpertQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p>relationCount / enterpriseNames / coiStatus 是页面所需的三个派生列
     * （COI 关系数 / 挂靠企业 / COI 状态），由 Service 批量富化，不来自实体。
     *
     * @param entity 专家实体
     * @return 专家响应
     */
    @Mapping(target = "relationCount", ignore = true)
    @Mapping(target = "enterpriseNames", ignore = true)
    @Mapping(target = "coiStatus", ignore = true)
    EvalExpertVo toVo(EvalExpert entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 专家实体列表
     * @return 专家响应列表
     */
    @Mapping(target = "relationCount", ignore = true)
    @Mapping(target = "enterpriseNames", ignore = true)
    @Mapping(target = "coiStatus", ignore = true)
    List<EvalExpertVo> toVoList(List<EvalExpert> list);
}
