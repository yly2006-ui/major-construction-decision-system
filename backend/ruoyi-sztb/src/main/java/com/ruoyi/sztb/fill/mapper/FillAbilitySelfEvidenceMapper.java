package com.ruoyi.sztb.fill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelfEvidence;
import org.springframework.stereotype.Repository;

/**
 * 能力表五维自评佐证附件 Mapper（模块 04 / T04-4）
 *
 * <p>纯 MyBatis-Plus CRUD，无自定义 SQL：读走 {@code selectList + in(self_id)}，
 * 覆盖写走 {@code delete(按 self_id) + insert}，均在服务层用 LambdaQueryWrapper 完成，
 * 故本接口不需要 XML，也不需要额外方法（与 {@link FillIndustryEvidenceMapper}
 * 那种带 count/delete 自定义 SQL 的子表不同——本表没有任何「统计阈值」语义）。
 *
 * @author ocy
 */
@Repository
public interface FillAbilitySelfEvidenceMapper extends BaseMapper<FillAbilitySelfEvidence>
{
}
