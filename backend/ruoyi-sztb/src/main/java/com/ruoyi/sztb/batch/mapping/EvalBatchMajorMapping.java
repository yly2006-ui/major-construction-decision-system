package com.ruoyi.sztb.batch.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.batch.domain.create.EvalBatchMajorCreate;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchMajor;
import com.ruoyi.sztb.batch.domain.update.EvalBatchMajorUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchMajorVo;

/**
 * 批次参评专业范围对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping。
 * year_id / college_id 不在 Create 里（由服务层从批次与专业档案冗余带出），
 * 映射时天然为 null，插入前由 service 显式赋值。
 *
 * @author ocy
 */
@Mapper
public interface EvalBatchMajorMapping {

    EvalBatchMajorMapping INSTANCE = Mappers.getMapper(EvalBatchMajorMapping.class);

    EvalBatchMajor to(EvalBatchMajorCreate create);

    EvalBatchMajor to(EvalBatchMajorUpdate update);

    EvalBatchMajorVo to(EvalBatchMajor evalBatchMajor);

    List<EvalBatchMajorVo> to(List<EvalBatchMajor> evalBatchMajors);
}
