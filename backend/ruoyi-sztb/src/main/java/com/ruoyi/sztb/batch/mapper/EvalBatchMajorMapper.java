package com.ruoyi.sztb.batch.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchMajor;
import org.springframework.stereotype.Repository;

/**
 * 批次参评专业范围 Mapper
 *
 * @author ocy
 */
@Repository
public interface EvalBatchMajorMapper extends BaseMapper<EvalBatchMajor>
{
    /**
     * 统计「批次+专业」是否已在本批次范围内（uk_bm_batch_major）
     *
     * 范围生成时用它做幂等判重：已存在的行跳过，重复调用不会产生重复行。
     *
     * SQL 见 resources/mapper/batch/EvalBatchMajorMapper.xml。
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @return 条数
     */
    long countByBatchMajor(@Param("batchId") Long batchId, @Param("majorId") Long majorId);

    /**
     * 统计批次已落范围行数（生成后的自检与统计展示）
     *
     * SQL 见 resources/mapper/batch/EvalBatchMajorMapper.xml。
     *
     * @param batchId 批次ID
     * @return 条数
     */
    long countByBatch(@Param("batchId") Long batchId);

    /**
     * 查本批次的全部专业ID（范围生成的幂等判重用，避免逐行查库）
     *
     * SQL 见 resources/mapper/batch/EvalBatchMajorMapper.xml。
     *
     * @param batchId 批次ID
     * @return 已存在的专业ID列表
     */
    List<Long> selectMajorIdsByBatch(@Param("batchId") Long batchId);
}
