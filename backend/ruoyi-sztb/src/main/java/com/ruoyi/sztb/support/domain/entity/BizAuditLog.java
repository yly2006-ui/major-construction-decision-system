package com.ruoyi.sztb.support.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 业务审计日志对象 biz_audit_log
 *
 * 只可追加：应用层不提供 update / delete 入口，数据库账号仅授 INSERT + SELECT。
 *
 * 说明：本表没有 BaseEntity 的 create_by / create_time / update_by / update_time
 * 四个字段，操作人信息由 operator_* 系列字段承担，因此**不继承 BaseEntity**——
 * 继承会导致 MyBatis-Plus 按 BaseEntity 生成不存在的列而报错。
 *
 * @author yly
 */
@Schema(description = "业务审计日志（只可追加）")
@TableName("biz_audit_log")
@Getter
@Setter
@NoArgsConstructor
public class BizAuditLog
{
    /** 日志ID */
    @Schema(description = "日志ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 业务模块 dict: eval_biz_module */
    @Schema(description = "业务模块，字典 eval_biz_module：fill/review/verdict/list/decision/import/param/file/auth", example = "file")
    private String bizModule;

    /** 动作（如 file.upload / list.lock / param.change / data.reimport） */
    @Schema(description = "动作，命名规则 {资源}.{动作}", example = "file.upload")
    private String action;

    /** 业务对象类型 */
    @Schema(description = "业务对象类型", example = "eval_param_def")
    private String bizType;

    /** 业务对象ID */
    @Schema(description = "业务对象ID", example = "40")
    private Long bizId;

    /** 业务对象编码（可读） */
    @Schema(description = "业务对象编码（可读）", example = "selftest.yly.ratio")
    private String bizCode;

    /** 变更前值（JSON） */
    @Schema(description = "变更前值（JSON），无变更前状态时为空")
    private String beforeJson;

    /** 变更后值（JSON） */
    @Schema(description = "变更后值（JSON），删除类操作时为空")
    private String afterJson;

    /** 操作人 */
    @Schema(description = "操作人用户ID", example = "1")
    private Long operatorUserId;

    /** 操作人姓名 */
    @Schema(description = "操作人姓名", example = "若依")
    private String operatorName;

    /** 操作角色 */
    @Schema(description = "操作角色标识，多角色逗号分隔", example = "admin")
    private String operatorRole;

    /** 操作 IP */
    @Schema(description = "操作IP", example = "127.0.0.1")
    private String operatorIp;

    /** 是否敏感操作（清单锁定/参数变更/数据重导/逆迁移） */
    @Schema(description = "是否敏感操作（1是 0否），敏感操作含清单锁定/参数变更/数据重导/逆迁移", example = "0")
    private String sensitiveFlag;

    /** 二级审批结果摘要 */
    @Schema(description = "二级审批结果摘要")
    private String approveResult;

    /** 操作时间 */
    @Schema(description = "操作时间", example = "2026-09-17 09:30:39")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operateTime;
}
