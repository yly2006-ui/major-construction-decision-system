package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 脏数据工单视图对象（展示用，不含审计字段）
 *
 * slaDueAt / closeTime 是**业务时间**（时限与闭环时点），照常下发；
 * createBy / createTime / updateBy / updateTime 是审计字段，不下发。
 *
 * ownerName / majorName 由服务层批量回填（ID → 名称），否则前端只能看到一串数字。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "脏数据工单视图对象")
public class DqTicketVo {

    /** 工单ID */
    @Schema(description = "工单ID", example = "1")
    private Long ticketId;

    /** 工单编号 */
    @Schema(description = "工单编号（全局唯一）", example = "DQ-20260921-001")
    private String ticketCode;

    /** 来源导入批次ID */
    @Schema(description = "来源导入批次ID", example = "1")
    private Long importId;

    /** 涉及专业ID */
    @Schema(description = "涉及专业ID；失败行里的专业编码识别不出来时为 null", example = "1")
    private Long majorId;

    /** 涉及专业名称（回填展示用，不落库） */
    @Schema(description = "涉及专业名称（服务层回填）", example = "软件工程")
    private String majorName;

    /** 命中规则 dict: eval_dq_rule */
    @Schema(description = "命中规则，字典 eval_dq_rule", example = "enum")
    private String ruleCode;

    /** 工单标题 */
    @Schema(description = "工单标题", example = "软件工程 · 枚举 校验失败 3 行")
    private String title;

    /** 问题描述 */
    @Schema(description = "问题描述（组内失败行的错误说明）")
    private String content;

    /** 责任部门 */
    @Schema(description = "责任部门（源头部门）", example = "招就处")
    private String ownerDept;

    /** 责任人 */
    @Schema(description = "责任人用户ID", example = "1")
    private Long ownerUserId;

    /** 责任人姓名（回填展示用，不落库） */
    @Schema(description = "责任人姓名（服务层回填）", example = "张三")
    private String ownerName;

    /** 优先级 dict: eval_priority */
    @Schema(description = "优先级，字典 eval_priority：high / normal / low", example = "normal")
    private String priority;

    /** 时限 */
    @Schema(description = "时限（按工作日推算）", example = "2026-10-15 09:12:00")
    private Date slaDueAt;

    /** 状态 dict: eval_ticket_status */
    @Schema(description = "状态，字典 eval_ticket_status：open / processing / closed / escalated", example = "open")
    private String ticketStatus;

    /** 升级层级 */
    @Schema(description = "升级层级：0正常 / 1提醒上级", example = "0")
    private Integer escalateLevel;

    /** 闭环时间 */
    @Schema(description = "闭环时间", example = "2026-10-14 15:30:00")
    private Date closeTime;

    /** 闭环佐证附件ID */
    @Schema(description = "闭环佐证附件ID（biz_file.file_id）", example = "10001")
    private Long closeEvidenceFileId;

    /** 涉及失败行数（回填展示用，不落库） */
    @Schema(description = "本工单挂住的失败行数（服务层按 imp_error_row.ticket_id 统计）", example = "3")
    private Integer rowCount;
}
