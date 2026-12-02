package com.ruoyi.sztb.fill.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;
import com.ruoyi.sztb.fill.domain.vo.EnterpriseOptionVo;

/**
 * 填报下拉选项的跨表查询 Mapper（模块 04，只读）
 *
 * <p><b>为什么单独开一个 Mapper 而不是塞进 {@link FillIndustryMapMapper}</b>：
 * 那条「按链取企业」要读 A 线主数据 {@code dim_enterprise_chain} 与共享企业库
 * {@code dim_sample_enterprise}，和 fill_industry_map 这个聚合自己的增删改不在一个语义里。
 * 塞进去会让那个 Mapper 同时承担「写自己的表」与「读别人的表」两件事，
 * 而其 XML 文件（resources/mapper/fill/FillIndustryMapMapper.xml）是按聚合组织的。
 * 本接口只放「下拉选项」这一类跨表只读查询，与 support 层
 * {@code SztbDictMapper} / {@code OrgNameMapper} 的写法同构，故直接用 {@code @Select}。
 *
 * <p>主数据一律只读（与 {@code OrgNameMapper} 同一纪律）；本接口没有写方法。
 *
 * @author ocy
 */
@Repository
public interface FillOptionMapper
{
    /**
     * 样本企业下拉选项（可按链过滤）
     *
     * <p>chainId 为空时返回企业库全量；非空时只返回挂在 {@code dim_enterprise_chain}
     * 该链上的企业（del_flag='0' 的挂链关系才算数）。
     *
     * <p><b>用 exists 而不是 join</b>：uk_ec_ent_chain_link 是
     * {@code (ent_id, chain_id, link_id)} 三元唯一，同一家企业可以在同一条链上挂多个环节，
     * join 会把它复制成多行，下拉里出现重复选项。exists 只判「挂没挂」，
     * 天然去重，也就不需要再叠一层 distinct。
     *
     * @param chainId 产业链ID，可空（空则返回全部企业）
     * @return 企业选项，按 ent_id 升序
     */
    @Select("<script>"
            + "select s.ent_id as entId, s.ent_name as entName, s.uscc as uscc, s.ent_attr as entAttr "
            + "from dim_sample_enterprise s "
            + "<if test='chainId != null'>"
            + "where exists (select 1 from dim_enterprise_chain c "
            + "where c.ent_id = s.ent_id and c.chain_id = #{chainId} and c.del_flag = '0') "
            + "</if>"
            + "order by s.ent_id"
            + "</script>")
    List<EnterpriseOptionVo> selectEnterpriseOptions(@Param("chainId") Long chainId);
}
