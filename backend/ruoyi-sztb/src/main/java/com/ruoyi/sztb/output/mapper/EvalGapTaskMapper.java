package com.ruoyi.sztb.output.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.output.domain.entity.EvalGapTask;

/**
 * 差异说明任务 Mapper（模块 07）
 *
 * @author yly
 */
public interface EvalGapTaskMapper extends BaseMapper<EvalGapTask>
{
    /**
     * 取某批次某专业的专家终评各维均分档位
     *
     * <p>链路：eval_score_dim → eval_score → eval_review_assign（定位批次+专业）。
     * 只算<b>终评任务</b>的评分：is_final_flag 在 <b>eval_review_assign</b> 上（任务维度），
     * 不在 eval_score 上，别写错表。
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @return 每行 {dimCode, avgLevel}
     */
    @Select("SELECT d.dim_code AS dimCode, AVG(d.anchor_level) AS avgLevel "
            + "FROM eval_score_dim d "
            + "JOIN eval_score s ON s.score_id = d.score_id "
            + "JOIN eval_review_assign a ON a.assign_id = s.assign_id "
            + "WHERE a.batch_id = #{batchId} AND a.major_id = #{majorId} AND a.is_final_flag = '1' "
            + "GROUP BY d.dim_code")
    List<Map<String, Object>> selectExpertDimAvg(@Param("batchId") Long batchId, @Param("majorId") Long majorId);
}

