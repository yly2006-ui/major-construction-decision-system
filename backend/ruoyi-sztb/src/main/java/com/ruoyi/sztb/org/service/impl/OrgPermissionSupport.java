package com.ruoyi.sztb.org.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * 模块 01 行级可见范围判定（专业候选下拉）
 *
 * <p><b>为什么需要它。</b>{@code /sztb/org/major/list} 是模块 01 的专业台账列表，
 * 同时也是**全仓的专业名称字典**（约 16 处前端调用点：工单、异议、导入明细、能力点、
 * 课程、链申请、批次参评范围、专家 COI、用户绑定、{@code CollegeMajorCascade} 等）。
 * 这些调用点里有两页对学院管理员**明确是全校口径** —— {@code DimCapabilityPointController}
 * 与 {@code DimCourseController} 的注释都写着「能力点 / 课程主数据全校共享」，
 * 学院管理员在那边看到的确实是别院专业的能力点与课程，那些行的「专业」列名就靠本接口映射。
 * 所以 {@code /list} 一旦收成本院，那两页的专业名会直接退化成裸数字（与
 * {@code /options/dept}「部门是全校共用主数据，下拉必须给全量」是同一条口径）。
 *
 * <p>但 {@code /list} 又被工单页、异议页拿去当**筛选下拉**，而这两个页面的列表已经
 * 按本院 / 本专业收窄（{@code ImpPermissionSupport}）—— 于是受限账号的下拉里绝大多数
 * 专业一选就是空表。这正是 {@code DqTicketImportBatchVo} 记的那个病：
 * 「受限账号拿全量候选当筛选项，会选到查不出数据的批次」。
 *
 * <p><b>结论：{@code /list} 不动，另开 {@code /sztb/org/major/options/major}。</b>
 * 一条接口两个用途（名称字典 vs 筛选候选）时，收窄只能加在后者身上 ——
 * 这也是 {@code DqTicketController} 那句「两个下拉用途不同，不要互换」的同一层意思。
 *
 * <p><b>三级口径</b>（与 {@code VerdictPermissionSupport} 逐条对齐）：
 * <ul>
 *   <li><b>专业负责人</b>（{@code sys_user_ext.major_id} 非空）：只有本专业，
 *       优先于学院绑定——两条绑定同时存在时按专业收窄。</li>
 *   <li><b>学院管理员</b>（{@code major_id} 为空、{@code college_id} 非空）：只有本院。</li>
 *   <li><b>教务处 / 校领导 / 超管</b>（两条绑定都为空）：不受限，全校候选。</li>
 *   <li><b>拿不准就少给看</b>：取不到用户 ID（未登录 / 定时任务），或受限但归属
 *       解析不出来时，加恒假条件让查询查不出任何数据（fail-closed，与模块 03 / 04 / 06
 *       同一方向）。</li>
 * </ul>
 *
 * <p><b>本类是第四个收窄模块 —— 按规矩该抽公共类了，但这次没抽。</b>
 * {@code VerdictPermissionSupport}（模块 06）的类注释立的判据是「等第四个模块也要收窄时再抽」，
 * 本类正好是第四个。暂不抽的理由：四家共用的部分只有 {@link #currentScope()} 那十来行
 * （两次 {@code sys_user_ext} 查询 + 一个 record），而「套到查询上」四家各不相同
 * —— 模块 04 收册子、03 收工单 / 异议 / 导入行（多一条「责任人也是自己」）、
 * 06 收审定与规则分、本类只有 {@code org_major} 直列的一条 {@code eq}。
 * 为一个十来行的共用段去动那三份**已过运行期验证**的代码（模块 04 于 2026-09-28 跑过
 * 11 个用例、模块 03 于 2026-09-29 跑过 9 个），收益盖不过风险。
 * <b>这笔账记在这里：等第五个模块出现（或某天要给 {@code Scope} 加第三种归属维度）时必须还。</b>
 *
 * @author ocy
 */
@Component
public class OrgPermissionSupport
{
    private static final Logger log = LoggerFactory.getLogger(OrgPermissionSupport.class);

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
            log.warn("取不到当前登录用户，模块 01 专业候选按不可见处理");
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
     * 在无认证上下文时会抛，而候选查询在定时任务 / 系统调用里也可能走到。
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

    /**
     * 把可见范围套到专业候选查询条件上
     *
     * <p>{@code org_major} 有 {@code college_id} 直列，所以学院分支直接收该列，
     * 不必像模块 06 的规则分那样经 {@code org_major} 反查专业集合。
     *
     * <p>受限但解析不出归属时加 {@code 1 = 0}：下拉为空而不是退回全校 ——
     * 与模块 03 / 04 / 06 同一方向。
     *
     * @param wrapper 查询条件
     */
    public void applyMajorScope(LambdaQueryWrapper<OrgMajor> wrapper)
    {
        Scope scope = currentScope();
        if (scope.unrestricted())
        {
            return;
        }
        if (scope.byMajor())
        {
            wrapper.eq(OrgMajor::getMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege())
        {
            wrapper.eq(OrgMajor::getCollegeId, scope.collegeId());
            return;
        }
        wrapper.apply("1 = 0");
    }
}
