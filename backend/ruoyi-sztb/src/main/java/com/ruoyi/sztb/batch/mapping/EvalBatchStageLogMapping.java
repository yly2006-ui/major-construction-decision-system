package com.ruoyi.sztb.batch.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchStageLog;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageLogVo;

/**
 * 批次阶段迁移留痕对象转换
 *
 * 只有实体 → Vo 一个方向：本表只可追加，没有 Create/Update 入参。
 *
 * @author ocy
 */
@Mapper
public interface EvalBatchStageLogMapping {

    EvalBatchStageLogMapping INSTANCE = Mappers.getMapper(EvalBatchStageLogMapping.class);

    EvalBatchStageLogVo to(EvalBatchStageLog evalBatchStageLog);

    List<EvalBatchStageLogVo> to(List<EvalBatchStageLog> evalBatchStageLogs);
}
