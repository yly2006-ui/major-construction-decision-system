package com.ruoyi.sztb.batch.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.batch.domain.create.EvalBatchCreate;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import com.ruoyi.sztb.batch.domain.update.EvalBatchUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchVo;

/**
 * 评审批次对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping。
 * stage / stage_entered_at / frozen_at / locked_at 都不在 Update 里
 * —— 它们是阶段迁移的产物，由 changeStage 维护，映射时天然为 null。
 *
 * @author ocy
 */
@Mapper
public interface EvalBatchMapping {

    EvalBatchMapping INSTANCE = Mappers.getMapper(EvalBatchMapping.class);

    EvalBatch to(EvalBatchCreate create);

    EvalBatch to(EvalBatchUpdate update);

    EvalBatchVo to(EvalBatch evalBatch);

    List<EvalBatchVo> to(List<EvalBatch> evalBatches);
}
