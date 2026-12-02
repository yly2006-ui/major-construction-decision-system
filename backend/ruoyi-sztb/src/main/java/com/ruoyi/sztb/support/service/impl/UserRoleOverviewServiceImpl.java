package com.ruoyi.sztb.support.service.impl;

import com.ruoyi.sztb.support.domain.vo.UserRoleBindingVo;
import com.ruoyi.sztb.support.mapper.UserRoleBindingMapper;
import com.ruoyi.sztb.support.service.IUserRoleOverviewService;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

/**
 * 用户与角色总览服务实现（支撑管理）
 *
 * <p>纯只读透传：总览页三块内容（角色卡 / 绑定关系表 / 反向统计）共用
 * 同一条绑定关系查询，聚合一律在前端做，服务端不做二次加工。
 *
 * @author yly
 */
@Service
@Slf4j
public class UserRoleOverviewServiceImpl implements IUserRoleOverviewService
{
    @Autowired
    private UserRoleBindingMapper userRoleBindingMapper;

    @Override
    public List<UserRoleBindingVo> listBindings()
    {
        return userRoleBindingMapper.listBindings();
    }
}
