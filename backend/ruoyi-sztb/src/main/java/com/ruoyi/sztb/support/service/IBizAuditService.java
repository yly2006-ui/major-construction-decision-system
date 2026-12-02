package com.ruoyi.sztb.support.service;

import java.util.List;
import com.ruoyi.sztb.support.domain.entity.BizAuditLog;

/**
 * 审计日志服务
 *
 * <p><b>一致性约定（重要）</b>：本服务的写方法以 {@code Propagation.MANDATORY} 传播，
 * 即<b>必须由调用方开启事务</b>，否则直接抛异常、不写任何数据。
 * 这样做的目的是保证审计与业务操作同生共死：
 * <ul>
 *   <li>业务成功 → 审计一定有（不会漏记）；</li>
 *   <li>业务回滚 → 审计一并回滚（不会留下"记录了但操作没发生"的孤儿日志）。</li>
 * </ul>
 * 因此调用方方法上必须标注 {@code @Transactional}。
 *
 * <p>操作人、操作时间、IP 由本服务自动填充，调用方不需要也不应该手工设置。
 *
 * @author yly
 */
public interface IBizAuditService
{
    /**
     * 写入一条审计日志（完整字段由调用方自行组装，操作人与时间仍由本服务覆盖）
     *
     * @param auditLog 审计日志；bizModule 与 action 必填
     */
    void record(BizAuditLog auditLog);

    /**
     * 写入一条审计日志（只记基本要素，无变更快照）
     *
     * @param bizModule 业务模块，见 SztbAuditModule
     * @param action 动作，见 SztbAuditAction
     * @param bizType 业务对象类型
     * @param bizId 业务对象ID
     * @param bizCode 业务对象编码（可读，可空）
     * @return 已写入的日志对象（含自增ID）
     */
    BizAuditLog record(String bizModule, String action, String bizType, Long bizId, String bizCode);

    /**
     * 写入一条带变更快照的审计日志
     *
     * @param bizModule 业务模块，见 SztbAuditModule
     * @param action 动作，见 SztbAuditAction
     * @param bizType 业务对象类型
     * @param bizId 业务对象ID
     * @param bizCode 业务对象编码（可读，可空）
     * @param before 变更前对象（序列化为 JSON 存储，可空）
     * @param after 变更后对象（序列化为 JSON 存储，可空）
     * @param sensitive 是否敏感操作（清单锁定/参数变更/数据重导/逆迁移）
     * @return 已写入的日志对象（含自增ID）
     */
    BizAuditLog recordChange(String bizModule, String action, String bizType, Long bizId, String bizCode,
            Object before, Object after, boolean sensitive);

    /**
     * 查询审计日志列表（只读，供「审计日志」页面使用）
     *
     * 与上面的写方法不同，本方法不要求事务，可在任意位置调用。
     *
     * @param query 查询条件（bizModule / action / bizType / bizId / operatorUserId / sensitiveFlag）
     * @return 审计日志列表，按操作时间倒序
     */
    List<BizAuditLog> selectAuditLogList(BizAuditLog query);

    /**
     * 按ID查询审计日志
     *
     * @param id 日志ID
     * @return 审计日志，不存在返回 null
     */
    BizAuditLog selectAuditLogById(Long id);
}
