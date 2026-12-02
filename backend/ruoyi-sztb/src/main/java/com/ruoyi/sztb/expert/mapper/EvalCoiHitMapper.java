package com.ruoyi.sztb.expert.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiHit;

/**
 * COI 命中明细 Mapper
 *
 * 明细随问卷一起维护：修改问卷时整体重建，删除问卷时级联删除。
 *
 * @author yly
 */
public interface EvalCoiHitMapper extends BaseMapper<EvalCoiHit>
{
}
