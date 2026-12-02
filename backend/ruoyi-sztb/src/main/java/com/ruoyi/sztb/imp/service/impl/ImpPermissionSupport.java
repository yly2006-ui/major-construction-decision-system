package com.ruoyi.sztb.imp.service.impl;

import java.util.ArrayList;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.sztb.imp.domain.entity.DqObjection;
import com.ruoyi.sztb.imp.domain.entity.DqTicket;
import com.ruoyi.sztb.imp.domain.entity.ImpRowData;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模块 03 行级可见范围判定（工单 / 异议 / 导入行）
 *
 * <p><b>为什么现在才补。</b>本模块的 12 个读接口原先逐个自陈「行级：无收窄」——
 * 工单改 URL 里的 ID 就能看别专业的，异议不传 majorId 就看全校。当时没补是因为
 * 「前端一个调用方都没有，无人可达」，但角色授权（103 专业负责人 / 102 学院管理员）
 * 已经落库，前端工单 / 异议两页一接上，这些口子就同时对外可见，所以赶在前面收窄。
 *
 * <p><b>与模块 04 的 {@code FillPermissionSupport} 是两份代码，不是漏抽公共类。</b>
 * 范围解析（读 {@code sys_user_ext}）确实一模一样，但「套到查询上」的部分完全不同：
 * 模块 04 收的是册子归属（{@code major_id} / {@code college_id} 两个直列），
 * 本模块收的是工单（多一条「责任人也是自己」）与导入行。硬抽成一份要引入泛型与回调，
 * 换来的是把模块 04 那份**已过运行期验证**（2026-09-28，11 个用例）的代码重新动一遍 ——
 * 动它就作废那批证据。等第三个模块也要收窄时再抽，那时收益才盖得过风险。
 *
 * <p><b>收窄口径（2026-09-29 拍板）</b>：
 * <ul>
 *   <li><b>专业负责人</b>：本专业的，<b>或责任人是他自己的</b>。后一条必须有 ——
 *       派单是教务处指派的，「专业未识别」那类失败行工单 {@code major_id} 就是 null
 *       （9101 生成的工单实测如此），只按专业收窄会让被指派的人看不到自己的单。</li>
 *   <li><b>学院管理员</b>：本院专业下的，或责任人是他自己的（他只有 list/query，
 *       一般不会是责任人，但同一条规则不必分叉）。</li>
 *   <li><b>教务处 / 校领导 / 超管</b>：{@code sys_user_ext} 无绑定 → 不受限。</li>
 *   <li><b>拿不准就少给看</b>：取不到用户 ID、或受限但两个绑定都解析不出来时，
 *       加恒假条件让查询查不出任何数据（fail-closed，与模块 04 同一方向）。</li>
 * </ul>
 *
 * <p><b>导入批次（{@code imp_batch}）不在收窄范围内</b>，这是有意的：该表没有
 * {@code college_id} / {@code major_id} 列，导入手本身就是全局对象（一份文件覆盖全校专业），
 * 没有可收窄的归属字段。工单 / 异议 / 导入行才有专业归属。
 *
 * @author ocy
 */
@Component
public class ImpPermissionSupport
{
    private static final Logger log = LoggerFactory.getLogger(ImpPermissionSupport.class);

