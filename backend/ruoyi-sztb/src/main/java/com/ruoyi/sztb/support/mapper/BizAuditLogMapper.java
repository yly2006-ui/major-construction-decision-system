package com.ruoyi.sztb.support.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.support.domain.entity.BizAuditLog;

/**
 * 审计日志 Mapper（只提供插入与查询，不提供更新与删除）
 *
 * 业务上本表只可追加，因此这里刻意不暴露删除方法；若确需清理历史数据，
 * 由 DBA 走独立流程处理，不走应用层。
 *
 * @author yly
 */
public interface BizAuditLogMapper extends BaseMapper<BizAuditLog>
{
}
