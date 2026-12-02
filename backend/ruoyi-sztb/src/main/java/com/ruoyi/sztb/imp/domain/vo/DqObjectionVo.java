package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 口径异议视图对象（展示用，不含审计字段）
 *
 * applyTime / slaDueAt / replyTime 是**业务时间**（发起、时限、核复时点），照常下发；
 * createBy / createTime / updateBy / updateTime 是审计字段，不下发。
 *
 * majorName / applyUserName / replyUserName / overdueFlag 由服务层回填。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "口径异议视图对象")
public class DqObjectionVo {

    /** 异议ID */
    @Schema(description = "异议ID", example = "1")
    private Long objectionId;

    /** 批次ID */
    @Schema(description = "评审批次ID", example = "1")
    private Long batchId;

    /** 专业ID */
    @Schema(description = "发起专业ID", example = "1")
    private Long majorId;

    /** 专业名称（回填展示用，不落库） */
    @Schema(description = "发起专业名称（服务层回填）", example = "软件工程")
    private String majorName;

    /** 册子ID */
    @Schema(description = "提报册ID（eval_submission.submission_id）", example = "1")
    private Long submissionId;

    /** 异议指标编码 */
    @Schema(description = "异议指标编码", example = "enroll.completeRate")
    private String indicatorCode;

    /** 异议内容 */
    @Schema(description = "异议内容")
    private String content;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）", example = "10001")
    private Long fileId;

    /** 发起人 */
    @Schema(description = "发起人用户ID", example = "2")
    private Long applyUserId;

    /** 发起人姓名（回填展示用，不落库） */
    @Schema(description = "发起人姓名（服务层回填）", example = "李四")
    private String applyUserName;

    /** 发起时间 */
    @Schema(description = "发起时间", example = "2026-10-08 09:12:00")
    private Date applyTime;

    /** 核复时限 */
    @Schema(description = "核复时限（5 个工作日）", example = "2026-10-15 09:12:00")
    private Date slaDueAt;

    /** 是否已超时未核复 */
    @Schema(description = "是否已超时未核复（1是 0否；服务层按当前时刻与时限比对得出）", example = "0")
    private String overdueFlag;

    /** 状态 dict: eval_objection_status */
    @Schema(description = "状态，字典 eval_objection_status：pending / accepted / rejected", example = "pending")
    private String replyStatus;

    /** 核复结论 */
    @Schema(description = "核复结论（核复时填写）")
    private String replyContent;

    /** 核复人 */
    @Schema(description = "核复人用户ID（教务处）", example = "1")
    private Long replyUserId;

    /** 核复人姓名（回填展示用，不落库） */
    @Schema(description = "核复人姓名（服务层回填）", example = "王五")
    private String replyUserName;

    /** 核复时间 */
    @Schema(description = "核复时间", example = "2026-10-12 10:00:00")
    private Date replyTime;
}
