package com.ruoyi.sztb.imp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.imp.domain.entity.ImpErrorRow;
import org.springframework.stereotype.Repository;

/**
 * 导入失败行 Mapper
 *
 * 只可追加，没有自定义 SQL —— 查询条件全部能用 LambdaQueryWrapper 表达
 * （按 importId / ruleCode / sourceRowNo 过滤），故本表没有配套 XML。
 *
 * 与 EvalBatchStageLog 同款：纯 BaseMapper 的留痕表不写 XML。
 *
 * @author ocy
 */
@Repository
public interface ImpErrorRowMapper extends BaseMapper<ImpErrorRow>
{
}
