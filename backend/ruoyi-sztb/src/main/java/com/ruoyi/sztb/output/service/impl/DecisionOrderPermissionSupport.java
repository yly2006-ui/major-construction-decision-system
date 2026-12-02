package com.ruoyi.sztb.output.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模块 07 决策单的行级可见范围判定
 *
 * <p><b>为什么现在才补。</b>决策单与行动任务原先都只做功能权限（菜单配 {@code sztb:order:list}
 * 就能进），<b>没有任何行级收窄</b> —— 列表是全校平铺的：用学院管理员账号登录，
 * 能同时看到别的学院各专业的决策单。2026-10-12 需求方提出「登录谁只看到谁对应的那一摊」，
 * 同日行动任务侧（{@link TaskPermissionSupport}）先补齐，本类补决策单这一半。
 *
 * <p><b>与行动任务侧的同与不同。</b>范围解析（读 {@code sys_user_ext}）完全一样；收窄条件更简单 ——
 * 决策单是「一个专业一个批次一张单」，只有 {@code major_id} / {@code college_id} 两个归属直列，
 * <b>没有「责任人」这一维</b>（责任人概念只在它下挂的行动任务上），所以专业负责人只看本专业、
 * 学院管理员只看本院，不像任务那样还要 OR 一条 {@code owner_user_id = 我}。
 *
 * <p><b>不收窄的两处（有意）</b>：
 * <ul>
 *   <li>{@code OutThreeListController}（三张清单）：清单是<b>校级报送件</b>（一份清单含全校专业条目，
 *       给党委会看），本身就不是按学院切分的东西，收窄反而拼不出完整清单；</li>
 *   <li>{@code DashboardController}（决策驾驶舱）：类注释已写明「供校领导 / 教务处看数据大屏」，
 *       是全局口径的统计。</li>
 * </ul>
 *
 * <p><b>收窄口径</b>：
 * <ul>
 *   <li><b>专业负责人</b>（{@code sys_user_ext.major_id} 非空）：只看本专业的决策单；</li>
 *   <li><b>学院管理员</b>（{@code sys_user_ext.college_id} 非空）：只看本院的决策单；</li>
 *   <li><b>教务处 / 校领导 / 超管</b>：{@code sys_user_ext} 无绑定 → 不受限，仍看全校；</li>
 *   <li><b>拿不准就少给看</b>：取不到用户 ID、或受限但两个绑定都解析不出来时，
 *       加恒假条件让查询查不出任何数据（fail-closed）。</li>
 * </ul>
 *
 * @author yly
 */
@Component
public class DecisionOrderPermissionSupport
{
    private static final Logger log = LoggerFactory.getLogger(DecisionOrderPermissionSupport.class);

    @Autowired
    private OrgNameMapper orgNameMapper;

    /**
     * 当前用户的可见范围
     *
     * @param majorId 专业绑定，非空表示只看该专业
     * @param collegeId 学院绑定，非空表示只看该学院
     * @param userId 当前登录用户ID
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
            log.warn("取不到当前登录用户，决策单按不可见处理");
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
    // 查询条件：套到列表 / 下拉的 where 上
    // ---------------------------------------------------------------

    /**
     * 把可见范围套到决策单查询条件上
     *
     * <p>三分支：只看专业 → 加 {@code major_id} 条件；只看学院 → 加 {@code college_id} 条件；
     * 不受限 → 不加条件。异常态加恒假。
     *
     * <p>与行动任务侧不同，此处两个分支都只有一个 {@code eq}，不存在 OR，
     * 因此不必用 {@code and(...)} 裹一层。
     *
     * @param wrapper 查询条件
     */
    public void applyScope(LambdaQueryWrapper<DecisionOrder> wrapper)
    {
        applyScope(wrapper, currentScope());
    }

    /**
     * 套用已经取好的可见范围
     *
     * @param wrapper 查询条件
     * @param scope 预先取好的可见范围
     */
    public void applyScope(LambdaQueryWrapper<DecisionOrder> wrapper, Scope scope)
    {
        if (scope.unrestricted())
        {
            return;
        }
        if (scope.byMajor())
        {
            wrapper.eq(DecisionOrder::getMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege())
        {
            wrapper.eq(DecisionOrder::getCollegeId, scope.collegeId());
            return;
        }
        wrapper.apply("1 = 0");
    }

    // ---------------------------------------------------------------
    // 按 ID 直取的场景：取到对象之后复核一次
    // ---------------------------------------------------------------

    /**
     * 判断当前用户能否看到某张决策单
     *
     * <p>供详情 / 调整 / 闭环这类「按 orderId 直取」的接口使用 ——
     * 不复核的话改一下 URL 里的 ID 就能看、甚至能改别学院决策单的结论类别。
     *
     * @param order 决策单
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String orderError(DecisionOrder order)
    {
        return orderError(order, currentScope());
    }

    /**
     * 用已取好的可见范围判断某张决策单是否可见
     *
     * @param order 决策单
     * @param scope 可见范围
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String orderError(DecisionOrder order, Scope scope)
    {
        if (order == null)
        {
            return "没有此决策单";
        }
        if (scope.unrestricted())
        {
            return null;
        }
        if (scope.byMajor())
        {
            return scope.majorId().equals(order.getMajorId()) ? null : "无权查看其他专业的决策单";
        }
        if (scope.byCollege())
        {
            return scope.collegeId().equals(order.getCollegeId()) ? null : "无权查看其他学院的决策单";
        }
        return "无权查看该决策单";
    }

    /**
     * 判断当前用户能否查某个专业的决策单链路（「按专业查历年」这类入参带 majorId 的场景）
     *
     * <p>列表查不出别人专业的数据，不等于这个接口也挡住了 —— {@code majorId} 是路径参数，
     * 不校验就能拿任意专业ID读出它逐年的决策类别与分数。
     *
     * @param majorId 待查专业ID
     * @return 不可查时返回中文原因，可查返回 null
     */
    public String majorError(Long majorId)
    {
        if (majorId == null)
        {
            return "专业不能为空";
        }
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return null;
        }
        if (scope.byMajor())
        {
            return scope.majorId().equals(majorId) ? null : "无权查看其他专业的决策单";
        }
        if (scope.byCollege())
        {
            return inMyCollege(majorId, scope.collegeId()) ? null : "无权查看其他学院的决策单";
        }
        return "无权查看该专业的决策单";
    }

    /**
     * 专业是否属于指定学院
     *
     * <p>与 {@code applyScope} 的 {@code college_id} 直列口径一致 —— 决策单的 {@code college_id}
     * 由审定记录冗余带出，正常情况下与专业的学院归属相同；此处查专业反查是「按专业ID入参」的场景。
     * 专业不存在或已删除时查不到学院，按「不属于」处理。
     *
     * @param majorId 专业ID
     * @param collegeId 学院ID
     * @return true 表示属于
     */
    private boolean inMyCollege(Long majorId, Long collegeId)
    {
        if (majorId == null || collegeId == null)
        {
            return false;
        }
        return collegeId.equals(orgNameMapper.selectCollegeIdByMajorId(majorId));
    }
}
