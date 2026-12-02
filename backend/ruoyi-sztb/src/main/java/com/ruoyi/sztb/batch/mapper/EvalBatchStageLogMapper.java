package com.ruoyi.sztb.batch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchStageLog;
import org.springframework.stereotype.Repository;

/**
 * 批次阶段迁移留痕 Mapper
 *
 * 本表只可追加，查询走 LambdaQueryWrapper（按 batchId 过滤 + operateTime 倒序），
 * 无需自定义 SQL，故没有配套 XML。
 *
 * @author ocy
 */
@Repository
public interface EvalBatchStageLogMapper extends BaseMapper<EvalBatchStageLog>
{
}
