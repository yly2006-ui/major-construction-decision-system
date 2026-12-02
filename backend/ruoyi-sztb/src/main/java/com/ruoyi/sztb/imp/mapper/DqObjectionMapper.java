package com.ruoyi.sztb.imp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.imp.domain.entity.DqObjection;
import org.springframework.stereotype.Repository;

/**
 * 口径异议 Mapper（模块 03 / T03-5、BR-DQ-05）
 *
 * 没有自定义 SQL —— 查询条件全部能用 LambdaQueryWrapper 表达
 * （按批次 / 专业 / 册子 / 指标 / 发起人 / 状态 / 超时 过滤），故本表没有配套 XML。
 *
 * 与 ImpErrorRowMapper 同款：纯 BaseMapper 的留痕表不写 XML。
 *
 * @author ocy
 */
@Repository
public interface DqObjectionMapper extends BaseMapper<DqObjection>
{
}
