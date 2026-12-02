package com.ruoyi.sztb.output.domain.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 任务进度留痕 decision_task_log（模块 07）
 *
 * 任务进度与复盘留痕（只追加）：每次更新进度、上传佐证、复盘都写一条。
 * 本表<b>没有</b> create_by/create_time/update_by/update_time/remark 五列，
 * 因此**不继承 BaseEntity**（继承会让 MP 带出 Unknown column 'remark'）。
 *
 * <p>写入点：{@code DecisionTaskServiceImpl#insertLog()}（新增任务、进度更新、复盘、佐证均追加一条）；
 * 读取点：{@code selectLogs(taskId)}（按任务返回全部留痕，倒序）。**只追加、不修改、不删除**。
 *
 * @author yly
 */
@Schema(description = "任务进度留痕")
@TableName("decision_task_log")
@Getter
@Setter
@NoArgsConstructor
public class DecisionTaskLog
{
    /** 主键 */
    @Schema(description = "任务进度留痕ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 任务ID */
    @Schema(description = "任务ID", example = "1")
    private Long taskId;

    /** 动作 dict: eval_task_action（create新增 update编辑 progress进度更新 evidence佐证上传 review复盘） */
    @Schema(description = "动作 dict: eval_task_action（create新增 update编辑 progress进度更新 evidence佐证上传 review复盘）", example = "progress")
    private String action;

    /** 原进度 */
    @Schema(description = "原进度", example = "0")
    private Integer progressFrom;

    /** 新进度 */
    @Schema(description = "新进度", example = "60")
    private Integer progressTo;

    /** 说明/复盘内容 */
    @Schema(description = "说明/复盘内容", example = "课程大纲已通过院务会，预计 3 月开课")
    private String content;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID")
    private Long evidenceFileId;

    /** 操作人 */
    @Schema(description = "操作人")
    private Long operatorUserId;

    /** 操作角色 */
    @Schema(description = "操作角色", example = "major")
    private String operatorRole;

    /**
     * 操作人姓名（非数据库字段，仅展示用）。
     *
     * <p>本表只落 {@code operator_user_id}，直接下发前端就只能显示一串数字（「用户 #1」）。
     * 名称由 {@code DecisionTaskServiceImpl#selectLogs} 用 {@code IOrgNameService.userNames()}
     * 批量回填，与 {@code DecisionTaskVo.ownerName}、{@code BizFileVo.uploaderName} 同一套做法。
     * 标 {@code @TableField(exist = false)} 让 MP 不把它当列（库上无此列）。
     */
    @Schema(description = "操作人姓名（关联 sys_user.nick_name，仅展示用，由 Service 批量补名）", example = "林建国")
    @TableField(exist = false)
    private String operatorUserName;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "操作时间")
    private Date operateTime;
}
