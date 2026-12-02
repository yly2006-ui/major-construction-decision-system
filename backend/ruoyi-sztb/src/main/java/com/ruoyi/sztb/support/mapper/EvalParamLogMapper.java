package com.ruoyi.sztb.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.support.domain.entity.EvalParamLog;

/**
 * 参数变更历史 Mapper
 *
 * 变更历史是参数可复算的依据，只追加不修改，因此不提供更新与删除入口。
 *
 * @author yly
 */
public interface EvalParamLogMapper extends BaseMapper<EvalParamLog>
{
}
