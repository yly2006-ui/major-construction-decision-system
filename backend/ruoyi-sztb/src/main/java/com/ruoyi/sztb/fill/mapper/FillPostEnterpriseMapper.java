package com.ruoyi.sztb.fill.mapper;

import java.util.Collection;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import org.springframework.stereotype.Repository;

/**
 * 岗位-样本企业 Mapper（模块 04 / T04-3）
 *
 * <p><b>本表没有 submission_id</b>，按册子统计必须经父表 fill_post_map 取到 postId 再进本表。
 * 行内只有「企业 + 佐证」两个可变内容，没有独立编辑语义——修改即删旧增新，
 * 故本聚合只提供 add / remove / list，不提供 edit（见实体类注释）。
 *
 * 自定义 SQL 见 resources/mapper/fill/FillPostEnterpriseMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface FillPostEnterpriseMapper extends BaseMapper<FillPostEnterprise>
{
    /**
     * 统计某岗位已挂几家样本企业（BR-FILL-03「每岗 ≥3 家」，不足只黄标不阻断）
     *
     * @param postId 岗位行ID
     * @return 样本企业条数
     */
    long countByPost(@Param("postId") Long postId);

    /**
     * 删除某岗位的全部样本企业（删岗位、按岗重挂样本时先清）
     *
     * @param postId 岗位行ID
     * @return 删除行数
     */
    int deleteByPostId(@Param("postId") Long postId);

    /**
     * 批量删除多个岗位的样本企业（按册子批量删岗位时一次清干净）
     *
     * <p><b>入参由调用方保证非空</b>：空集合会拼出 {@code in ()} 这样的非法 SQL 而直接报错。
     *
     * @param postIds 岗位行ID集合，非空
     * @return 删除行数
     */
    int deleteByPostIds(@Param("postIds") Collection<Long> postIds);
}
