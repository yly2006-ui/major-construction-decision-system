package com.ruoyi.sztb.fill.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import org.springframework.stereotype.Repository;

/**
 * 产业图挂接 Mapper（模块 04 / T04-2）
 *
 * <p>一条挂接 = 一个专业在一份册子里挂的一条产业链（条数不设上限，2026-10-12）。
 * 证据企业的增删会牵动本表的派生列 evidence_count / evidence_ok_flag，
 * 由服务层在同一事务里按参数表阈值现算后回填。
 *
 * 自定义 SQL 见 resources/mapper/fill/FillIndustryMapMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface FillIndustryMapMapper extends BaseMapper<FillIndustryMap>
{
    /**
     * 统计该册子已挂接几条链
     *
     * <p>现存唯一调用点是新增挂接时分配 seq_no（当前条数 + 1）。
     * 提交校验判的下限「至少 2 条」由 {@code IndustryChainCountCheck} 按挂接行数自己数，
     * 不走本方法；条数上限已取消（2026-10-12），本方法不再参与任何拦截。
     *
     * <p>不靠 uk_fim_sub_chain 兜的是「同一条链重复挂」——唯一键管的是册子内链不重复，
     * 与挂几条无关。
     *
     * @param submissionId 册子ID
     * @return 已挂接条数
     */
    long countBySubmission(@Param("submissionId") Long submissionId);
}
