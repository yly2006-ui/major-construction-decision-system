package com.ruoyi.sztb.expert.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.vo.CoiMatchVo;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;

/**
 * 专家企业关系 Mapper
 *
 * 本 Mapper 有两处只读查询 A 线表（边界约定明确允许，用途均为 COI 冲突比对）：
 * <ul>
 *   <li>{@code dim_sample_enterprise} —— 共享企业库，取企业名称与统一社会信用代码；</li>
 *   <li>{@code fill_industry_evidence} + {@code fill_industry_map} —— 被评专业的产业图链上证据企业。</li>
 * </ul>
 * 只读不写，符合「B 线对 A 线表只读」的边界。
 *
 * @author yly
 */
public interface EvalExpertRelationMapper extends BaseMapper<EvalExpertRelation>
{
    /**
     * 校验企业是否存在于共享企业库
     *
     * @param entId 企业ID
     * @return 存在返回 1，否则 0
     */
    @Select("select count(*) from dim_sample_enterprise where ent_id = #{entId}")
    long countEnterprise(@Param("entId") Long entId);

    /**
     * 统计某专家已登记的关系条数
     *
     * @param expertId 专家ID
     * @return 条数
     */
    @Select("select count(*) from eval_expert_relation where expert_id = #{expertId}")
    long countByExpert(@Param("expertId") Long expertId);

    /**
     * COI 冲突自动匹配
     *
     * 左侧＝专家的企业关系，右侧＝该提报册产业图上的链上证据企业。
     * 分两段 UNION ALL，命中方式分别对应需求里的三档优先级：
     * <ol>
     *   <li><b>uscc</b>：专家关系指向的企业与该册子的证据企业是同一家（等价于统一社会信用代码精确匹配）；</li>
     *   <li><b>name</b>：专家关系登记的是未入库企业（ent_id=0），其名称文本与证据企业名称完全相同；</li>
     *   <li><b>alias</b>：名称文本命中证据企业的曾用名数组 alias_names（JSON_SEARCH 精确值查找，非模糊匹配）。</li>
     * </ol>
     * 一条关系可能同时命中多家企业，故返回列表，由服务层按 uscc &gt; name &gt; alias 取优先级最高的一条。
     *
     * @param expertId 专家ID
     * @param submissionId 提报册ID（被评对象）
     * @return 命中明细（未命中返回空列表）
     */
    @Select("select en.ent_id as entId, en.ent_name as entName, en.uscc as uscc, "
            + "r.relation_type as relationType, r.id as relationId, 'uscc' as matchType "
            + "from eval_expert_relation r "
            + "join fill_industry_evidence ev on ev.ent_id = r.ent_id "
            + "join fill_industry_map m on m.map_id = ev.map_id "
            + "join dim_sample_enterprise en on en.ent_id = ev.ent_id "
            + "where r.expert_id = #{expertId} and m.submission_id = #{submissionId} and r.ent_id > 0 "
            + "union all "
            + "select en.ent_id as entId, en.ent_name as entName, en.uscc as uscc, "
            + "r.relation_type as relationType, r.id as relationId, "
            + "case when en.ent_name = r.ent_name_text then 'name' else 'alias' end as matchType "
            + "from eval_expert_relation r "
            + "join fill_industry_map m on m.submission_id = #{submissionId} "
            + "join fill_industry_evidence ev on ev.map_id = m.map_id "
            + "join dim_sample_enterprise en on en.ent_id = ev.ent_id "
            + "where r.expert_id = #{expertId} and r.ent_id = 0 "
            + "and r.ent_name_text is not null and r.ent_name_text != '' "
            + "and (en.ent_name = r.ent_name_text or "
            + "(en.alias_names is not null and json_search(en.alias_names, 'one', r.ent_name_text) is not null))")
    List<CoiMatchVo> matchCoiConflict(@Param("expertId") Long expertId,
            @Param("submissionId") Long submissionId);
}
