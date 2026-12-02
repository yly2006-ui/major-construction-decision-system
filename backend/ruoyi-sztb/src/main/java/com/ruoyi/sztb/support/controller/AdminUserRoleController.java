package com.ruoyi.sztb.support.controller;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.support.domain.vo.UserRoleBindingVo;
import com.ruoyi.sztb.support.service.IUserRoleOverviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户与角色总览（支撑管理）
 *
 * <p>供系统管理员「用户与角色」总览页消费的**只读**聚合查询：
 * 角色卡矩阵（按角色统计人数）、用户 ↔ 角色绑定关系表、角色 → 用户反向统计
 * 三块内容共用本接口，一次取回全量绑定行、前端聚合，保证三处数字同源。
 *
 * <p>用户 / 角色的**写操作**（增删改、分配角色、重置密码）不在本模块，
 * 仍走若依原生 {@code /system/user} / {@code /system/role}——总览只看、不管账。
 *
 * @author yly
 */
@Tag(name = "用户与角色总览", description = "支撑管理 · 角色卡人数 + 用户↔角色绑定关系 + 角色→用户反向统计（只读）")
@RestController
@RequestMapping("/sztb/support/user-role")
public class AdminUserRoleController
{
    @Autowired
    private IUserRoleOverviewService userRoleOverviewService;

    // 角色：系统管理员（eval_admin）—— sztb:userRoleOverview:query；超管直通
    // 行级：全量口径（总览页统计与反向统计都要求全量），不做学院/专业收窄
    @Operation(summary = "用户 ↔ 角色绑定关系全量查询",
            description = "一行 = 一个 (用户, 角色) 组合；一人多角色出多行，前端按 userId 聚合成角色标签组。"
                    + "含 sys_user_ext 学院 / 专业绑定（已回填名称）。"
                    + "超管（admin）无显式授权行，不在结果内——账号全集走若依用户管理。"
                    + "角色卡人数 / 反向统计均由本列表聚合，不要另调其他接口拼数。",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:userRoleOverview:query')")
    @GetMapping("/bindings")
    public R<List<UserRoleBindingVo>> bindings()
    {
        return R.ok(userRoleOverviewService.listBindings());
    }
}
