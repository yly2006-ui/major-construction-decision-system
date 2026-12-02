package com.ruoyi.sztb.fill.domain.entity;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提报流转留痕对象 eval_submission_log（模块 04 / T04-6）
 *
 * 每次册子状态迁移写一条，是「提交即锁 → 学院初审 → 退回重提」全过程的证据链。
 *
 * <b>本表不继承 BaseEntity</b>：它没有若依审计四字段（create_by/create_time/update_by/update_time）
 * 与 remark，只有一个业务语义的 operate_time。继承会让 MyBatis-Plus 生成库中不存在的列而报错
 * —— 同模块 03 的 imp_error_row 踩过的坑（见 sql/sztb-schema-m03-imp-ref.sql 文件头）。
 *
 * 约束：
 * 1. operate_time NOT NULL，且无自动填充，<b>必须显式赋值</b>；
 * 2. action 字典 eval_submission_action；本模块写 save / submit / college_pass / college_reject / unlock，
 *    lock 与 snapshot 本轮不做（lock 无需求归属且会绕过院审，snapshot 由 B 线写）；
 * 3. reason 在 college_reject / unlock 时必填（BR-FILL-05）；
 * 4. field_path 供学院驳回时定位到具体字段，可空。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "提报流转留痕")
@TableName("eval_submission_log")
public class EvalSubmissionLog
{
    /** 日志ID */
    @Schema(description = "日志ID", example = "1")
    @TableId(value = "log_id", type = IdType.AUTO)
    private Long logId;

    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 动作 dict: eval_submission_action */
    @Schema(description = "动作，字典 eval_submission_action：save暂存 / submit提交 / college_pass初审通过 / "
            + "college_reject初审驳回 / lock锁定 / snapshot快照 / unlock解锁", example = "submit")
    private String action;

    /** 原状态 */
    @Schema(description = "原状态", example = "draft")
    private String fromStatus;

    /** 新状态 */
    @Schema(description = "新状态", example = "college_audit")
    private String toStatus;

    /** 操作人 */
    @Schema(description = "操作人用户ID")
    private Long operatorUserId;

    /** 操作人角色 */
    @Schema(description = "操作人业务身份（sys_user_ext.user_type）", example = "prof")
    private String operatorRole;

    /** 理由（驳回必填，BR-FILL-05） */
    @Schema(description = "理由（学院驳回 / 解锁时必填，BR-FILL-05）")
    private String reason;

    /** 定位字段（学院驳回定位到具体字段） */
    @Schema(description = "定位字段（学院驳回时定位到具体字段，可空）")
    private String fieldPath;

    /** 操作时间（NOT NULL，无自动填充，需显式赋值） */
    @Schema(description = "操作时间")
    private Date operateTime;
}
