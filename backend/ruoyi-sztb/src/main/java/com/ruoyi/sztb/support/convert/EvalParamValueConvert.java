package com.ruoyi.sztb.support.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.support.domain.dto.EvalParamValueQueryDto;
import com.ruoyi.sztb.support.domain.entity.EvalParamValue;
import com.ruoyi.sztb.support.domain.vo.EvalParamValueVo;

/**
 * 参数值（表 {@code eval_param_value}）的查询条件 / 实体 / 响应映射
 *
 * <p>版本化聚合：参数值<b>不原地修改</b>——变更时旧版本退役、新版本生效，
 * 因此没有 {@code toEntity(Bo)}；变更入参 {@code ParamValueChangeBo} 由
 * {@code IEvalParamAdminService#changeValue} 直接消费（需生成 {@code paramVersion}、
 * 填 {@code effectiveFrom/effectiveTo}、翻转 {@code isCurrent} 并写变更人/时间/理由），
 * 这些都不是纯字段搬运，故不放进映射接口。
 *
 * <p>查询按 {@code paramKey} + 作用域
 * （{@code yearId} / {@code batchId}）过滤，可用 {@code isCurrent} 只看当前生效版本。
 *
 * <p>使用方：{@code EvalParamController}（参数值列表、版本历史、变更后回显）
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalParamValueConvert
{
    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 参数值列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalParamValue toQueryEntity(EvalParamValueQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p>{@code yearName} / {@code batchName} 这些名称字段来自其它表，
     * 本实体上不存在，由 Service 回填；显式 ignore 以避免假告警。
     *
     * @param entity 参数值实体
     * @return 参数值响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "yearName", ignore = true)
    @Mapping(target = "batchName", ignore = true)
    EvalParamValueVo toVo(EvalParamValue entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * <p>列表与版本历史共用（历史按作用域返回全部版本，排序由 Service 保证）。
     *
     * @param list 参数值实体列表
     * @return 参数值响应列表
     */
    List<EvalParamValueVo> toVoList(List<EvalParamValue> list);
}
