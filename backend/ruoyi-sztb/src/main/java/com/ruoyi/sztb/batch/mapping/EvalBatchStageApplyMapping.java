package com.ruoyi.sztb.batch.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchStageApply;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageApplyVo;

/**
 * 批次阶段逆向迁移申请单对象转换
 *
 * 只有实体 → Vo 一个方向：申请单没有 Create/Update 的实体回填需求
 * （Create/Audit 都是独立 DTO，字段由服务层逐项 set 到实体上）。
 *
 * @author ocy
 */
@Mapper
public interface EvalBatchStageApplyMapping {

    EvalBatchStageApplyMapping INSTANCE = Mappers.getMapper(EvalBatchStageApplyMapping.class);

    EvalBatchStageApplyVo to(EvalBatchStageApply apply);

    List<EvalBatchStageApplyVo> to(List<EvalBatchStageApply> applies);
}
