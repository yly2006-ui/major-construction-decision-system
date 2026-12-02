package com.ruoyi.sztb.expert.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignOptionVo;

/**
 * 评审任务分配 Mapper
 *
 * 下面三个 count 是给「删除分配前的引用检查」用的：
 * COI 问卷、冲突日志、评分都通过 assign_id 挂在分配单下面，
 * 一旦有引用就不允许删除分配，否则那些记录会成为孤儿。
 *
 * 末尾五个是「批次评审进度」页（P11a）的统计与明细查询。
 *
 * @author yly
 */
public interface EvalReviewAssignMapper extends BaseMapper<EvalReviewAssign>
{
    /**
     * 统计该分配单下有多少条 COI 问卷
     *
     * @param assignId 分配ID
     * @return 条数
     */
    @Select("select count(*) from eval_coi_survey where assign_id = #{assignId}")
    long countCoiSurvey(@Param("assignId") Long assignId);

    /**
     * 统计该分配单下有多少条冲突处置日志
     *
     * @param assignId 分配ID
     * @return 条数
     */
    @Select("select count(*) from eval_conflict_log where assign_id = #{assignId}")
    long countConflictLog(@Param("assignId") Long assignId);

    /**
     * 统计该分配单下有多少条评分记录
     *
     * @param assignId 分配ID
     * @return 条数
     */
    @Select("select count(*) from eval_score where assign_id = #{assignId}")
    long countScore(@Param("assignId") Long assignId);

    /**
     * 统计指定分配编码是否已存在
     *
     * @param assignCode 分配编码
     * @return 条数
     */
    @Select("select count(*) from eval_review_assign where assign_code = #{assignCode}")
    long countByCode(@Param("assignCode") String assignCode);

    /**
     * 批次简要信息（评审进度页的抬头）
     *
     * <p>读的是 A 线 {@code eval_batch}，**只 SELECT**（跨线只读纪律）。
     * 本 Mapper 同时读 assign 表与 batch 表，与 {@code DashboardMapper} 同一惯例：
     * **按用途划分 Mapper，而非按表划分**。
     *
     * @param batchId 批次ID
     * @return 含 batchId / batchCode / batchName / stage，批次不存在返回 null
     */
    @Select("SELECT batch_id AS batchId, batch_code AS batchCode, batch_name AS batchName, stage AS stage "
            + "FROM eval_batch WHERE batch_id = #{batchId}")
    Map<String, Object> selectBatchBrief(@Param("batchId") Long batchId);

    /**
     * 批次内的评审任务总数（评审进度页的分母）
     *
     * @param batchId 批次ID
     * @param collegeId 学院ID，null 表示不过滤（教务处/超管全校视角）
     * @return 条数
     */
    @Select("<script>SELECT COUNT(*) FROM eval_review_assign WHERE batch_id = #{batchId}"
            + "<if test='collegeId != null'> AND college_id = #{collegeId}</if></script>")
    int countByBatch(@Param("batchId") Long batchId, @Param("collegeId") Long collegeId);

    /**
     * 批次内已提交的评审任务数
     *
     * <p>以 {@code assign_status='submitted'} 为准（与驾驶舱评审进度同口径），
     * 不看 {@code submit_time}：状态是业务真值，时间只是留痕。
     *
     * @param batchId 批次ID
     * @param collegeId 学院ID，null 表示不过滤
     * @return 条数
     */
    @Select("<script>SELECT COUNT(*) FROM eval_review_assign "
            + "WHERE batch_id = #{batchId} AND assign_status = 'submitted'"
            + "<if test='collegeId != null'> AND college_id = #{collegeId}</if></script>")
    int countSubmittedByBatch(@Param("batchId") Long batchId, @Param("collegeId") Long collegeId);

