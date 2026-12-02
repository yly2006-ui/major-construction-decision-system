package com.ruoyi.sztb.fill.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

/**
 * 评审专家的册子可见范围查询 Mapper（模块 04，只读）
 *
 * <p><b>为什么单独开一个 Mapper 而不是把这两条 SQL 塞进 {@link EvalSubmissionMapper}</b>：
 * 本接口要读的是 B 线两张表（{@code eval_expert_account} / {@code eval_review_assign}），
 * 与 eval_submission 这个聚合自己的增删改不在一个语义里。写法与同包
 * {@link FillOptionMapper}、support 层 {@code OrgNameMapper} 同构，故直接用 {@code @Select}，
 * 不另开 XML（resources/mapper/fill/ 下的 XML 是按聚合组织的，只放「写自己的表」那类 SQL）。
 *
 * <p><b>跨线只读纪律</b>：涉及 B 线表时只 SELECT，绝不写（与 {@code OrgNameMapper}、
 * {@code DashboardMapper} 同一口径）。当前 fill/org/imp/batch 四个包对 expert/review 包
 * <b>零 Java import</b>，跨线访问一律走表级裸 SQL；本接口沿用该约定，不注入 B 线 Service
 * （避免新建一条 A→B 的 Java 依赖）。
 *
 * <p><b>为什么需要它</b>：{@code FillPermissionSupport} 的可见范围只认
 * {@code sys_user_ext} 的专业/学院绑定，而专家账号没有绑定（{@code major_id} /
 * {@code college_id} 均为 null），会被判成 unrestricted —— 等于把全校册子对专家开放。
 * 本接口提供「这个人是哪位专家、他被分到哪些册子」两个事实，供守卫收窄。
 *
 * @author ocy
 */
@Repository
public interface FillExpertScopeMapper
{
    /**
     * 按登录用户反查专家档案ID（不是 expert 则返回 null）
     *
     * <p><b>LIMIT 1 不可省</b>：{@code eval_expert_account} 的两个唯一键
     * （{@code uk_ea_batch_login} / {@code uk_ea_batch_expert}）都是<b>批次内</b>唯一，
     * {@code user_id} 上没有唯一约束 —— 同一专家跨批次重复建号时
     * {@code EvalExpertAccountServiceImpl#createAndBindSysUser} 会复用同一个 sys_user
     * （该方法注释已把「跨批次复用」列为预期场景）。一旦出现一个 user_id 对多行，
     * 不限制行数会让本方法映射 {@code Long} 时抛 {@code TooManyResultsException}。
     * B 线 {@code EvalExpertAccountServiceImpl#selectExpertIdByUserId} 同样带 {@code limit 1}。
     *
     * <p>实测（2026-09-29 共享库）：6 个专家账号对 6 个不同 user_id，当前无重复；
     * 该 {@code limit 1} 是防后续跨批次建号的，不是修现有数据。
     *
     * @param userId 若依用户ID
     * @return 专家档案ID，非专家账号返回 null
     */
    @Select("select expert_id from eval_expert_account where user_id = #{userId} limit 1")
    Long selectExpertIdByUserId(@Param("userId") Long userId);

    /**
     * 取该专家「可读材料」的册子ID集合
     *
     * <p><b>排除口径（2026-09-29 拍板：回避要回避读，不只回避写）</b>：
     * <ul>
     *   <li>{@code assign_status} 为 {@code coi_locked}（利益冲突锁定）或
     *       {@code re_assigned}（已改派他人）—— 这两种分配单已经不属于本人，
     *       材料一并不可读。注意此前只有评分侧拦（{@code EvalScoreServiceImpl#checkCoiSubmitted}），
     *       读侧无任何拦截。</li>
     * </ul>
     *
     * <p><b>2026-11-18 移除了「{@code coi_status = 'hit'} 不可读」这一条</b>：命中即封材料的旧口径
     * 与新的触发条件打架。现在三项实质冲突（合作企业 / 横向课题 / 师生关系）命中会把任务锁成
     * {@code coi_locked}，已被上面一条挡住；而「本校任职」命中<b>不触发</b>回避、任务仍在本人名下
     * 正常评审（该项问的是「是否曾在该校毕业或任职」，本校教师几乎全部答「是」），
     * 若继续按 {@code coi_status='hit'} 封材料，专家会卡在「看不到材料、又没被换人」的半路。
     * 命中的事实仍留在 {@code coi_status} 上做留痕与统计，不再兼职封材料。
     *
     * <p>{@code submission_id is not null} 冗余但保留：2026-09-26 起分配单落库前会校验
     * submission_id 存在，此前的老数据不保证，null 混进白名单没有意义。
     *
     * <p>{@code distinct}：同一专家对同一册子可能有多轮分配（不同 round_no），
     * 去重避免 IN 列表膨胀。本表无删除标志，删除为物理删除，故不需要 del_flag 条件。
     *
     * <p>返回空集合是<b>正常业务态</b>而非异常：实测存在全部任务都被锁/改派的专家，
     * 调用方对空集合必须走 fail-closed（查不出数据），不能退化成「不限」。
     *
     * @param expertId 专家档案ID
     * @return 可读册子ID集合，无可读项时为空集合（不会返回 null）
     */
    @Select("select distinct submission_id from eval_review_assign "
            + "where expert_id = #{expertId} "
            + "and submission_id is not null "
            + "and assign_status not in ('coi_locked', 're_assigned')")
    List<Long> selectAssignedSubmissionIds(@Param("expertId") Long expertId);
}
