package com.ruoyi.sztb.support.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.support.domain.dto.UserMajorBindBo;
import com.ruoyi.sztb.support.domain.vo.UserMajorBindVo;
import com.ruoyi.sztb.support.service.IUserMajorBindService;

/**
 * 专业负责人绑定（账号 → 专业）
 *
 * <p>补的是若依原生建号缺口：{@code POST /system/user} 只写 {@code sys_user} /
 * {@code sys_user_post} / {@code sys_user_role}，{@code SysUser} 实体里没有专业字段，
 * 页面上能选的「部门」是学院不是专业。所以建号仍走若依，<b>绑专业走本接口</b>。
 *
 * <p><b>为什么单独一个控制器、不挂进 {@code AdminUserRoleController}</b>：那个类明确声明自己是
 * 「<b>只读</b>聚合查询」「用户/角色的写操作不在本模块，仍走若依原生」。
 * 它是读侧的口径，本类是写侧，权限码也分开（2102 查询 / 2103 绑定）。
 *
 * <p>前端调用顺序：若依用户页建号（选学院部门） → 本接口绑专业。
 *
 * @author ocy
 */
@Tag(name = "专业负责人绑定", description = "给已建账号绑定/改绑专业（写入 sys_user_ext，是模块 03/04 行级判权的输入）")
@RestController
@RequestMapping("/sztb/support/user")
public class UserMajorBindController extends BaseController
{
    @Autowired
    private IUserMajorBindService userMajorBindService;

    // 角色：教务处（academic）—— sztb:userMajor:bind；超管直通（专业负责人自己/学院管理员/校领导都没有）
    // 行级：本接口不读绑定做收窄（它本身就是写绑定的那个），收窄对象是 userId —— 见下方说明
    @Operation(summary = "绑定/改绑专业",
            description = "首绑与改绑同一个接口（sys_user_ext.user_id 是主键，天然 upsert），重复绑同一专业幂等成功。"
                    + "学院不收，由所选专业反推（college_id 是冗余列、不参与判权）。"
                    + "同事务确保 major_leader 角色已授，避免出现「有角色没绑定」→ 判成 unrestricted → 全校可见。"
                    + "该账号已有其他业务身份（评审专家/学院管理员等）时拒绝，不覆盖既有绑定。"
                    + "本接口不提供解绑：置空 major_id 会把账号提权成全校可见，离职请走若依停用。",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:userMajor:bind')")
    @Log(title = "专业负责人绑定", businessType = BusinessType.UPDATE)
    @PostMapping("/{userId}/major-bind")
    public R<UserMajorBindVo> bindMajor(
            @Parameter(description = "用户ID（sys_user.user_id）") @PathVariable Long userId,
            @RequestBody @Validated UserMajorBindBo bo)
    {
        return R.ok(userMajorBindService.bindMajor(userId, bo.getMajorId()), "绑定成功");
    }
}
