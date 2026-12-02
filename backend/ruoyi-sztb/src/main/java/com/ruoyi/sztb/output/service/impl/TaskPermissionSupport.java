package com.ruoyi.sztb.output.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.sztb.output.domain.entity.DecisionTask;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模块 07 行动任务台账的行级可见范围判定
 *
 * <p><b>为什么现在才补。</b>决策单与行动任务原先只做功能权限（菜单配 {@code sztb:task:list}
 * 就能进），<b>没有任何行级收窄</b> —— 列表是全校平铺的：用「新闻传播学院」的学院管理员账号
 * 登录，能同时看到经济与管理学院、计算机与信息工程学院的任务。2026-10-12 需求方提出
 * 「登录谁只看到谁对应的那一摊」（学院管理员＝本院，专业负责人＝本专业），与模块 03 工单 /
 * 模块 04 册子是同一个诉求，故此处补齐。
 *
 * <p><b>与 {@code ImpPermissionSupport}（模块 03）/ {@code FillPermissionSupport}（模块 04）
 * 是同款写法，不是漏抽公共类。</b>范围解析（读 {@code sys_user_ext}）确实一样，但「套到查询上」
 * 的部分按表而异：模块 04 收的是册子（{@code major_id} / {@code college_id} 两个直列），
 * 模块 03 收的是工单（多一条「责任人也是自己」）。本模块同样是直列，但收窄条件与两者都不同。
 * 模块 03 的文件头记录了「等第三个模块也要收窄时再抽」的判断；此处仍按现有惯例各自成文，
 * 因为抽公共类要回头改动模块 03 / 04 那两份**已过运行期验证**的代码，
 * 收益抵不过把验证过的安全判定重新动一遍的风险。
 *
 * <p><b>收窄口径</b>：
 * <ul>
 *   <li><b>专业负责人</b>（{@code sys_user_ext.major_id} 非空）：本专业的，
 *       <b>或责任人是他自己的</b>。后一条必须有 —— 任务的责任人可以在新增时指定，
 *       跨专业指派（如专业负责人被指定办一条别专业的任务）时只按专业收窄会让他看不到自己的任务。</li>
 *   <li><b>学院管理员</b>（{@code sys_user_ext.college_id} 非空）：本院的（{@code college_id} 直列），
 *       或责任人是他自己的。</li>
 *   <li><b>教务处 / 校领导 / 超管</b>：{@code sys_user_ext} 无绑定 → 不受限，
 *       仍可看到全校任务（它们是统筹方，收窄了就没法统览）。</li>
 *   <li><b>拿不准就少给看</b>：取不到用户 ID、或受限但两个绑定都解析不出来时，
 *       加恒假条件让查询查不出任何数据（fail-closed，与模块 03 / 04 同一方向）。</li>
 * </ul>
 *
 * @author yly
 */
@Component
public class TaskPermissionSupport
{
    private static final Logger log = LoggerFactory.getLogger(TaskPermissionSupport.class);

    @Autowired
    private OrgNameMapper orgNameMapper;

    /**
     * 当前用户的可见范围
     *
     * @param majorId 专业绑定，非空表示只看该专业
     * @param collegeId 学院绑定，非空表示只看该学院
     * @param userId 当前登录用户ID（责任人判定用）
     * @param unrestricted 是否不受限（两个绑定都为空）
     */
    public record Scope(Long majorId, Long collegeId, Long userId, boolean unrestricted)
    {
        /** 是否只看某一个专业 */
        public boolean byMajor()
        {
            return majorId != null;
        }

        /** 是否只看某一个学院 */
        public boolean byCollege()
        {
            return majorId == null && collegeId != null;
        }
    }

