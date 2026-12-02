package com.ruoyi.sztb.imp.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 脏数据工单对象 dq_ticket（模块 03 / T03-4、BR-DQ-03）
 *
 * 「导入失败行」的流转载体：教务处把 imp_error_row 里那些没有通过校验的行
 * 派给源头部门（招就处 / 人事处等），**有责任人、有时限**，办完闭环，
 * 闭环率进驾驶舱。一条失败行最多挂一张工单（imp_error_row.ticket_id），
 * 一张工单可以挂一组失败行 —— 派单时按 (专业, 命中规则) 分组，
 * 一组一个工单（见 DqTicketServiceImpl#dispatch）。
 *
 * 约束：
 * 1. ticket_code 全局唯一（uk_ticket_code），形如 DQ-20260921-001，派单时生成；
 * 2. ticket_status 走 open → processing → closed 的顺推，超时未闭环可 escalated，
 *    升级后仍可闭环（escalated → closed）；
 * 3. escalate_level 上限 1（列注释「0正常 1提醒上级」），不重复升级；
 * 4. 工单**只登记与流转、不修改任何导入行**：闭环不代表数据被补进来了，
 *    要补数据仍是「驳回原批次 + 重传」那条路（imp_batch 侧的口径）；
 * 5. 本表**没有 del_flag 列** —— 工单是留痕，不软删，也不提供删除接口。
 *
 * 审计字段（create_by / create_time / update_by / update_time / remark）继承 BaseEntity，
 * 由 SztbMetaObjectHandler 自动填充。注意 sla_due_at / close_time 是**业务时间**
 * （时限与闭环时点），与本行的创建/更新时间不是一回事。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "脏数据工单")
@TableName("dq_ticket")
public class DqTicket extends BaseEntity
{
    /** 工单ID */
    @Schema(description = "工单ID", example = "1")
    @TableId(value = "ticket_id", type = IdType.AUTO)
    private Long ticketId;

    /** 工单编号（唯一） */
    @Schema(description = "工单编号（全局唯一，形如 DQ-20260921-001）", example = "DQ-20260921-001")
    private String ticketCode;

    /** 来源导入批次ID */
    @Schema(description = "来源导入批次ID（imp_batch.import_id）", example = "1")
    private Long importId;

    /** 涉及专业ID */
    @Schema(description = "涉及专业ID（org_major.major_id）；失败行里的专业编码识别不出来时为 null", example = "1")
    private Long majorId;

    /** 命中规则 dict: eval_dq_rule */
    @Schema(description = "命中规则，字典 eval_dq_rule：format格式 / required必填 / enum枚举 / range区间 / cross_table跨表一致 / timeliness时效", example = "enum")
    private String ruleCode;

    /** 工单标题 */
    @Schema(description = "工单标题（派单时按「专业 + 规则 + 行数」自动生成）", example = "软件工程 · 枚举 校验失败 3 行")
    private String title;

    /** 问题描述 */
    @Schema(description = "问题描述（派单时把组内失败行的错误说明拼进来，最多 1000 字）")
    private String content;

    /** 责任部门（招就处/人事处等源头） */
    @Schema(description = "责任部门（源头部门；派单时按导入数据类型推导，如招生/就业 → 招就处）", example = "招就处")
    private String ownerDept;

    /** 责任人 */
    @Schema(description = "责任人用户ID（sys_user.user_id）", example = "1")
    private Long ownerUserId;

    /** 优先级 dict: eval_priority */
    @Schema(description = "优先级，字典 eval_priority：high高 / normal中 / low低", example = "normal")
    private String priority;

    /** 时限（按工作日推算的到期时刻） */
    @Schema(description = "时限（派单时按参数 slaHours.dqTicketWorkdays 个工作日推算，跳过周六周日）", example = "2026-10-15 09:12:00")
    private Date slaDueAt;

    /** 状态 dict: eval_ticket_status */
    @Schema(description = "状态，字典 eval_ticket_status：open待处理 / processing处理中 / closed已闭环 / escalated已升级", example = "open")
    private String ticketStatus;

    /** 升级层级（0正常 1提醒上级） */
    @Schema(description = "升级层级：0正常 / 1提醒上级（超时未闭环才允许置 1，不重复升级）", example = "0")
    private Integer escalateLevel;

    /** 闭环时间 */
    @Schema(description = "闭环时间", example = "2026-10-14 15:30:00")
    private Date closeTime;

    /** 闭环佐证附件ID */
    @Schema(description = "闭环佐证附件ID（biz_file.file_id，bizType=ticket_evidence）；允许不传佐证", example = "10001")
    private Long closeEvidenceFileId;
}
