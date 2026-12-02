package com.ruoyi.sztb.support.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.support.domain.dto.EvalParamDefBo;
import com.ruoyi.sztb.support.domain.dto.EvalParamDefQueryDto;
import com.ruoyi.sztb.support.domain.entity.EvalParamDef;
import com.ruoyi.sztb.support.domain.vo.EvalParamDefVo;

/**
 * 参数定义（表 {@code eval_param_def}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只做 eval_param_def 一个聚合的字段搬运；参数键全局唯一校验、
 * 参数组与值类型是否在字典内、被参数值/历史引用时禁止删除等规则留在 Service。
 *
 * <p><b>参数键 {@code paramKey} 只在新增时允许携带，
 * 修改时被服务端忽略</b>（被参数值与变更历史引用，不可改）——该约束落在 Service，
 * 映射层按字段名照常搬运，不做差异处理。
 *
 * <p>使用方：{@code EvalParamController}（参数定义增删改查）
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface EvalParamDefConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * @param bo 参数定义新增/修改入参
     * @return 待落库的参数定义实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalParamDef toEntity(EvalParamDefBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * <p>条件字段为 paramKey / paramName（模糊）与 paramGroup / status（精确）。
     *
     * @param query 参数定义列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    EvalParamDef toQueryEntity(EvalParamDefQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * @param entity 参数定义实体
     * @return 参数定义响应
     */
    EvalParamDefVo toVo(EvalParamDef entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 参数定义实体列表
     * @return 参数定义响应列表
     */
    List<EvalParamDefVo> toVoList(List<EvalParamDef> list);
}
