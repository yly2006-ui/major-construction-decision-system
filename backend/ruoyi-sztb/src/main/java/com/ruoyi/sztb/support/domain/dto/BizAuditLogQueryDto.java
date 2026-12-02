package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 业务审计日志（只可追加）·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "业务审计日志（只可追加）·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class BizAuditLogQueryDto
{
    @Schema(description = "动作，命名规则 {资源}.{动作}")
    private String action;

    @Schema(description = "业务对象ID")
    private Long bizId;

    @Schema(description = "业务模块，字典 eval_biz_module：fill/review/verdict/list/decision/import/param/file/auth")
    private String bizModule;

    @Schema(description = "业务对象类型")
    private String bizType;

    @Schema(description = "操作人用户ID")
    private Long operatorUserId;

    @Schema(description = "是否敏感操作（1是 0否），敏感操作含清单锁定/参数变更/数据重导/逆迁移")
    private String sensitiveFlag;
}
