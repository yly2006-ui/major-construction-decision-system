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
 * 口径异议对象 dq_objection（模块 03 / T03-5、BR-DQ-05）
 *
 * 专业对导入数据的口径有异议时发起，教务处 **5 个工作日**内核复并留痕
 * （时限落 sla_due_at，工作日口径见 SztbWorkdayUtil）。
 *
 * <b>异议不改动已定格快照</b>（BR-DQ-05 原文）—— 这是本表最重要的一条约束：
 * 核复只登记结论（采纳 / 不采纳），**不回头修改任何已入库的数据或已定格的快照**。
 * 采纳之后要不要重算、怎么重算，由教务处按流程人工推进（数据侧修正走
 * imp_batch 的「驳回 + 重传」）；本表只是留痕，不是重算的触发器。
 *
 * 约束：
 * 1. batch_id / major_id 必填；submission_id（册子）、indicator_code（指标）选填；
 * 2. reply_status 走 pending → accepted / rejected，核复后不可再核复；
 * 3. 本表**没有 del_flag 列**，也没有修改/删除接口：异议是留痕，只能追加与核复。
 *
 * 审计字段（create_by / create_time / update_by / update_time / remark）继承 BaseEntity，
 * 由 SztbMetaObjectHandler 自动填充。注意 apply_time / sla_due_at / reply_time 是
 * **业务时间**（发起、时限、核复时点），与本行的创建/更新时间不是一回事。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "口径异议")
@TableName("dq_objection")
public class DqObjection extends BaseEntity
{
    /** 异议ID */
    @Schema(description = "异议ID", example = "1")
    @TableId(value = "objection_id", type = IdType.AUTO)
    private Long objectionId;

    /** 批次ID */
    @Schema(description = "评审批次ID（eval_batch.batch_id）", example = "1")
    private Long batchId;

    /** 专业ID */
    @Schema(description = "发起异议的专业ID（org_major.major_id）", example = "1")
    private Long majorId;

    /** 册子ID */
    @Schema(description = "提报册ID（eval_submission.submission_id）；仅存值，当前不做外键校验", example = "1")
    private Long submissionId;

    /** 异议指标编码 */
    @Schema(description = "异议指标编码（dim_indicator.indicator_code）；不对具体指标提异议时留空", example = "enroll.completeRate")
    private String indicatorCode;

    /** 异议内容 */
    @Schema(description = "异议内容（专业自述争议点与依据）")
    private String content;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id，bizType=objection）；允许不传", example = "10001")
    private Long fileId;

    /** 发起人 */
    @Schema(description = "发起人用户ID（sys_user.user_id，取当前登录用户）", example = "2")
    private Long applyUserId;

    /** 发起时间 */
    @Schema(description = "发起时间", example = "2026-10-08 09:12:00")
    private Date applyTime;

    /** 核复时限（5 个工作日） */
    @Schema(description = "核复时限（发起时刻 + slaHours.objectionReplyWorkdays 个工作日，跳过周六周日）", example = "2026-10-15 09:12:00")
    private Date slaDueAt;

    /** 状态 dict: eval_objection_status */
    @Schema(description = "状态，字典 eval_objection_status：pending待核复 / accepted采纳 / rejected不采纳", example = "pending")
    private String replyStatus;

    /** 核复结论 */
    @Schema(description = "核复结论（教务处填写；采纳与不采纳都要写明依据）")
    private String replyContent;

    /** 核复人（教务处） */
    @Schema(description = "核复人用户ID（教务处）", example = "1")
    private Long replyUserId;

    /** 核复时间 */
    @Schema(description = "核复时间", example = "2026-10-12 10:00:00")
    private Date replyTime;
}