    /**
     * 取当前登录用户的可见范围
     *
     * <p>取不到用户 ID（未登录 / 定时任务 / 系统调用）时返回受限范围，
     * 调用方据此加恒假条件 —— 宁可查不出数据，也不放开。
     *
     * @return 可见范围，永不返回 null
     */
    public Scope currentScope()
    {
        Long userId = currentUserId();
        if (userId == null)
        {
            log.warn("取不到当前登录用户，行动任务按不可见处理");
            return new Scope(null, null, null, false);
        }
        Long majorId = orgNameMapper.selectMajorIdByUserId(userId);
        Long collegeId = orgNameMapper.selectCollegeIdByUserId(userId);
        return new Scope(majorId, collegeId, userId, majorId == null && collegeId == null);
    }

    /**
     * 取当前登录用户ID
     *
     * <p>单独抽出来是为了让取不到用户时不抛异常 —— 若依的 {@code SecurityUtils.getUserId()}
     * 在无认证上下文时会抛。
     *
     * @return 用户ID，取不到返回 null
     */
    public Long currentUserId()
    {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            return null;
        }
    }

    // ---------------------------------------------------------------
    // 查询条件：套到列表 / 甘特 / 留痕的 where 上
    // ---------------------------------------------------------------

    /**
     * 把可见范围套到行动任务查询条件上
     *
     * <p>三分支：只看专业 → {@code major_id = 我的专业 OR owner_user_id = 我}；
     * 只看学院 → {@code college_id = 我的学院 OR owner_user_id = 我}；
     * 不受限 → 不加条件。异常态加恒假。
     *
     * <p>用 {@code and(...)} 把两个条件裹成一组，否则 {@code OR} 会把调用方
     * 已经加上的其它条件（决策单 / 状态 / 任务类别）全部短路掉 —— 那等于没收窄。
     *
     * @param wrapper 查询条件
     */
    public void applyScope(LambdaQueryWrapper<DecisionTask> wrapper)
    {
        applyScope(wrapper, currentScope());
    }

    /**
     * 套用已经取好的可见范围
     *
     * <p>{@link #currentScope()} 每次要查两次 {@code sys_user_ext}；同一请求里要连加多次条件时
     * 把 scope 传进来，省掉重复查库。
     *
     * @param wrapper 查询条件
     * @param scope 预先取好的可见范围
     */
    public void applyScope(LambdaQueryWrapper<DecisionTask> wrapper, Scope scope)
    {
        if (scope.unrestricted())
        {
            return;
        }
        if (scope.byMajor())
        {
            wrapper.and(w -> w.eq(DecisionTask::getMajorId, scope.majorId())
                    .or().eq(DecisionTask::getOwnerUserId, scope.userId()));
            return;
        }
        if (scope.byCollege())
        {
            wrapper.and(w -> w.eq(DecisionTask::getCollegeId, scope.collegeId())
                    .or().eq(DecisionTask::getOwnerUserId, scope.userId()));
            return;
        }
        wrapper.apply("1 = 0");
    }

    // ---------------------------------------------------------------
    // 按 ID 直取的场景：取到对象之后复核一次
    // ---------------------------------------------------------------

    /**
     * 判断当前用户能否看到某条行动任务
     *
     * <p>供任务详情 / 进度更新 / 留痕新增这类「按 taskId 直取」的接口使用 ——
     * 这类接口没有列表条件可加，不复核的话改一下 URL 里的 ID 就能看、甚至能改别学院的任务。
     *
     * @param task 任务
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String taskError(DecisionTask task)
    {
        return taskError(task, currentScope());
    }

    /**
     * 用已取好的可见范围判断某条任务是否可见
     *
     * @param task 任务
     * @param scope 可见范围
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String taskError(DecisionTask task, Scope scope)
    {
        if (task == null)
        {
            return "没有此任务";
        }
        if (scope.unrestricted())
        {
            return null;
        }
        // 责任人不看归属：指派给他的任务，专业/学院对不上也是他的任务
        if (scope.userId() != null && scope.userId().equals(task.getOwnerUserId()))
        {
            return null;
        }
        if (scope.byMajor())
        {
            return scope.majorId().equals(task.getMajorId()) ? null : "无权查看其他专业的任务";
        }
        if (scope.byCollege())
        {
            return scope.collegeId().equals(task.getCollegeId()) ? null : "无权查看其他学院的任务";
        }
        return "无权查看该任务";
    }
}
