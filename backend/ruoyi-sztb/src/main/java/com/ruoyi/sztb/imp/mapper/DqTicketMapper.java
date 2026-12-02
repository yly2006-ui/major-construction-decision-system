package com.ruoyi.sztb.imp.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.imp.domain.entity.DqTicket;
import org.springframework.stereotype.Repository;

/**
 * 脏数据工单 Mapper（模块 03 / T03-4、BR-DQ-03）
 *
 * 本表**没有 del_flag 列**，工单是留痕，不软删；也没有对外的新增/修改入参，
 * 写入路径只有派单、开始处理、闭环、升级四个动作。
 *
 * 自定义 SQL 见 resources/mapper/imp/DqTicketMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface DqTicketMapper extends BaseMapper<DqTicket>
{
    /**
     * 统计某编号是否已存在（工单编号唯一性检查，uk_ticket_code 兜底）
     *
     * @param ticketCode 工单编号
     * @return 条数，0 表示可用
     */
    long countByCode(@Param("ticketCode") String ticketCode);

    /**
     * 按状态分组统计工单数（闭环率用）
     *
     * 返回的是 Map 而不是 VO：统计维度只有 ticket_status 一列，
     * 上层要把它摊成 DqTicketStatsVo 的各字段，中间再建一个类不值当。
     *
     * @param importId 来源导入批次ID，可空（空=全量）
     * @param ownerUserId 责任人用户ID，可空（空=全量）
     * @return 每行含 {@code k}（状态）与 {@code c}（条数）
     */
    List<Map<String, Object>> countGroupByStatus(@Param("importId") Long importId,
            @Param("ownerUserId") Long ownerUserId);

    /**
     * 统计已超时未闭环的工单数（sla_due_at 已过且状态非 closed）
     *
     * 「超时」只在未闭环时有意义 —— 一张过了时限才办完的工单不算超时件，
     * 否则闭环率与超时数会互相打架。
     *
     * @param importId 来源导入批次ID，可空（空=全量）
     * @param ownerUserId 责任人用户ID，可空（空=全量）
     * @return 条数
     */
    long countOverdue(@Param("importId") Long importId, @Param("ownerUserId") Long ownerUserId);

    /**
     * 按工单ID批量统计挂住的失败行数（列表页展示「这张工单涉及几行」）
     *
     * @param ticketIds 工单ID集合（调用方保证非空）
     * @return 每行含 {@code ticketId} 与 {@code rowCount}
     */
    List<Map<String, Object>> countRowsByTicketIds(@Param("ticketIds") List<Long> ticketIds);
}
