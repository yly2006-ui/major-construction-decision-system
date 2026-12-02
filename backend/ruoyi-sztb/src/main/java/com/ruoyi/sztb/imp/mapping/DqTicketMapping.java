package com.ruoyi.sztb.imp.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.imp.domain.entity.DqTicket;
import com.ruoyi.sztb.imp.domain.vo.DqTicketVo;

/**
 * 脏数据工单对象转换（模块 03 / T03-4）
 *
 * 三个字段有意不映射，由服务层回填（都是「ID → 展示名 / 派生计数」，实体上本来就没有）：
 * majorName / ownerName 走 IOrgNameService 批量取名，rowCount 走 DqTicketMapper 分组计数。
 * 这里显式 ignore，是为了让「谁负责填这三个字段」在编译期就写死，不靠约定。
 *
 * 审计字段（createBy / createTime / updateBy / updateTime / remark）不在 DqTicketVo 中 ——
 * 按全项目查询 VO 的统一口径不下发，MapStruct 不会因此报错。
 *
 * @author ocy
 */
@Mapper
public interface DqTicketMapping {

    DqTicketMapping INSTANCE = Mappers.getMapper(DqTicketMapping.class);

    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "ownerName", ignore = true)
    @Mapping(target = "rowCount", ignore = true)
    DqTicketVo to(DqTicket dqTicket);

    List<DqTicketVo> to(List<DqTicket> dqTickets);
}
