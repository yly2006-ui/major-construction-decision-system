package com.ruoyi.sztb.org.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.DimChainApply;
import org.springframework.stereotype.Repository;

/**
 * 产业链新增申请单 Mapper
 *
 * 列表过滤（申请状态/发起专业/链名）由服务层用 Wrappers 拼装，无需额外 SQL。
 *
 * @author ocy
 */
@Repository
public interface DimChainApplyMapper extends BaseMapper<DimChainApply>
{
}
