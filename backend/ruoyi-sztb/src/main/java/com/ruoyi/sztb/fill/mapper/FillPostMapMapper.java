package com.ruoyi.sztb.fill.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import org.springframework.stereotype.Repository;

/**
 * 岗位图核心岗位清单 Mapper（模块 04 / T04-3）
 *
 * <p>样本企业（fill_post_enterprise）与数据来源勾选的增删会牵动本表的派生列
 * sample_count / sample_ok_flag / source_enough_flag：前两列由服务层按样本企业现算后回填，
 * 来源充分标记由服务层在同一事务里调 {@link #refreshSourceEnoughFlag(Long, int)} 回填。
 *
 * 自定义 SQL 见 resources/mapper/fill/FillPostMapMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface FillPostMapMapper extends BaseMapper<FillPostMap>
{
    /**
     * 统计该册子已填几个核心岗位
     *
     * <p>用于列表页计数与提交校验探针（「一个岗位都没填」要阻断提交）。
     *
     * @param submissionId 册子ID
     * @return 岗位条数
     */
    long countBySubmission(@Param("submissionId") Long submissionId);

    /**
     * 回填「数据来源是否充分」标记（BR-FILL-03 要求来源类别 ≥2）
     *
     * <p>source_flags 是逗号分隔多选，类别数 = 逗号数 + 1。
     * 该值为空或 NULL 时置 '0'——空串按公式也会算出 1，若不显式排除，
     * 「一个来源都没选」会被误判成「已选 1 类」。
     *
     * <p>阈值由参数 {@code evidenceFloor.postSourceKinds}（默认 2）传入，服务层不在本方法里写死。
     *
     * @param postId 岗位行ID
     * @param sourceKinds 达标所需的来源类别数（参数 evidenceFloor.postSourceKinds）
     * @return 影响行数（1=回填成功，0=岗位行不存在）
     */
    int refreshSourceEnoughFlag(@Param("postId") Long postId, @Param("sourceKinds") int sourceKinds);
}
