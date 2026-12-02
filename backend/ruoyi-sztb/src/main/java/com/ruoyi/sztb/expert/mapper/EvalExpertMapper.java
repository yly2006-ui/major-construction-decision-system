package com.ruoyi.sztb.expert.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;

/**
 * 专家档案 Mapper
 *
 * 这里的几个 count 方法是给「删除专家前的引用检查」用的：
 * 专家一旦参与过评审，就不允许删除（只能停用），否则会留下指向已删专家的
 * 任务分配与评分记录。这几个表将来会有各自的 Mapper，届时可改为调用它们的
 * selectCount，这里先以最小 SQL 实现，避免提前引入一堆空壳 Mapper。
 *
 * @author yly
 */
public interface EvalExpertMapper extends BaseMapper<EvalExpert>
{
    /**
     * 统计该专家被分配过多少条评审任务
     *
     * @param expertId 专家ID
     * @return 条数
     */
    @Select("select count(*) from eval_review_assign where expert_id = #{expertId}")
    long countReviewAssign(@Param("expertId") Long expertId);

    /**
     * 统计该专家产生过多少条评分记录
     *
     * @param expertId 专家ID
     * @return 条数
     */
    @Select("select count(*) from eval_score where expert_id = #{expertId}")
    long countScore(@Param("expertId") Long expertId);

    /**
     * 统计该专家登记过多少条企业关系
     *
     * @param expertId 专家ID
     * @return 条数
     */
    @Select("select count(*) from eval_expert_relation where expert_id = #{expertId}")
    long countRelation(@Param("expertId") Long expertId);

    /**
     * 统计指定专家编码是否已存在（含已逻辑删除的，因为唯一键不区分 del_flag）
     *
     * @param expertCode 专家编码
     * @return 条数
     */
    @Select("select count(*) from eval_expert where expert_code = #{expertCode}")
    long countByCode(@Param("expertCode") String expertCode);
}
