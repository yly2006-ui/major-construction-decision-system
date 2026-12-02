package com.ruoyi.sztb.imp.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.imp.domain.entity.ImpErrorRow;
import com.ruoyi.sztb.imp.domain.vo.ImpErrorRowVo;

/**
 * 导入失败行对象转换
 *
 * 只读聚合：失败行由校验引擎写入，只可追加，没有对外的新增/修改入参。
 *
 * 注意 createTime 有意不映射 —— 它是本表唯一的审计列，按全项目查询 VO 的统一口径
 * 不对外下发，ImpErrorRowVo 里没有这个字段，MapStruct 不会因此报错。
 *
 * @author ocy
 */
@Mapper
public interface ImpErrorRowMapping {

    ImpErrorRowMapping INSTANCE = Mappers.getMapper(ImpErrorRowMapping.class);

    ImpErrorRowVo to(ImpErrorRow impErrorRow);

    List<ImpErrorRowVo> to(List<ImpErrorRow> impErrorRows);
}