    /** org_major 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    @Autowired
    private OrgNameMapper orgNameMapper;

    @Autowired
    private OrgMajorMapper orgMajorMapper;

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

        /** 受限，但两个绑定都解析不出来（异常态，应当查不出任何数据） */
        public boolean unresolvable()
        {
            return majorId == null && collegeId == null && !unrestricted;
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
            log.warn("取不到当前登录用户，模块 03 数据按不可见处理");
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
    // 查询条件：套到列表 / 统计的 where 上
    // ---------------------------------------------------------------

    /**
     * 把可见范围套到工单查询条件上
     *
     * <p>三分支：只看专业 → {@code major_id = 我的专业 OR owner_user_id = 我}；
     * 只看学院 → {@code major_id IN (我的学院下的专业) OR owner_user_id = 我}；
     * 不受限 → 不加条件。异常态加恒假。
     *
     * <p>用 {@code and(...)} 把两个条件裹成一组，否则 {@code OR} 会把调用方
     * 已经加上的其它条件（批次 / 状态 / 超时）全部短路掉 —— 那等于没收窄。
     *
     * @param wrapper 查询条件
     */
    public void applyTicketScope(LambdaQueryWrapper<DqTicket> wrapper)
    {
        applyTicketScope(wrapper, currentScope());
    }

    /**
     * 套用已经取好的可见范围
     *
     * <p>{@link #currentScope()} 每次要查两次 {@code sys_user_ext}。统计接口要在同一请求里
     * 连加 5 次条件（四个状态 + 超时），不传 scope 进来就是 10 次多余的查库。
     *
     * @param wrapper 查询条件
     * @param scope 预先取好的可见范围
     */
    public void applyTicketScope(LambdaQueryWrapper<DqTicket> wrapper, Scope scope)
    {
        if (scope.unrestricted())return;
        if (scope.byMajor())
        {
            wrapper.and(w -> w.eq(DqTicket::getMajorId, scope.majorId())
                    .or().eq(DqTicket::getOwnerUserId, scope.userId()));
            return;
        }
        if (scope.byCollege())
        {
            List<Long> majorIds = majorIdsOfCollege(scope.collegeId());
            if (majorIds.isEmpty())
            {
                // 本院一个专业都没有：能见的只剩「指派给自己的」那一类
                wrapper.eq(DqTicket::getOwnerUserId, scope.userId());
                return;
            }
            wrapper.and(w -> w.in(DqTicket::getMajorId, majorIds)
                    .or().eq(DqTicket::getOwnerUserId, scope.userId()));
            return;
        }
        wrapper.apply("1 = 0");
    }

    /**
     * 把可见范围套到异议查询条件上
     *
     * <p>比工单简单：{@code dq_objection.major_id} 是 NOT NULL（发起时必填），
     * 没有「专业未识别」那种 null 归属，所以只看专业 / 学院即可。
     * 异议也没有「责任人」概念 —— {@code apply_user_id} 必然落在自己专业里。
     *
     * @param wrapper 查询条件
     */
    public void applyObjectionScope(LambdaQueryWrapper<DqObjection> wrapper)
    {
        Scope scope = currentScope();
        if (scope.unrestricted())return;
        if (scope.byMajor())
        {
            wrapper.eq(DqObjection::getMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege())
        {
            List<Long> majorIds = majorIdsOfCollege(scope.collegeId());
            // in 传空集合会拼出 `in ()` 这种语法错误，提前挡掉
            if (majorIds.isEmpty())
            {
                wrapper.apply("1 = 0");
                return;
            }
            wrapper.in(DqObjection::getMajorId, majorIds);
            return;
        }
        wrapper.apply("1 = 0");
    }

    /**
     * 把可见范围套到导入行查询条件上
     *
     * <p>{@code imp_row_data} 有 {@code major_id} 直列，学院归属要经
     * {@code org_major.college_id} 绕一层。没有「责任人」概念。
     *
     * <p>拿到本串的只有教务处 / 校领导（{@code sztb:impRow:list}，菜单 2279）——
     * 两者在 {@code sys_user_ext} 都没有绑定，走 {@code unrestricted} 分支直接放行，
     * 所以本方法的分支**当前无人命中**：原先命中它的是 108 dean「院长」，
     * 该角色已于 2026-09-27 废除（`sql/patch-20260927-delete-role-108.sql`）。
     * 分支保留是为了以后把本串下放给学院侧（102 college_admin）时不用再改代码 ——
     * 那时它会经 {@code org_major.college_id} 收窄到本院专业。
     *
     * @param wrapper 查询条件
     */
    public void applyRowDataScope(LambdaQueryWrapper<ImpRowData> wrapper)
    {
        Scope scope = currentScope();
        if (scope.unrestricted())return;
        if (scope.byMajor())
        {
            wrapper.eq(ImpRowData::getMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege())
        {
            List<Long> majorIds = majorIdsOfCollege(scope.collegeId());
            if (majorIds.isEmpty())
            {
                wrapper.apply("1 = 0");
                return;
            }
            wrapper.in(ImpRowData::getMajorId, majorIds);
            return;
        }
        wrapper.apply("1 = 0");
    }

    // ---------------------------------------------------------------
    // 按 ID 直取的场景：取到对象之后复核一次
    // ---------------------------------------------------------------

    /**
     * 判断当前用户能否看到某张工单
     *
     * <p>供详情 / 开始处理 / 闭环 / 升级这类「按 ticketId 直取」的接口使用 ——
     * 这类接口没有列表条件可加，不复核的话改一下 URL 里的 ID 就能办别专业的单。
     *
     * @param ticket 工单
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String ticketError(DqTicket ticket)
    {
        return ticketError(ticket, currentScope());
    }

    /**
     * 用已取好的可见范围判断某张工单是否可见
     *
     * @param ticket 工单
     * @param scope 可见范围
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String ticketError(DqTicket ticket, Scope scope)
    {
        if (ticket == null)
        {
            return "没有此工单";
        }
        if (scope.unrestricted())
        {
            return null;
        }
        // 责任人不看专业归属：派单指派给他的单，专业对不上也是他的单
        if (scope.userId() != null && scope.userId().equals(ticket.getOwnerUserId()))
        {
            return null;
        }
        if (scope.byMajor())
        {
            return scope.majorId().equals(ticket.getMajorId()) ? null : "无权查看其他专业的工单";
        }
        if (scope.byCollege())
        {
            return inMyCollege(ticket.getMajorId(), scope.collegeId()) ? null : "无权查看其他学院的工单";
        }
        return "无权查看该工单";
    }

    /**
     * 判断当前用户能否看到某条异议
     *
     * <p>异议没有责任人字段，只按专业 / 学院判。
     *
     * @param objection 异议
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String objectionError(DqObjection objection)
    {
        if (objection == null)
        {
            return "没有此异议";
        }
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return null;
        }
        if (scope.byMajor())
        {
            return scope.majorId().equals(objection.getMajorId()) ? null : "无权查看其他专业的异议";
        }
        if (scope.byCollege())
        {
            return inMyCollege(objection.getMajorId(), scope.collegeId()) ? null
                    : "无权查看其他学院的异议";
        }
        return "无权查看该异议";
    }

    /**
     * 判断当前用户能否代某个专业办事（发起异议这类「入参里带 majorId」的场景）
     *
     * <p>列表查不出别人专业的数据，不等于写接口也挡住了 ——
     * 发起异议的 majorId 是请求体里的字段，不校验就能代别专业发起。
     *
     * @param majorId 请求体里的专业ID
     * @return 不可操作时返回中文原因，可以返回 null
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
            return scope.majorId().equals(majorId) ? null : "无权代其他专业办理";
        }
        if (scope.byCollege())
        {
            return inMyCollege(majorId, scope.collegeId()) ? null : "无权代其他学院的专业办理";
        }
        return "无权代该专业办理";
    }

    /**
     * 取某个学院下未删除的全部专业ID
     *
     * <p>刻意先查出 ID 再用 {@code in} 过滤，而不是在条件里写
     * {@code major_id in (select major_id from org_major where college_id = ?)} 子查询：
     * 一个学院的专业数是个位数到几十，多一次小查询换来的好处是收窄逻辑全部落在
     * MyBatis-Plus 最常用的那几种条件里 —— 这段代码是 fail-closed 的安全判定，
     * 不适合用本仓库别处没出现过的写法。
     *
     * @param collegeId 学院ID
     * @return 专业ID列表，学院下没有专业时返回空列表
     */
    private List<Long> majorIdsOfCollege(Long collegeId)
    {
        LambdaQueryWrapper<OrgMajor> lqw = new LambdaQueryWrapper<>();
        lqw.select(OrgMajor::getMajorId);
        lqw.eq(OrgMajor::getCollegeId, collegeId);
        lqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        List<Long> majorIds = new ArrayList<>();
        for (OrgMajor major : orgMajorMapper.selectList(lqw))
        {
            majorIds.add(major.getMajorId());
        }
        return majorIds;
    }

    /**
     * 专业是否属于指定学院
     *
     * <p>与 {@code applyTicketScope} 里那段子查询同一口径，只是这边已经拿到单个
     * 专业ID、直接查一行更省。专业不存在或已删除时查不到学院，按「不属于」处理。
     *
     * @param majorId 专业ID，可为 null（工单里「专业未识别」的情形）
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
