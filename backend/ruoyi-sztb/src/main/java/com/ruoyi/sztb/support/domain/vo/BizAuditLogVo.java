package com.ruoyi.sztb.support.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 业务审计日志（只可追加）·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "业务审计日志（只可追加）·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class BizAuditLogVo
{
    @Schema(description = "日志ID")
    private Long id;

    @Schema(description = "业务模块，字典 eval_biz_module：fill/review/verdict/list/decision/import/param/file/auth")
    private String bizModule;

    @Schema(description = "动作，命名规则 {资源}.{动作}")
    private String action;

    @Schema(description = "业务对象类型")
    private String bizType;

    @Schema(description = "业务对象ID")
    private Long bizId;

    @Schema(description = "业务对象编码（可读）")
    private String bizCode;

    @Schema(description = "变更前值（JSON），无变更前状态时为空")
    private String beforeJson;

    @Schema(description = "变更后值（JSON），删除类操作时为空")
    private String afterJson;

    @Schema(description = "操作人用户ID")
    private Long operatorUserId;

    @Schema(description = "操作人姓名")
    private String operatorName;

    @Schema(description = "操作角色标识，多角色逗号分隔")
    private String operatorRole;

    @Schema(description = "操作IP")
    private String operatorIp;

    @Schema(description = "是否敏感操作（1是 0否），敏感操作含清单锁定/参数变更/数据重导/逆迁移")
    private String sensitiveFlag;

    @Schema(description = "二级审批结果摘要")
    private String approveResult;

    @Schema(description = "操作时间")
    private Date operateTime;
}
