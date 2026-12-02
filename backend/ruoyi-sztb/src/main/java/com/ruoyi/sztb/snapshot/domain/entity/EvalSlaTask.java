package com.ruoyi.sztb.snapshot.domain.entity;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * SLA 流转待办 eval_sla_task（模块 06）
 *
 * 学院审核 15 工作日、教务处审定 10 工作日；超时自动提醒责任人及上级，
 * 再超时升级至分管校领导待办；SLA 达成率统计入驾驶舱。
 *
 * 本表没有 remark 列，审计字段显式声明、不继承 BaseEntity——
 * 否则 MP 会把不存在的列带进 SQL（实测报 Unknown column 'remark'）。
 *
 * <p><b>本类当前无任何调用方</b>：SLA 计时与升级尚未启用（没有定时任务在跑）。
 * 实体与 {@code EvalSlaTaskMapper}（含 {@code selectOverdue}）刻意保留，
 * 将来启用时补 Service / Controller / 调度即可，表结构无需改动。
 * 「字段齐全、Mapper 有查询方法但没人调」是有意为之，不是功能漏做。
 *
 * @author yly
 */
@Schema(description = "SLA 流转待办")
@TableName("eval_sla_task")
@Getter
@Setter
@NoArgsConstructor
public class EvalSlaTask
{

    /** 待办ID */
    @Schema(description = "待办ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 业务类型 */
    @Schema(description = "业务类型 dict: eval_sla_biz_type（review_task 评审任务 / college_audit 学院审核 / office_verdict 教务处审定 / coi_survey COI申报 / dq_ticket 脏数据工单 / objection 口径异议）",
            example = "college_audit")
    private String bizType;

    /** 业务对象ID */
    @Schema(description = "业务对象ID（多态引用）", example = "1")
    private Long bizId;

    /** 待办标题 */
    @Schema(description = "待办标题", example = "软件工程学院初审")
    private String title;

    /** 责任人 */
    @Schema(description = "责任人用户ID", example = "202")
    private Long ownerUserId;

    /** 责任角色 */
    @Schema(description = "责任角色", example = "college_admin")
    private String ownerRole;

    /** 责任学院 */
    @Schema(description = "责任学院ID", example = "1")
    private Long ownerCollegeId;

    /** 起算时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "起算时间")
    private Date startAt;

    /** 到期时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "到期时间（工作日口径，参数化）")
    private Date dueAt;

    /** 时限（工作日） */
    @Schema(description = "时限（工作日）", example = "15")
    private Integer slaWorkdays;

    /** 是否已提醒 */
    @Schema(description = "是否已提醒（1是）", example = "0")
    private String warnFlag;

    /** 升级层级 */
    @Schema(description = "升级层级（0正常 1提醒上级 2升级分管校领导）", example = "0")
    private Integer escalateLevel;

    /** 升级接收人 */
    @Schema(description = "升级接收人用户ID", example = "200")
    private Long escalateToUserId;

    /** 状态 */
    @Schema(description = "状态 dict: eval_sla_status（running 进行中 / done 已完成 / timeout 已超时 / cancelled 已取消）",
            example = "running")
    private String taskStatus;

    /** 关闭时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "关闭时间")
    private Date closedAt;

    /** 创建者 */
    @Schema(description = "创建者（存登录名）")
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "创建时间")
    private Date createTime;

    /** 更新者 */
    @Schema(description = "更新者（存登录名）")
    private String updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "更新时间")
    private Date updateTime;
}