    /**
     * 批次内**逾期未提交**的任务数
     *
     * <p>逾期 = 已过评分截止时间 且 尚未提交。两个条件缺一不可：
     * 只看 {@code deadline_at < NOW()} 会把已提交的旧任务也算成逾期。
     *
     * @param batchId 批次ID
     * @param collegeId 学院ID，null 表示不过滤
     * @return 条数
     */
    @Select("<script>SELECT COUNT(*) FROM eval_review_assign "
            + "WHERE batch_id = #{batchId} AND submit_time IS NULL "
            + "AND deadline_at IS NOT NULL AND deadline_at &lt; NOW()"
            + "<if test='collegeId != null'> AND college_id = #{collegeId}</if></script>")
    int countOverdueByBatch(@Param("batchId") Long batchId, @Param("collegeId") Long collegeId);

    /**
     * 批次内因利益冲突被锁定的任务数
     *
     * <p>这类任务<b>不能评分</b>（等教务处重派或豁免），所以既不算「待评」也不算「已完成」，
     * 必须单列。漏掉它会让 {@code total - done} 算出虚高的待评数、
     * 且「已评 + 待评 + 冲突锁定」三列相加超过总数。
     *
     * @param batchId 批次ID
     * @param collegeId 学院ID，null 表示不过滤
     * @return 条数
     */
    @Select("<script>SELECT COUNT(*) FROM eval_review_assign "
            + "WHERE batch_id = #{batchId} AND assign_status = 'coi_locked'"
            + "<if test='collegeId != null'> AND college_id = #{collegeId}</if></script>")
    int countCoiLockedByBatch(@Param("batchId") Long batchId, @Param("collegeId") Long collegeId);

    /**
     * 批次内逾期未提交的任务清单（含挂起的专家，供催办）
     *
     * <p>只取 ID 与时间，**专家姓名由 Service 用 {@code OrgNameMapper} 批量回填**，不做 JOIN。
     *
     * @param batchId 批次ID
     * @param collegeId 学院ID，null 表示不过滤
     * @return 每行含 assignId / assignCode / expertId / deadlineAt
     */
    @Select("<script>SELECT assign_id AS assignId, assign_code AS assignCode, expert_id AS expertId, "
            + "deadline_at AS deadlineAt FROM eval_review_assign "
            + "WHERE batch_id = #{batchId} AND submit_time IS NULL "
            + "AND deadline_at IS NOT NULL AND deadline_at &lt; NOW()"
            + "<if test='collegeId != null'> AND college_id = #{collegeId}</if>"
            + " ORDER BY deadline_at</script>")
    List<Map<String, Object>> selectOverdueByBatch(@Param("batchId") Long batchId, @Param("collegeId") Long collegeId);

    /**
     * 批次内任务明细（评审进度页的表格）
     *
     * <p>取数上界 {@code LIMIT 500}：一个批次的分配单 = 参评专业 × 每专业评委数（默认 3），
     * 全校 200 个专业也只 600 条；设上限是防止异常数据把响应撑爆。
     * 需要完整分页列表时走 {@code /sztb/expert/assign/list}（支持 batchId 精确查询 + 分页）。
     *
     * @param batchId 批次ID
     * @param collegeId 学院ID，null 表示不过滤（教务处/超管全校视角）
     * @return 每行含 assignId / assignCode / expertId / majorId / coiStatus / assignStatus / submitTime / deadlineAt
     */
    @Select("<script>SELECT assign_id AS assignId, assign_code AS assignCode, expert_id AS expertId, "
            + "major_id AS majorId, coi_status AS coiStatus, assign_status AS assignStatus, "
            + "submit_time AS submitTime, deadline_at AS deadlineAt FROM eval_review_assign "
            + "WHERE batch_id = #{batchId}"
            + "<if test='collegeId != null'> AND college_id = #{collegeId}</if>"
            + " ORDER BY assign_id LIMIT 500</script>")
    List<Map<String, Object>> selectTasksByBatch(@Param("batchId") Long batchId, @Param("collegeId") Long collegeId);

