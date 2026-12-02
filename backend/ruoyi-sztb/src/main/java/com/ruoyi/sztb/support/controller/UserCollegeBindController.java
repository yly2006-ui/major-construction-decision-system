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
import com.ruoyi.sztb.support.domain.dto.UserCollegeBindBo;
import com.ruoyi.sztb.support.domain.vo.UserCollegeBindVo;
import com.ruoyi.sztb.support.service.IUserCollegeBindService;

/**
 * 学院管理员绑定（账号 → 学院）
 *
 * <p>补的是若依原生建号的另一半缺口：{@code POST /system/user} 只写 {@code sys_user}
 * 一侧（页面上的「部门」下拉），业务侧 {@code sys_user_ext.college_id} 无人写。
 * 判权只认后者，所以「部门选对了」并不等于「绑上学院了」。
 *
 * <p>本接口把两者一次写完：学院是主数据，部门由 {@code org_college.dept_id} 反推，
 * 前端只选学院、不选部门。
 *
 * <p><b>与 {@code UserMajorBindController} 的关系</b>：两个接口是对称的写侧——
 * 那个绑专业（限专业负责人），本接口绑学院（限学院管理员），权限码也各有一条
 * （2103 {@code sztb:userMajor:bind} / 2104 {@code sztb:userCollege:bind}）。
 * 页面上的操作顺序：若依用户页建号 → 本接口绑学院（专业负责人则走那个接口绑专业）。
 *
 * @author ocy
 */
@Tag(name = "学院管理员绑定", description = "给已建账号绑定/改绑学院，同时联动若依部门（写入 sys_user_ext + sys_user）")
@RestController
@RequestMapping("/sztb/support/user")
public class UserCollegeBindController extends BaseController
{
    @Autowired
    private IUserCollegeBindService userCollegeBindService;

    // 角色：教务处（academic）—— sztb:userCollege:bind；超管直通（学院管理员自己/专业负责人/校领导都没有）
    // 行级：本接口不读绑定做收窄（它本身就是写绑定的那个），收窄对象是 userId —— 见下方说明
    @Operation(summary = "绑定/改绑学院",
            description = "首绑与改绑同一个接口（sys_user_ext.user_id 是主键，天然 upsert），重复绑同一学院幂等成功。"
                    + "部门不收，由所选学院反推（org_college.dept_id），并联动写入 sys_user.dept_id —— "
                    + "改完部门需重新登录，新部门才会进会话。"
                    + "同事务确保 college_admin 角色已授，避免出现「有角色没绑定」的账号在业务上无归属。"
                    + "该账号已有其他业务身份（专业负责人/评审专家等）时拒绝，不覆盖既有绑定。"
                    + "需要解除绑定时请走配套的 college-unbind 接口（成套回收归属与角色，见下）。",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:userCollege:bind')")
    @Log(title = "学院管理员绑定", businessType = BusinessType.UPDATE)
    @PostMapping("/{userId}/college-bind")
    public R<UserCollegeBindVo> bindCollege(
            @Parameter(description = "用户ID（sys_user.user_id）") @PathVariable Long userId,
            @RequestBody @Validated UserCollegeBindBo bo)
    {
        return R.ok(userCollegeBindService.bindCollege(userId, bo.getCollegeId()), "绑定成功");
    }

    // 角色：教务处（academic）—— sztb:userCollege:bind（与绑定同码：这是一件事的正反两个方向，
    //       能绑就能解，单独设码只会让菜单授权多一条要配平的行）；超管直通
    // 行级：本接口不读绑定做收窄，收窄对象是 userId —— 同 bind
    // ★ 2026-10-11 新增：过去「本接口不提供解绑」的顾虑是 college_id 置空 = 落进
    //   unrestricted（全校可见）的提权分支；现在解绑与角色回收绑成一个事务 ——
    //   college_admin 角色一并拿走后账号进不了业务页面，提权路径在构造上不存在。
    //   幂等：账号本就未绑定/未持角色时返回成功（unbound=false）。
    @Operation(summary = "解除学院绑定",
            description = "bindCollege 的逆向动作，一个事务内成套回收：sys_user_ext.college_id 置空、"
                    + "user_type 回落为建表默认值 'staff'（该列 NOT NULL，不能用 null 表示无身份）、"
                    + "还原 sys_user.dept_id 到部门树根节点（与绑定时联动写部门对称）、"
                    + "回收 college_admin 角色、清掉 org_college.dean_user_id 指向该账号的残留引用（可能不止一个学院）。"
                    + "只收角色不清归属会提权成全校可见，只清归属不收角色会留下无归属的管理员，不还原部门会让"
                    + "用户管理页仍按部门把他算在学院里 —— 三样都不可取，故成套。"
                    + "部门只在它确实等于原学院映射部门时还原（他处调岗的部门不动）。"
                    + "账号本就未绑定时幂等成功（unbound=false）；已停用账号也允许解绑（先停用再清理是合法路径）。"
                    + "该账号是专业负责人/评审专家等其他业务身份时拒绝。改完需该账号重新登录，旧会话的菜单/数据范围才会消失。",
            security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:userCollege:bind')")
    @Log(title = "学院管理员绑定", businessType = BusinessType.UPDATE)
    @PostMapping("/{userId}/college-unbind")
    public R<UserCollegeBindVo> unbindCollege(
            @Parameter(description = "用户ID（sys_user.user_id）") @PathVariable Long userId)
    {
        return R.ok(userCollegeBindService.unbindCollege(userId), "解绑成功");
    }
}
