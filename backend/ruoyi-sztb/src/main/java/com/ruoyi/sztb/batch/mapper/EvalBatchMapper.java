package com.ruoyi.sztb.batch.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import org.springframework.stereotype.Repository;

/**
 * 评审批次 Mapper
 *
 * @author ocy
 */
@Repository
public interface EvalBatchMapper extends BaseMapper<EvalBatch>
{
    /**
     * 统计批次号是否已存在（uk_batch_code）
     *
     * 注意：唯一键不区分任何标志，本表也无 del_flag，故不做过滤。
     *
     * SQL 见 resources/mapper/batch/EvalBatchMapper.xml。
     *
     * @param batchCode 批次号，如 B-2026-2027
     * @return 条数
     */
    long countByCode(@Param("batchCode") String batchCode);

    /**
     * 统计同学年同类型「进行中」的批次数（BR-ACAD-03）
     *
     * 进行中 = stage <> 'archived'。已归档的批次不占用本学年该类型的唯一名额。
     *
     * SQL 见 resources/mapper/batch/EvalBatchMapper.xml。
     *
     * @param yearId 学年ID
     * @param batchType 批次类型，字典 eval_batch_type
     * @return 条数，>0 表示已有进行中的批次，拒绝新建
     */
    long countInProgressByYearType(@Param("yearId") Long yearId, @Param("batchType") String batchType);

    /**
     * 统计该学年下挂了多少批次（学年侧的存在性/占用检查）
     *
     * SQL 见 resources/mapper/batch/EvalBatchMapper.xml。
     *
     * @param yearId 学年ID
     * @return 条数
     */
    long countByYear(@Param("yearId") Long yearId);

    /**
     * 列出批次参评范围内尚未定格快照的专业名（快照守卫用）
     *
     * 参评范围 = eval_batch_major.in_scope_flag='1'；未定格 = eval_submission.snapshot_id 为空。
     * 用于 snapshot → reviewing 迁移前的完整性校验：评审期一旦开始，专家评的必须是定格后的数据。
     *
     * SQL 见 resources/mapper/batch/EvalBatchMapper.xml。
     *
     * @param batchId 批次ID
     * @return 未定格专业名列表（按名称排序），空列表表示全部已定格
     */
    java.util.List<String> selectUnfrozenMajorNames(@Param("batchId") Long batchId);
}
