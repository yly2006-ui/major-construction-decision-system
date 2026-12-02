package com.ruoyi.sztb.snapshot.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictOptionVo;

/**
 * 审定记录 Mapper（模块 06）
 *
 * 一批次一专业一条（uk_verdict_batch_major）。
 *
 * @author yly
 */
public interface EvalVerdictMapper extends BaseMapper<EvalVerdict>
{
    /**
     * 查询某册子的「有效专家评分」：已提交 且 所在分配单为终评（is_final_flag=1）
     *
     * 被冲突锁定（is_final_flag=0）与已重派的旧任务不参与专家均分。
     *
     * @param submissionId 提报册ID
     * @return 评分列表
     */
    @Select("select s.score_id, s.assign_id, s.submission_id, s.major_id, s.batch_id, s.expert_id, s.scale_version, s.total_level, s.overall_judge, s.comment_text, s.comment_ref, s.material_full_flag, s.sign_name, s.sign_org, s.sign_time, s.score_status, s.submit_time, s.is_outlier_flag, s.outlier_z, s.create_by, s.create_time, s.update_by, s.update_time, s.remark from eval_score s "
            + "join eval_review_assign a on a.assign_id = s.assign_id "
            + "where s.submission_id = #{submissionId} and s.score_status = 'submitted' "
            + "and a.is_final_flag = '1' order by s.score_id")
    List<EvalScore> selectFinalScores(@Param("submissionId") Long submissionId);

    /**
     * 查询某册子「有效但尚未提交评分」的评审任务（生成审定的前置校验用）
     *
     * <p>「有效」= {@code is_final_flag='1'}（冲突锁定 / 重派的旧任务已置 0，不该算在待评范围里）。
     * 只要返回非空，说明还有专家没交分，此时生成审定会把「已评那几位」的均分当成整册结论，
     * 而审定一册只能生成一次、生成后无回退路径 —— 所以必须拦在生成之前。
     *
     * <p>评分为空 或 状态不是 submitted 都算未提交（草稿态评分不计入专家均分）。
     *
     * @param submissionId 提报册ID
     * @return 每行含 assignId / expertName；无未提交任务时返回空列表
     */
    @Select("select a.assign_id as assignId, coalesce(e.expert_name, concat('专家#', a.expert_id)) as expertName "
            + "from eval_review_assign a "
            + "left join eval_expert e on e.expert_id = a.expert_id "
            + "left join eval_score s on s.assign_id = a.assign_id "
            + "where a.submission_id = #{submissionId} and a.is_final_flag = '1' "
            + "and (s.score_id is null or s.score_status != 'submitted') "
            + "order by a.assign_id")
    List<Map<String, Object>> selectUnscoredAssigns(@Param("submissionId") Long submissionId);

    /**
     * 查询同专业上一次已审定的记录（滞回带输入：上学年类别）
     *
     * @param majorId 专业ID
     * @param batchId 当前批次ID（取小于它的最近一个）
     * @return 上一次审定记录；无返回 null（首年，跳过滞回）
     */
    @Select("select verdict_id, batch_id, year_id, submission_id, major_id, college_id, snapshot_id, rule_level, expert_avg_level, weighted_score, score_scale, expert_count, expert_outlier_json, l1_hit, l1_detail, l2_hit, l2_detail, l3_category, hit_level, prev_category, hysteresis_note, sys_suggest, sys_suggest_reason, final_category, list_type, observation_flag, observation_years, adjust_flag, adjust_reason, decision_user_id, decision_time, verdict_status, scale_version, param_version, create_by, create_time, update_by, update_time, remark from eval_verdict where major_id = #{majorId} and batch_id < #{batchId} "
            + "and verdict_status = 'approved' order by batch_id desc limit 1")
    EvalVerdict selectPrevApproved(@Param("majorId") Long majorId, @Param("batchId") Long batchId);

    /**
     * 条件流转：仅当审定记录仍处于「预期状态」时才推进状态（并发幂等）
     *
     * 用于闸门提交：先按当前状态做业务校验，再用本方法抢占流转；
     * 影响行数为 0 说明状态已被他人变更（双击 / 并行提交），调用方应报错让用户刷新。
     *
     * @param verdictId 审定记录ID
     * @param nextStatus 目标状态
     * @param expectStatus 预期当前状态（提交校验时读到的那个）
     * @return 影响行数（1=抢占成功，0=已被他人处理）
     */
    @Update("update eval_verdict set verdict_status = #{nextStatus} "
            + "where verdict_id = #{verdictId} and verdict_status = #{expectStatus}")
    int updateStatusIfMatch(@Param("verdictId") Long verdictId,
                            @Param("nextStatus") String nextStatus,
                            @Param("expectStatus") String expectStatus);

