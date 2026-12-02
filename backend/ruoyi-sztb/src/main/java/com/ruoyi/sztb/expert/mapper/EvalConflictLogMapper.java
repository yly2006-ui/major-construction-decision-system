package com.ruoyi.sztb.expert.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalConflictLog;

/**
 * 冲突匹配与处置日志 Mapper
 *
 * 本表为只追加的证据表，业务层不提供修改与删除入口。
 *
 * @author yly
 */
public interface EvalConflictLogMapper extends BaseMapper<EvalConflictLog>
{
}
