package com.ruoyi.sztb.fill.service.impl;

import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.mapper.FillExpertScopeMapper;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 填报册子的行级权限判定（模块 04）
 *
 * <p><b>为什么不用若依的 {@code @DataScope}</b>：若依的数据权限挂在
 * {@code org_college.dept_id} 上，靠角色上的数据范围配置生效。本模块的可见范围
 * 由业务身份直接决定（专业负责人绑专业、学院用户绑学院、教务处不绑），
 * 用 {@code @DataScope} 反而要多绕一层角色配置，且角色一配错就是越权。
 * 这里直查 {@code sys_user_ext} 判断，规则只有一处、看得见。
 *
 * <p><b>收窄顺序是 fail-closed</b>：先看专业绑定，再看学院绑定，两者都没有才放开。
 * 方向刻意选成「拿不准就少给看」——多给看是越权事故，少给看只是多点一次找教务处。
 *
 * <p><b>评审专家分支（2026-09-29 新增）</b>：专家账号在 {@code sys_user_ext} 里
 * 两条绑定都是 null，而原判定把「两条绑定都为空」直接当成 unrestricted —— 那是给
 * 教务处/院领导准备的语义（{@code SubmissionServiceImpl} 的注释也是这么写的）。
 * 于是只要给专家开了 {@code sztb:submission:query}，他就能读<b>全校任意册子</b>，
 * 连同 {@code /package/{id}}（6 张表整包）与 {@code /check/{id}}。
 * 现在在<b>原本落到 unrestricted 的那个分支里</b>追加一步「是不是专家」的判断，
 * 是专家就按 {@code eval_review_assign} 收窄到「分给他的册子」。
 *
 * <p><b>不变量：这个分支只收窄、绝不放宽。</b>它只可能落在原本 unrestricted 的分支内，
 * 因此教务处 / 校领导 / 超管（绑定为空但身份不是专家）行为不变 ——
 * 该守卫是 2026-09-28 运行期验证过的证据（11 个用例），
 * {@code ImpPermissionSupport} 的文件头记录了团队不愿轻动它的原因，故本次按
 * 「只加一个分支、不动原三分支顺序」的方式改。判定用 {@code sys_user_ext.user_type}
 * 作正向依据（{@code expert} 才收窄），而不是「有没有专家账号行」——
 * {@code EvalExpertAccountServiceImpl#createAndBindSysUser} 会按登录名复用已存在的
 * {@code sys_user}，只按「有无专家行」判断会把登录名撞名的教务处账号一并收窄。
 *
 * <p>写成独立的 {@code @Component} 而不是塞进某个 Service 的私有方法，是因为
 * 册子台账、详情、以及学院初审都要用同一套判定，三个地方各写一遍迟早会漂移。
 *
 * @author ocy
 */
@Component
public class FillPermissionSupport
{
    private static final Logger log = LoggerFactory.getLogger(FillPermissionSupport.class);

    /** 业务身份「评审专家」，取值见字典 {@code eval_user_type}（{@code sys_user_ext.user_type}） */
    private static final String USER_TYPE_EXPERT = "expert";

    /**
     * 受限但解析不出任何归属（未登录 / 用户不存在 / user_type 标了 expert 却没有专家账号行）。
     * 调用方据此加恒假条件 —— 宁可查不出数据，也不放开。
     */
    private static final Scope UNRESOLVABLE = new Scope(null, null, null, List.of(), false);

    @Autowired
    private OrgNameMapper orgNameMapper;

    @Autowired
    private FillExpertScopeMapper fillExpertScopeMapper;

    /**
     * 当前用户的可见范围
     *
     * <p>{@code expertId} 与 {@code assignedSubmissionIds} 只在
     * {@link #byExpert()} 为真时有意义；其余三种范围下分别是 null 与空集合。
     *
     * @param majorId 专业绑定，非空表示只可见该专业
     * @param collegeId 学院绑定，非空表示只可见该学院
     * @param expertId 专家档案ID，非空表示只可见分给该专家的册子
     * @param assignedSubmissionIds 分给该专家的册子ID集合（{@code byExpert()} 时才有意义）
     * @param unrestricted 是否不受限（两个绑定都为空，且不是评审专家）
     */
    public record Scope(Long majorId, Long collegeId, Long expertId,
                        List<Long> assignedSubmissionIds, boolean unrestricted)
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

        /**
         * 是否只看「分给本人的册子」（评审专家）
         *
         * <p>与上面两个互斥：专家范围的两个绑定必然都是 null。
         */
        public boolean byExpert()
        {
            return expertId != null;
        }
    }

    /**
     * 取当前登录用户的可见范围
     *
     * <p>取不到用户ID（未登录 / 系统调用）时返回受限范围（全 null 且非 unrestricted），
     * 调用方据此会加一个恒假条件，宁可查不出数据也不放开。
     *
     * @return 可见范围，永不返回 null
     */
    public Scope currentScope()
    {
        Long userId = currentUserId();
        if (userId == null)
        {
            log.warn("取不到当前登录用户，填报台账按不可见处理");
            return UNRESOLVABLE;
        }
        Long majorId = orgNameMapper.selectMajorIdByUserId(userId);
        Long collegeId = orgNameMapper.selectCollegeIdByUserId(userId);
        if (majorId == null && collegeId == null)
        {
            // 原本这里直接判 unrestricted。先在「两条绑定都为空」这一格里问一句是不是评审专家 ——
            // 专家的两条绑定也是空的，不加这一步就等于把全校册子对专家开放（见类注释）。
            Scope expertScope = expertScopeOf(userId);
            if (expertScope != null)
            {
                return expertScope;
            }
        }
        return new Scope(majorId, collegeId, null, List.of(), majorId == null && collegeId == null);
    }

    /**
     * 「两条绑定都为空」时判断是不是评审专家，是则解析出他的可见册子集合
     *
     * <p>只在无绑定的分支里被调用，专业负责人 / 学院管理员走不到这里，
     * 所以对绝大多数请求不多花一次查询。
     *
     * <p>判定顺序刻意是「先看身份、再查账号行」：
     * <ol>
     *   <li>身份明确且不是 expert → 直接返回 null（按原 unrestricted 处理）。
     *       这一步是为了挡住「登录名撞名」——{@code createAndBindSysUser} 复用已存在的
     *       {@code sys_user} 时，一个教务处账号理论上可能同时挂着专家账号行，
     *       只按账号行判断会把它静默收窄成专家视角。</li>
     *   <li>身份是 expert 却查不到专家账号行 → 数据异常，返回 {@link #UNRESOLVABLE}
     *       （fail-closed，宁可少给看）。</li>
     *   <li>没有 {@code sys_user_ext} 档案行且反查不到专家账号 → 返回 null，
     *       保持不受限（超管走这条；校领导有档案行，走第 1 步）。</li>
     * </ol>
     *
     * @param userId 当前登录用户ID
     * @return 专家可见范围；不是专家时返回 null，表示沿用「不受限」
     */
    private Scope expertScopeOf(Long userId)
    {
        String userType = orgNameMapper.selectUserTypeByUserId(userId);
        if (userType != null && !USER_TYPE_EXPERT.equals(userType))
        {
            return null;
        }
        Long expertId = fillExpertScopeMapper.selectExpertIdByUserId(userId);
        if (expertId == null)
        {
            if (USER_TYPE_EXPERT.equals(userType))
            {
                log.warn("用户 {} 身份为 {} 但查不到专家账号行，填报材料按不可见处理", userId, USER_TYPE_EXPERT);
                return UNRESOLVABLE;
            }
            return null;
        }
        List<Long> assigned = fillExpertScopeMapper.selectAssignedSubmissionIds(expertId);
        // 一条可读分配单都没有是正常态（任务被锁/被改派），此时 assigned 为空集合，
        // 调用方按 fail-closed 处理（查不出数据），不退化成「不限」。
        log.debug("评审专家可见范围：userId={}, expertId={}, 可读册子数={}", userId, expertId, assigned.size());
        return new Scope(null, null, expertId, assigned, false);
    }

    /**
     * 把可见范围套到册子查询条件上
     *
     * <p>四个分支：只看专业 → 加 major_id 条件；只看学院 → 加 college_id 条件；
     * 只看本人被分配的册子（评审专家）→ 加 submission_id in 条件；
     * 不受限 → 不加条件。受限但归属取不到（异常情况、或专家一条可读分配单都没有）
     * 时加恒假条件，查不出任何数据。
     *
     * @param wrapper 查询条件
     */
    public void applyScope(LambdaQueryWrapper<EvalSubmission> wrapper)
    {
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return;
        }
        if (scope.byMajor())
        {
            wrapper.eq(EvalSubmission::getMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege())
        {
            wrapper.eq(EvalSubmission::getCollegeId, scope.collegeId());
            return;
        }
        if (scope.byExpert())
        {
            List<Long> ids = scope.assignedSubmissionIds();
            if (ids == null || ids.isEmpty())
            {
                // 空集合不能直接交给 in()：MyBatis-Plus 会生成 in ()，SQL 语法错。
                // 与下面的异常态同一条口径 —— 查不出数据，而不是不限。
                wrapper.apply("1 = 0");
                return;
            }
            wrapper.in(EvalSubmission::getSubmissionId, ids);
            return;
        }
        wrapper.apply("1 = 0");
    }

    /**
     * 判断当前用户能否看到某份册子
     *
     * <p>与 {@link #applyScope} 同一套规则，供详情/初审这类「按 ID 直取」的场景使用——
     * 这类接口没有列表条件可加，只能在取到对象后复核一次，否则专业负责人
     * 改一下 URL 里的 ID 就能看到别的专业的册子；评审专家同理，
     * 否则他能拿任意 submissionId 读走别专业的整包材料。
     *
     * @param submission 册子
     * @return 不可见时返回中文原因，可见返回 null
     */
    public String visibleError(EvalSubmission submission)
    {
        if (submission == null)
        {
            return "没有此册子";
        }
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return null;
        }
        if (scope.byMajor())
        {
            return scope.majorId().equals(submission.getMajorId())
                    ? null : "无权查看其他专业的册子";
        }
        if (scope.byCollege())
        {
            return scope.collegeId().equals(submission.getCollegeId())
                    ? null : "无权查看其他学院的册子";
        }
        if (scope.byExpert())
        {
            List<Long> ids = scope.assignedSubmissionIds();
            return ids != null && ids.contains(submission.getSubmissionId())
                    ? null : "无权查看未分配给你的册子";
        }
        return "无权查看该册子";
    }

    /**
     * 取当前登录用户ID
     *
     * <p>单独抽出来是为了让取不到用户时不抛异常——若依的 {@code SecurityUtils.getUserId()}
     * 在无认证上下文时会抛，而台账查询在定时任务/系统调用里也可能走到。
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
}
