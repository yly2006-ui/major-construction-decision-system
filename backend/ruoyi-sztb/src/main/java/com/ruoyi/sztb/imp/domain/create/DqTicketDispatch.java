package com.ruoyi.sztb.imp.domain.create;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 脏数据工单派单参数（模块 03 / T03-4、BR-DQ-03）
 *
 * 派单的对象是「导入失败行」：选中一批还没有工单的失败行（imp_error_row.ticket_id 为空），
 * 服务端按 (专业, 命中规则) 自动分组，一组生成一张工单。
 *
 * 数据范围二选一（都不传 = 该批次下所有未派单的失败行）：
 * 1. ruleCode —— 按命中规则挑，如只派「枚举」类问题给招就处；
 * 2. errorRowIds —— 精确指定失败行ID，前端勾选派单用。
 * 两个都传时以 errorRowIds 为准（精确优先于筛选）。
 *
 * title / content 不接受前端传入：分组之后一张工单对应一组行，
 * 标题与问题描述由服务端按组自动生成，前端自拟的标题没法覆盖到组。
 *
 * @author ocy
 */
@Data
@Schema(description = "脏数据工单派单参数")
public class DqTicketDispatch
{
    /** 来源导入批次ID */
    @NotNull(message = "导入批次不能为空")
    @Schema(description = "来源导入批次ID（imp_batch.import_id）", example = "1")
    private Long importId;

    /** 命中规则 dict: eval_dq_rule */
    @Size(max = 32, message = "命中规则编码长度不能超过 32 个字符")
    @Schema(description = "只派该命中规则的失败行，字典 eval_dq_rule；不传=该批次全部未派单失败行", example = "enum")
    private String ruleCode;

    /** 精确指定的失败行ID集合 */
    @Schema(description = "精确指定的失败行ID（imp_error_row.id）；传了就以它为准，忽略 ruleCode", example = "[1,2,3]")
    private List<Long> errorRowIds;

    /** 责任人 */
    @NotNull(message = "责任人不能为空")
    @Schema(description = "责任人用户ID（sys_user.user_id）；必须是系统里真实存在的用户", example = "1")
    private Long ownerUserId;

    /** 责任部门（源头部门） */
    @Size(max = 100, message = "责任部门长度不能超过 100 个字符")
    @Schema(description = "责任部门；不传按导入数据类型推导（招生/就业→招就处、人事基础→人事处、其余→教务处）", example = "招就处")
    private String ownerDept;

    /** 优先级 dict: eval_priority */
    @Size(max = 12, message = "优先级长度不能超过 12 个字符")
    @Schema(description = "优先级，字典 eval_priority：high / normal / low；不传默认 normal", example = "normal")
    private String priority;

    /** 整改时限（工作日） */
    @Schema(description = "整改时限（工作日）；不传取参数 slaHours.dqTicketWorkdays，取不到用 5", example = "5")
    private Integer slaWorkdays;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注，落 dq_ticket.remark", example = "本批数据要在 10 月 20 日前补齐")
    private String remark;
}
