package com.ruoyi.sztb.snapshot.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模块 06 行级可见范围判定（审定记录 / 规则分）
 *
 * <p><b>为什么需要它。</b>原先审定模块的读路径只按学院收窄（{@code eval_verdict.college_id}），
 * 而 {@code sztb:verdict:list} 同时授给了 103 专业负责人（{@code major_leader}）——
 * 只按学院收窄会把专业负责人放大成「整院可见」。2026-10-10 实测：major01（绑定
 * {@code major_id=1}）拿到本院 13 条审定，其中 3 条属于专业 2 / 专业 4。
 *
 * <p><b>与 {@code FillPermissionSupport}（模块 04）、{@code ImpPermissionSupport}（模块 03）
 * 是三份代码，不是漏抽公共类。</b>范围解析（读 {@code sys_user_ext}）确实一样，
 * 但「套到查询上」的部分每个模块都不同：模块 04 收册子、模块 03 收工单/异议/导入行
 * （多一条「责任人也是自己」），本模块收审定与规则分。硬抽公共类要引入泛型与回调，
 * 换来的是把模块 04 那份已过运行期验证的代码重新动一遍。等第四个模块也要收窄时再抽。
 *
 * <p><b>与写路径的关系。</b>{@code EvalVerdictServiceImpl#submitGateAudit} 的学院初审守卫
 * 只判学院（「学院初审限本院」），那是闸门流转的业务规则，与本文的读可见范围是两件事：
 * 专业负责人本来就不参与学院初审，收窄他的读范围不会挡住任何该放行的流转。
 *
 * <p><b>三级口径</b>：
 * <ul>
 *   <li><b>专业负责人</b>（{@code sys_user_ext.major_id} 非空）：只看本专业，
 *       优先于学院绑定——两条绑定同时存在时按专业收窄。</li>
 *   <li><b>学院管理员</b>（{@code major_id} 为空、{@code college_id} 非空）：只看本院。</li>
 *   <li><b>教务处 / 校领导 / 超管</b>（两条绑定都为空）：不受限，全校视角。</li>
 *   <li><b>拿不准就少给看</b>：取不到用户 ID（未登录 / 定时任务）、或受限但归属解析不出来时，
 *       加恒假条件让查询查不出任何数据（fail-closed，与模块 03 / 04 同一方向）。</li>
 * </ul>
 *
 * <p><b>本模块没有「评审专家」分支。</b>模块 04 要按 {@code eval_review_assign} 收窄专家，
 * 是因为专家确实持册子读权限；而 {@code sztb:verdict:*} 从未授给专家角色
 * （2026-10-10 库内核实：只有 102 college_admin / 103 major_leader / 107 academic 三个角色持有），
 * 专家到不了这些接口，加了就是死代码。
 *
 * <p><b>不按 del_flag 过滤专业。</b>学院归属靠 {@code org_major} 反查（规则分无
 * {@code college_id} 直列），这里刻意沿用 {@code OrgNameMapper} 的口径不过滤逻辑删除：
 * 审定是历史记录，专业事后被删（{@code del_flag=2}）不该让它从本院的台账里消失。
 * 当前数据上过滤与不过滤结果一致（2026-10-10 实测）。
 *
 * @author ocy
 */
@Component
public class VerdictPermissionSupport
{
    private static final Logger log = LoggerFactory.getLogger(VerdictPermissionSupport.class);

    /**
     * 受限但解析不出任何归属（未登录 / 用户不存在）。
     * 调用方据此加恒假条件 —— 宁可查不出数据，也不放开。
     */
    private static final Scope UNRESOLVABLE = new Scope(null, null, false);

    @Autowired
    private OrgNameMapper orgNameMapper;

    /**
     * 当前用户的可见范围
     *
     * @param majorId 专业绑定，非空表示只可见该专业
     * @param collegeId 学院绑定，非空表示只可见该学院
     * @param unrestricted 是否不受限（两个绑定都为空）
     */
    public record Scope(Long majorId, Long collegeId, boolean unrestricted)
    {
        /** 是否只看某一个专业 */
        public boolean byMajor()
        {
            return majorId != null;
        }

        /** 是否只看某一个学院（专业绑定优先，故 majorId 必须为空） */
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
     * 下拉候选收窄后的过滤参数
     *
     * @param majorId 最终专业过滤，null 表示不过滤
     * @param collegeId 最终学院过滤，null 表示不过滤
     */
    public record CandidateScope(Long majorId, Long collegeId)
    {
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
            log.warn("取不到当前登录用户，模块 06 数据按不可见处理");
            return UNRESOLVABLE;
        }
        Long majorId = orgNameMapper.selectMajorIdByUserId(userId);
        Long collegeId = orgNameMapper.selectCollegeIdByUserId(userId);
        return new Scope(majorId, collegeId, majorId == null && collegeId == null);
    }

    /**
     * 取当前登录用户ID
     *
     * <p>单独抽出来是为了让取不到用户时不抛异常 —— 若依的 {@code SecurityUtils.getUserId()}
     * 在无认证上下文时会抛，而列表查询在定时任务 / 系统调用里也可能走到。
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
    // 查询条件：套到列表的 where 上
    // ---------------------------------------------------------------

    /**
     * 把可见范围套到审定记录查询条件上
     *
     * <p>{@code eval_verdict} 有 {@code college_id} 冗余列（生成时由专业反查落库，
     * 列注释写明「台账过滤」用），所以学院分支直接收该列，不必绕 {@code org_major}。
     *
     * @param wrapper 查询条件
     */
    public void applyVerdictScope(LambdaQueryWrapper<EvalVerdict> wrapper)
    {
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return;
        }
        if (scope.byMajor())
        {
            wrapper.eq(EvalVerdict::getMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege())
        {
            wrapper.eq(EvalVerdict::getCollegeId, scope.collegeId());
            return;
        }
        wrapper.apply("1 = 0");
    }

    /**
     * 把可见范围套到规则分查询条件上
     *
     * <p>{@code eval_rule_score} 没有 {@code college_id} 冗余列，学院分支要经
     * {@code org_major} 反查本院专业集合再按 {@code major_id} 收窄。
     *
     * <p>刻意先查出 ID 再用 {@code in} 过滤，而不是写子查询：一个学院的专业数是个位数到几十，
     * 多一次小查询换来的是收窄逻辑全部落在 MyBatis-Plus 最常用的那几种条件里 ——
     * 这段是 fail-closed 的安全判定，不适合用仓库别处没出现过的写法（与模块 03 同口径）。
     *
     * @param wrapper 查询条件
     */
    public void applyRuleScoreScope(LambdaQueryWrapper<EvalRuleScore> wrapper)
    {
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return;
        }
        if (scope.byMajor())
        {
            wrapper.eq(EvalRuleScore::getMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege())
        {
            List<Long> majorIds = orgNameMapper.selectMajorIdsByCollegeId(scope.collegeId());
            // in 传空集合会拼出 `in ()` 这种语法错误，提前挡掉
            if (majorIds.isEmpty())
            {
                wrapper.apply("1 = 0");
                return;
            }
            wrapper.in(EvalRuleScore::getMajorId, majorIds);
            return;
        }
        wrapper.apply("1 = 0");
    }

    /**
     * 计算「决策单审定记录下拉」要用的专业 / 学院过滤
     *
     * <p>这些接口的过滤条件来自请求参数（调用方可以直接传 {@code collegeId}），
     * 不像列表那样有个 wrapper 可以追加条件，所以收窄表现为「覆盖入参」。
     *
     * <p>专业分支刻意把 {@code collegeId} 置空：专业绑定已是最紧的一层，
     * 再叠加学院过滤会在专业从一个学院转到另一个学院、而绑定未同步时把结果打成空。
     *
     * @param callerMajorId 调用方传的专业ID，可为 null
     * @param callerCollegeId 调用方传的学院ID，可为 null
     * @return 收窄后的过滤参数；返回 null 表示可见范围解析不出来，调用方应直接返回空列表
     */
    public CandidateScope candidateScope(Long callerMajorId, Long callerCollegeId)
    {
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return new CandidateScope(callerMajorId, callerCollegeId);
        }
        if (scope.byMajor())
        {
            return new CandidateScope(scope.majorId(), null);
        }
        if (scope.byCollege())
        {
            return new CandidateScope(callerMajorId, scope.collegeId());
        }
        return null;
    }

    // ---------------------------------------------------------------
    // 按 ID 直取的场景：取到对象之后复核一次
    // ---------------------------------------------------------------

    /**
     * 判断当前用户能否看到某条审定记录
     *
     * <p>供详情 / 闸门留痕这类「按 verdictId 直取」的接口使用 —— 这类接口没有列表条件可加，
     * 不复核的话改一下 URL 里的 ID 就能读走别院 / 别专业的审定。
     *
     * @param verdict 审定记录
     * @return 不可见时返回中文原因，可见返回 null；入参为 null 视为「不存在」
     */
    public String visibleError(EvalVerdict verdict)
    {
        if (verdict == null)
        {
            return "审定记录不存在";
        }
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return null;
        }
        if (scope.byMajor())
        {
            return scope.majorId().equals(verdict.getMajorId()) ? null : "无权查看其他专业的审定记录";
        }
        if (scope.byCollege())
        {
            return scope.collegeId().equals(verdict.getCollegeId()) ? null : "无权查看其他学院的审定记录";
        }
        return "无权查看该审定记录";
    }
}
