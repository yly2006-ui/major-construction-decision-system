package com.ruoyi.sztb.support.service;

import com.ruoyi.sztb.support.domain.vo.UserRoleBindingVo;
import java.util.List;

/**
 * 用户与角色总览服务（支撑管理）
 *
 * <p>为「用户与角色」总览页提供**只读**的绑定关系数据：
 * 角色卡人数统计、用户 ↔ 角色绑定关系表、角色 → 用户反向统计
 * 三块内容共用同一份底数，一次取回、前端聚合，避免三套查询口径漂移。
 *
 * @author yly
 */
public interface IUserRoleOverviewService
{
    /**
     * 查全部用户 × 角色绑定行
     *
     * <p>一行 = 一个 (用户, 角色) 组合；一人多角色出多行。
     * 学院 / 专业绑定（{@code sys_user_ext}）已回填名称。
     *
     * @return 绑定关系行列表；无显式授权时返回空列表（不是 null）
     */
    List<UserRoleBindingVo> listBindings();
}
