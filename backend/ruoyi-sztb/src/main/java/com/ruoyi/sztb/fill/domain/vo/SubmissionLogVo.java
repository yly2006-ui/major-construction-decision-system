package com.ruoyi.sztb.fill.domain.vo;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提报流转留痕视图对象（模块 04 / T04-6）
 *
 * 实体表里只有 operator_user_id，operatorName 是<b>派生字段，由服务层回填</b>；
 * actionLabel 同理，由服务层按 eval_submission_action 字典回填。
 * <p>
 * 本 Vo 不带 submissionId：流转明细是「按册子查出来的一串」，册子ID在路径上已经有了，
 * 每条再重复一遍没有信息量。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "提报流转留痕视图对象")
public class SubmissionLogVo
{
    /** 日志ID */
    @Schema(description = "日志ID", example = "1")
    private Long logId;

    /** 动作 dict: eval_submission_action */
    @Schema(description = "动作，字典 eval_submission_action：save暂存 / submit提交 / college_pass初审通过 / "
            + "college_reject初审驳回 / lock锁定 / snapshot快照 / unlock解锁", example = "submit")
    private String action;

    /** 动作中文标签（由服务层回填） */
    @Schema(description = "动作中文标签（由服务层按字典回填，前端直接展示）", example = "提交")
    private String actionLabel;

    /** 原状态 dict: eval_submission_status */
    @Schema(description = "原状态，字典 eval_submission_status", example = "draft")
    private String fromStatus;

    /** 新状态 dict: eval_submission_status */
    @Schema(description = "新状态，字典 eval_submission_status", example = "college_audit")
    private String toStatus;

    /** 操作人用户ID */
    @Schema(description = "操作人用户ID")
    private Long operatorUserId;

    /** 操作人姓名（由服务层回填） */
    @Schema(description = "操作人姓名（由服务层回填）", example = "张三")
    private String operatorName;

    /** 操作人业务身份 */
    @Schema(description = "操作人业务身份（sys_user_ext.user_type），如 prof专业负责人 / college学院管理员", example = "prof")
    private String operatorRole;

    /** 理由 */
    @Schema(description = "理由（学院驳回 / 解锁时必填，BR-FILL-05）")
    private String reason;

    /** 定位字段 */
    @Schema(description = "定位字段（学院驳回时定位到具体字段，可空）", example = "posts[0].eduReq")
    private String fieldPath;

    /** 操作时间 */
    @Schema(description = "操作时间")
    private Date operateTime;
}
