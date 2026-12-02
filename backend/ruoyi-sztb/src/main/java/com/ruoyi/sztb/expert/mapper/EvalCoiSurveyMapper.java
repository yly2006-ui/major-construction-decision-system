package com.ruoyi.sztb.expert.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiPendingVo;

/**
 * COI 问卷 Mapper
 *
 * @author yly
 */
public interface EvalCoiSurveyMapper extends BaseMapper<EvalCoiSurvey>
{
    /**
     * 统计某评审任务下的问卷数（用于唯一性校验，排除自身）
     *
     * @param assignId 评审任务ID
     * @param excludeId 需排除的问卷ID（新增传 null）
     * @return 条数
     */
    @Select("select count(*) from eval_coi_survey where assign_id = #{assignId} "
            + "and (#{excludeId} is null or survey_id <> #{excludeId})")
    long countByAssign(@Param("assignId") Long assignId, @Param("excludeId") Long excludeId);

    /**
     * 查询某专家名下「问卷缺失或未提交」的评审任务（COI 批量申报的待办清单）
     *
     * <p>用一条 left join 出结果，不走分页、不做逐行查询；已提交问卷的任务不在其中。
     * 列别名按 VO 字段名给全，避免依赖全局的驼峰映射开关。
     *
     * <p>同时排除三类「补报也没意义」的任务（eval_assign_status）：
     * {@code submitted} 评分已提交（COI 是评分的前置条件，事后补报改变不了任何结论）、
     * {@code re_assigned} 已重派（任务不在本人名下）、
     * {@code exempted} 人工豁免（冲突已由教务处处置）。
     *
     * @param expertId 专家ID
     * @return 待申报任务列表（含已有草稿的问卷ID/命中/回避/四项答案，无草稿时这几个字段为 null）
     */
    @Select("select a.assign_id as assignId, a.assign_code as assignCode, a.expert_id as expertId, "
            + "a.batch_id as batchId, a.major_id as majorId, a.assign_status as assignStatus, "
            + "a.coi_status as coiStatus, s.survey_id as surveyId, "
            + "s.submit_time as surveySubmitTime, s.hit_flag as surveyHitFlag, "
            + "s.declare_avoid as surveyDeclareAvoid, "
            + "s.q_graduate as qGraduate, s.q_enterprise as qEnterprise, "
            + "s.q_project as qProject, s.q_student as qStudent "
            + "from eval_review_assign a "
            + "left join eval_coi_survey s on s.assign_id = a.assign_id "
            + "where a.expert_id = #{expertId} "
            + "and (s.survey_id is null or s.submit_time is null) "
            + "and a.assign_status not in ('submitted', 're_assigned', 'exempted') "
            + "order by a.batch_id desc, a.assign_id desc")
    List<EvalCoiPendingVo> selectPendingByExpert(@Param("expertId") Long expertId);
}