    /**
     * 挑选「COI 回避后可直接更换」的候选专家（2026-11-18 放宽版 v2）
     *
     * <p>候选池 = <b>任意批次建过登录账号</b>的 active 专家（存在 {@code user_id} 非空的账号记录）。
     * 排除三类人：
     * <ol>
     *   <li>本次申报回避的专家本人；</li>
     *   <li>已经在该册子上有未撤销任务的人（一册一专家只派一次，重复派会被 uk 挡住）；</li>
     *   <li>已经对该专业申报过回避的人（换上去等于换个撞车的人）。</li>
     * </ol>
     *
     * <p><b>2026-11-18 v2 相比上一版又放宽两点（原条件过严，测试批次出现「一个人都换不了」）：</b>
     * <ul>
     *   <li><b>不再按 {@code account_status} 硬过滤 disabled/expired</b>，改成排序优先级。
     *       依据：登录链路（{@code /login} → 若依）并不校验该字段，实测 disabled 账号可以正常登录；
     *       账号状态是管理标记，不是可用性前提。硬过滤会把池子从 11 人缩到 7 人。
     *       但「有可用账号」的专家仍排在最前，避免优先派给账号已停用的人。</li>
     *   <li>负载统计补上 {@code scoring}（评分中）：原先只算 assigned/accepted，
     *       候选人一旦都进入评分阶段，计数全为 0，排序退化成按 expert_id 挑人。</li>
     * </ul>
     *
     * <p>仍然保留的硬前提：该专家<b>必须存在 user_id 非空的账号记录</b>——没有账号就登录不了，
     * 派给他等于把任务丢进黑洞（这比停在 coi_locked 更难排查）。实测 26 个 active 专家中只有 11 人建过号。
     *
     * <p>排序优先级：① 有可用账号（enabled/created 计数多者优先）→ ② 本批次建过号 →
     * ③ 本批次在评任务数少 → ④ expert_id 小。
     *
     * @param batchId        批次ID（不再过滤账号，仅用于排序优先与在评任务计数）
     * @param majorId        专业ID
     * @param submissionId   册子ID
     * @param excludeExpertId 需排除的专家ID（申报回避者）
     * @return 候选专家ID，无候选返回 null
     */
    @Select("SELECT e.expert_id FROM eval_expert e "
            + "WHERE e.del_flag = '0' AND e.expert_status = 'active' "
            + " AND e.expert_id <> #{excludeExpertId} "
            + " AND EXISTS (SELECT 1 FROM eval_expert_account ea WHERE ea.expert_id = e.expert_id "
            + "     AND ea.user_id IS NOT NULL) "
            + " AND NOT EXISTS (SELECT 1 FROM eval_review_assign a WHERE a.submission_id = #{submissionId} "
            + "     AND a.expert_id = e.expert_id AND a.assign_status <> 'cancelled') "
            + " AND NOT EXISTS (SELECT 1 FROM eval_coi_survey s WHERE s.batch_id = #{batchId} "
            + "     AND s.major_id = #{majorId} AND s.expert_id = e.expert_id AND s.declare_avoid = '1') "
            + "ORDER BY "
            + " (SELECT COUNT(*) FROM eval_expert_account ea2 WHERE ea2.expert_id = e.expert_id "
            + "     AND ea2.account_status NOT IN ('disabled', 'expired')) DESC, "
            + " (SELECT COUNT(*) FROM eval_expert_account ea3 WHERE ea3.expert_id = e.expert_id "
            + "     AND ea3.batch_id = #{batchId}) DESC, "
            + " (SELECT COUNT(*) FROM eval_review_assign a2 WHERE a2.batch_id = #{batchId} "
            + "     AND a2.expert_id = e.expert_id AND a2.assign_status IN ('assigned', 'accepted', 'scoring')) ASC, "
            + " e.expert_id ASC LIMIT 1")
    Long selectReassignExpertId(@Param("batchId") Long batchId, @Param("majorId") Long majorId,
                                @Param("submissionId") Long submissionId,
                                @Param("excludeExpertId") Long excludeExpertId);