    /**
     * 查询审定记录「审定记录ID」下拉候选（「生成决策单」表单用）
     *
     * <p>候选口径与写路径 {@code DecisionOrderServiceImpl#generateByVerdict} 的前置校验严格对齐：
     * {@code verdict_status='approved'} 且 {@code final_category} 非空。候选里选得到的，提交就必须能成功；
     * 候选比写路径更严会让用户找不到本该能生成的那条，更松则会让用户选中后撞一条报错。
     *
     * <p><b>不按 final_category 过滤</b>：培育观察（incubating）同样能生成决策单——它只是不进三张清单
     * （{@code listTypeOf} 返回 null），写路径并不拒绝。这里若顺手滤掉，就比写路径严了。
     *
     * <p>{@code excludeGenerated} 由调用方翻译成「是否包含已生成过决策单的审定」：生成接口对同一审定
     * 记录是幂等的（已生成则直接返回既有单子），候选里留着这类行只会让用户以为「点了没反应」。
     *
     * <p><b>LEFT JOIN 只用来标记、不用来取名称</b>：名称一律由 Service 用 {@code IOrgNameService}
     * 批量回填，不做跨线 JOIN——与本模块其余查询口径一致。JOIN 出的 {@code order_id} 兼作
     * 「已生成」标记下发（{@code includeGenerated=true} 时前端据此置灰）。{@code decision_order}
     * 上 {@code verdict_id} 只有非唯一索引 {@code idx_do_verdict}，看似会放大行数，但
     * {@code uk_do_batch_major} 与 {@code uk_verdict_batch_major} 共同保证一条审定至多一张单子，
     * 故不会出现重复行。
     *
     * <p>{@code limit} 是取数上界（调用方传 Service 的常量）：候选 = 已审定专业数 × 批次数，
     * 全校量级下也就几十到几百行，但仍留个上界防止脏数据把下拉撑爆。
     *
     * <p>列别名逐个写死：本库 mybatis-config.xml 的 mapUnderscoreToCamelCase 是注释掉的（默认 false），
     * 不写别名就全字段为 null。SQL 用 {@code !=} 而非 {@code <>}：注解里的 {@code <script>}
     * 会被当作 XML 解析，尖括号必须转义，直接用 {@code !=} 省掉这层转义、也不会写漏。
     *
     * @param batchId          批次ID，null 表示不过滤
     * @param majorId          专业ID，null 表示不过滤
     * @param collegeId        学院ID，null 表示不过滤
     * @param excludeGenerated 是否滤掉已生成过决策单的审定
     * @param limit            取数上界
     * @return 候选行（按批次倒序、专业、审定记录倒序）
     */
    @Select("<script>"
            + "select v.verdict_id as verdictId, v.batch_id as batchId, v.year_id as yearId, "
            + "v.major_id as majorId, v.college_id as collegeId, v.final_category as finalCategory, "
            + "v.weighted_score as weightedScore, o.order_id as orderId, o.order_code as orderCode "
            + "from eval_verdict v "
            + "left join decision_order o on o.verdict_id = v.verdict_id "
            + "where v.verdict_status = 'approved' "
            + "and v.final_category is not null and v.final_category != '' "
            + "<if test='excludeGenerated'>and o.order_id is null </if>"
            + "<if test='batchId != null'>and v.batch_id = #{batchId} </if>"
            + "<if test='majorId != null'>and v.major_id = #{majorId} </if>"
            + "<if test='collegeId != null'>and v.college_id = #{collegeId} </if>"
            + "order by v.batch_id desc, v.major_id, v.verdict_id desc "
            + "limit #{limit}"
            + "</script>")
    List<EvalVerdictOptionVo> selectOrderCandidates(@Param("batchId") Long batchId,
                                                    @Param("majorId") Long majorId,
                                                    @Param("collegeId") Long collegeId,
                                                    @Param("excludeGenerated") boolean excludeGenerated,
                                                    @Param("limit") int limit);
}
