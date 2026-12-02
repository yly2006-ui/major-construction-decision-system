package com.ruoyi.sztb.imp.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.imp.domain.entity.ImpRowData;
import com.ruoyi.sztb.imp.domain.vo.ImpRowDataVo;

/**
 * 导入指标明细对象转换
 *
 * 只读聚合：行数据由导入引擎产生，没有对外的新增/修改入参，故只有输出方向的方法。
 *
 * <p>{@code unmappedTargetPolicy = IGNORE}：{@code ImpRowDataVo.indicatorName} 是
 * 服务层按 indicator_id 回填的展示字段，实体上没有对应属性，不该让 MapStruct 报未映射。
 *
 * @author ocy
 */
@Mapper(unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ImpRowDataMapping {

    ImpRowDataMapping INSTANCE = Mappers.getMapper(ImpRowDataMapping.class);

    ImpRowDataVo to(ImpRowData impRowData);

    List<ImpRowDataVo> to(List<ImpRowData> impRowDataList);
}
