package com.ruoyi.sztb.support.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.support.domain.dto.BizAuditLogQueryDto;
import com.ruoyi.sztb.support.domain.entity.BizAuditLog;
import com.ruoyi.sztb.support.domain.vo.BizAuditLogVo;

/**
 * 业务操作留痕（表 {@code biz_audit_log}）的查询条件 / 实体 / 响应映射
 *
 * <p>只读聚合：留痕由各业务动作经审计服务统一写入，外部只允许查询，
 * 因此只有查询条件转换与输出方向的方法。
 *
 * <p>使用方：{@code BizAuditLogController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface BizAuditLogConvert
{
    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 留痕列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    BizAuditLog toQueryEntity(BizAuditLogQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * @param entity 留痕实体
     * @return 留痕响应
     */
    BizAuditLogVo toVo(BizAuditLog entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 留痕实体列表
     * @return 留痕响应列表
     */
    List<BizAuditLogVo> toVoList(List<BizAuditLog> list);
}