    /**
     * 某专家在某批次某专业下已用过的最大轮次（自动重派算新轮次用）
     *
     * <p>{@code uk_ra_batch_major_expert_round} 是 (batch, major, expert, round) 唯一，
     * 自动重派时若只把「原单轮次 + 1」，而新专家在同一批次同一专业已手工填过更大的轮次，
     * 插入会撞唯一键、整笔 COI 提交事务回滚。故先取该专家在此组合下的最大轮次再取值。
     *
     * @param batchId  批次ID
     * @param majorId  专业ID
     * @param expertId 专家ID
     * @return 已用最大轮次，无记录返回 0
     */
    @Select("SELECT COALESCE(MAX(round_no), 0) FROM eval_review_assign "
            + "WHERE batch_id = #{batchId} AND major_id = #{majorId} AND expert_id = #{expertId}")
    Integer selectMaxRound(@Param("batchId") Long batchId, @Param("majorId") Long majorId,
                           @Param("expertId") Long expertId);

    /**
     * 统计批次是否存在（写分配单前的引用校验，2026-09-26 补：A 线批次模块已上线）
     *
     * @param batchId 批次ID
     * @return 条数（0=不存在）
     */
    @Select("SELECT COUNT(*) FROM eval_batch WHERE batch_id = #{batchId}")
    long countBatchById(@Param("batchId") Long batchId);

    /**
     * 统计册子是否存在（写分配单前的引用校验，2026-09-26 补：A 线填报模块已上线）
     *
     * @param submissionId 册子ID
     * @return 条数（0=不存在）
     */
    @Select("SELECT COUNT(*) FROM eval_submission WHERE submission_id = #{submissionId}")
    long countSubmissionById(@Param("submissionId") Long submissionId);

    /**
     * 新增 COI 问卷表单的「评审任务」候选（下拉用）
     *
     * <p>默认滤掉已申报过问卷的任务：{@code uk_coi_assign} 是唯一键、服务层也有一道
     * {@code countByAssign} 校验，把这类任务放进下拉只会让用户选中后被拒。
     * {@code includeSurveyed=true} 时全量返回，并带回 {@code surveyId} 供前端置灰。
     *
     * <p>只出键值 + 状态 + {@code surveyId}，<b>名称一律由 Service 用 {@code IOrgNameService}
     * 批量回填</b>，不做 JOIN —— 与本 Mapper 其余查询、以及 {@code selectOverdueByBatch}
     * 的口径一致（跨线只读纪律下，A 线的名称统一走 OrgNameMapper）。
     *
     * <p>{@code LIMIT 500} 是取数上界：候选 = 参评专业 × 每专业评委数 × 未申报批次，
     * 全校量级下可能上千，而下拉本身也塞不下。需要更窄的范围请按 batchId / expertId 过滤。
     *
     * @param batchId        批次ID，null 表示不过滤
     * @param expertId       专家ID，null 表示不过滤（教务处视角）
     * @param includeSurveyed 是否包含已申报过 COI 问卷的任务
     * @return 候选行（按 batch_id、assign_id 升序）
     */
    @Select("<script>SELECT a.assign_id AS assignId, a.assign_code AS assignCode, a.batch_id AS batchId, "
            + "a.expert_id AS expertId, a.major_id AS majorId, a.college_id AS collegeId, a.round_no AS roundNo, "
            + "a.assign_status AS assignStatus, a.coi_status AS coiStatus, s.survey_id AS surveyId "
            + "FROM eval_review_assign a "
            + "LEFT JOIN eval_coi_survey s ON s.assign_id = a.assign_id "
            + "WHERE 1 = 1"
            + "<if test='batchId != null'> AND a.batch_id = #{batchId}</if>"
            + "<if test='expertId != null'> AND a.expert_id = #{expertId}</if>"
            + "<if test='!includeSurveyed'> AND s.survey_id IS NULL</if>"
            + " ORDER BY a.batch_id, a.assign_id LIMIT 500</script>")
    List<EvalReviewAssignOptionVo> selectCoiCandidates(@Param("batchId") Long batchId,
                                                      @Param("expertId") Long expertId,
                                                      @Param("includeSurveyed") boolean includeSurveyed);
}
