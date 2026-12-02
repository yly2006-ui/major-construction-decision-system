package com.ruoyi.sztb.snapshot.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalEvidenceCheck;

/**
 * 佐证抽验 Mapper（模块 06）
 *
 * 唯一键 uk_ec_batch_major_no(batch_id, major_id, sample_no)。
 *
 * @author yly
 */
public interface EvalEvidenceCheckMapper extends BaseMapper<EvalEvidenceCheck>
{
    /**
     * 统计同专业下已出最终结论的抽验中，不合格的条数（不合格率计算用）
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @return 不合格条数
     */
    @Select("select count(*) from eval_evidence_check where batch_id = #{batchId} "
            + "and major_id = #{majorId} and final_result = 'reject'")
    long countRejected(@Param("batchId") Long batchId, @Param("majorId") Long majorId);

    /**
     * 统计同专业下已出最终结论的抽验总条数
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @return 总条数
     */
    @Select("select count(*) from eval_evidence_check where batch_id = #{batchId} "
            + "and major_id = #{majorId} and final_result is not null")
    long countConcluded(@Param("batchId") Long batchId, @Param("majorId") Long majorId);
}
