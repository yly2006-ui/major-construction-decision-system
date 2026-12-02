package com.ruoyi.sztb.batch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchStageApply;
import org.springframework.stereotype.Repository;

/**
 * 批次阶段逆向迁移申请单 Mapper
 *
 * 本表只可追加，查询走 LambdaQueryWrapper（待办：approve_user_id + status=pending），
 * 无需自定义 SQL，故没有配套 XML。
 *
 * @author ocy
 */
@Repository
public interface EvalBatchStageApplyMapper extends BaseMapper<EvalBatchStageApply>
{
}
