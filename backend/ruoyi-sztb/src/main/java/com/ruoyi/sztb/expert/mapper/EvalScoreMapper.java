package com.ruoyi.sztb.expert.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;

/**
 * 专家评分 Mapper（模块 05）
 *
 * 评分是评审链路的叶子节点，没有下游表引用它，故无需引用检查；
 * 其明细 eval_score_dim 由服务层级联维护。
 *
 * @author yly
 */
public interface EvalScoreMapper extends BaseMapper<EvalScore>
{
    /**
     * 统计某评审任务下的评分条数（唯一性校验用）
     *
     * @param assignId 评审任务ID
     * @param excludeScoreId 排除的评分ID，可为 null
     * @return 条数
     */
    @Select("select count(*) from eval_score where assign_id = #{assignId} "
            + "and (#{excludeScoreId} is null or score_id != #{excludeScoreId})")
    int countByAssign(@Param("assignId") Long assignId, @Param("excludeScoreId") Long excludeScoreId);
}
