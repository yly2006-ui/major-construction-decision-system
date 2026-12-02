package com.ruoyi.sztb.expert.service;

import java.util.List;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignOptionVo;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignVo;

/**
 * 评审任务分配服务（模块 05）
 *
 * 分配单是专家打分的入口，COI 问卷、冲突日志、评分都挂在它下面，
 * 因此删除受限：只要有下游记录引用就不允许删，只能改状态。
 *
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalReviewAssignService
{
    /**
     * 查询评审任务分配列表
     *
     * @param query 查询条件（batchId / majorId / expertId / roundNo / assignStatus / coiStatus 精确，assignCode 模糊）
     * @return 分配列表
     */
    List<EvalReviewAssign> selectAssignList(EvalReviewAssign query);

    /**
     * 按ID查询评审任务分配
     *
     * @param assignId 分配ID
     * @return 分配记录，不存在返回 null
     */
    EvalReviewAssign selectAssignById(Long assignId);

    /**
     * 新增评审任务分配
     *
     * 校验：专家必须存在；批次/提报册/专业必填；分配状态与 COI 状态须在字典内；
     * 同一批次下同一专家对同一专业同一轮次只能有一条。
     *
     * <p><b>COI 口径</b>：分配单不做自动匹配——是否冲突以专家自报问卷为准
     * （问卷提交申报回避后由 {@code submitSurvey} 联动锁定任务）。
     * 自动匹配能力已实现，但当前不在本链路调用。
     *
     * @param assign 分配记录
     * @return 影响行数
     */
    int insertAssign(EvalReviewAssign assign);

    /**
     * 修改评审任务分配
     *
     * 改动批次/专业/专家/轮次时会重新做唯一性校验（排除自身）。
     *
     * @param assign 分配记录（assignId 必填）
     * @return 影响行数
     */
    int updateAssign(EvalReviewAssign assign);

    /**
     * 删除评审任务分配（物理删除）
     *
     * 防孤儿：已有 COI 问卷 / 冲突日志 / 评分引用时拒绝删除。
     *
     * @param assignId 分配ID
     * @return 影响行数
     */
    int deleteAssignById(Long assignId);

    /**
     * 同步分配单的 COI 相关状态（供 COI 问卷提交 / 冲突处置调用）
     *
     * 问卷提交后据 hit_flag 置 coiStatus 为 hit/cleared；
     * 冲突处置的 locked / re_assigned 会同时改 assignStatus。
     * 这是内部联动入口，会写审计（action = assign.coi_sync）。
     *
     * @param assignId 分配ID
     * @param coiStatus 目标 COI 状态，可为 null（表示不改），见 eval_coi_status 字典
     * @param assignStatus 目标分配状态，可为 null（表示不改），见 eval_assign_status 字典
     * @return 影响行数；两者都为空或与现值相同返回 0
     */
    int syncCoiState(Long assignId, String coiStatus, String assignStatus);

    /**
     * 评分提交后回写分配单（供专家评分模块调用的内部联动入口）
     *
     * 把任务状态置为「已提交」并写入提交时间。任务状态与时间归分配模块维护，
     * 评分模块不直接改分配单，避免两个模块各写一半。
     *
     * @param assignId 分配ID
     * @param submitTime 提交时间，为空则取当前时间
     * @return 影响行数
     */
    int markScoreSubmitted(Long assignId, java.util.Date submitTime);

    /**
     * 撤销评审任务（教务处主动作废某个专家不用评了）
     *
     * <p>撤销后 {@code assign_status='cancelled'}、{@code is_final_flag='0'}，
     * 该任务退出「有效任务」范围：不再计入专家均分，也不再阻塞「生成审定」的前置校验。
     *
     * <p>已提交评分的任务不允许撤销 —— 分已经产生，撤销会让「已评」变「未评」而评分记录仍在库里，
     * 两边对不上；这类场景应走「重派」。
     *
     * @param assignId 分配ID
     * @param reason 撤销理由（必填，落审计留痕）
     * @return 影响行数
     */
    int cancelAssign(Long assignId, String reason);

    /**
     * 为分配响应补齐展示用名称（专家 / 批次 / 专业 / 学院）
     *
     * <p>B 线业务表只存外键 ID，名称在 B 线 {@code eval_expert} 与 A 线 {@code eval_batch} /
     * {@code org_major} / {@code org_college}。本方法把本页所有 ID 去重后一次性取回名称再回填，
     * <b>不是逐行查库</b>。单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的分配响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalReviewAssignVo> rows);

    /**
     * 新增 COI 问卷表单的「评审任务」候选（下拉，不分页）
     *
     * <p><b>行级收窄是强制的</b>：登录用户若绑定了专家（{@code eval_expert_account.user_id}），
     * 无论前端传什么 expertId，一律只返回本人名下的任务。理由不是"防窥"而是"防选错"——
     * {@code EvalCoiSurveyServiceImpl#insertSurvey} 里的 assertOwnership 会拒绝给别人的任务申报，
     * 候选里出现别人的任务只会让用户选中后撞一条报错。教务处/超管未绑专家，不受影响，按入参过滤。
     *
     * <p>默认滤掉已申报过 COI 问卷的任务（一个任务只能有一份问卷）。
     *
     * @param batchId         批次ID，null 表示不过滤
     * @param expertId        专家ID，null 表示不过滤（教务处按专家筛时传）；登录人绑了专家时被忽略
     * @param includeSurveyed 是否包含已申报过 COI 问卷的任务（true 时这些项的 surveyId 非空，前端应置灰）
     * @return 候选列表（名称已回填），最多 500 条
     */
    List<EvalReviewAssignOptionVo> selectCoiCandidates(Long batchId, Long expertId, boolean includeSurveyed);

    /**
     * COI 申报回避后自动更换专家（2026-11-17 补，测试清单第 6 条「有回避直接更换专家」）
     *
     * <p>旧任务置 {@code assign_status='re_assigned'} 并退出终评汇总（{@code is_final_flag='0'}），
     * 再为同一册子新建一条分配单给候选专家。候选池与排除规则见
     * {@link com.ruoyi.sztb.expert.mapper.EvalReviewAssignMapper#selectReassignExpertId}。
     *
     * <p><b>找不到候选时不抛异常、不改状态</b>：任务维持 {@code coi_locked}，等教务处在
     * 「冲突处置」里人工重派或豁免——回避是专家的权利，不能因为系统没选到人就让他退回可评分状态。
     *
     * @param assignId 原分配单ID
     * @param reason   重派理由（落审计）
     * @return 新分配单ID；无候选或不可重派时返回 null
     */
    Long reassignAfterCoiAvoid(Long assignId, String reason);
}
