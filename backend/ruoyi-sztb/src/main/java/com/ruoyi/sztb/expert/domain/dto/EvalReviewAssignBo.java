package com.ruoyi.sztb.expert.domain.dto;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 评审任务分配（专家×专业×轮次）·新增/修改入参
 *
 * <p><b>校验分组</b>：{@code Create} 时 batchId/submissionId/majorId/expertId 必填；
 * {@code Update} 时仅 assignId 必填，其余字段做部分更新（如只改截止时间）。
 * 注意：已有问卷/评分的分配单改归属字段会被 Service 引用闸门拦截。
 *
 * @author yly
 */
@Schema(description = "评审任务分配（专家×专业×轮次）·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalReviewAssignBo
{
    /** 分配ID（新增留空，修改必填） */
    @NotNull(message = "分配ID不能为空", groups = ValidateGroups.Update.class)
    @Schema(description = "分配ID，新增留空、修改必填", example = "1")
    private Long assignId;

    /** 分配编码 */
    @Size(max = 40, message = "分配编码最长40个字符")
    @Schema(description = "分配编码，新增时留空则自动生成", example = "RA-000001")
    private String assignCode;

    /** 评审批次ID */
    @NotNull(message = "评审批次ID（A 线 eval_batch）不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "评审批次ID（A 线 eval_batch）", example = "1")
    private Long batchId;

    /** 被评专业提报册ID */
    @NotNull(message = "被评专业提报册ID（A 线 eval_submission）不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "被评专业提报册ID（A 线 eval_submission）", example = "1")
    private Long submissionId;

    /** 专业ID */
    @NotNull(message = "专业ID（A 线 org_major）不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "专业ID（A 线 org_major）", example = "1")
    private Long majorId;

    /** 学院ID */
    @Schema(description = "学院ID", example = "1")
    private Long collegeId;

    /** 专家ID */
    @NotNull(message = "专家ID不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 轮次 */
    @Schema(description = "轮次，默认 1", example = "1")
    private Integer roundNo;

    /** 分配状态 dict: eval_assign_status */
    @Size(max = 24, message = "分配状态最长24个字符")
    @Schema(description = "分配状态，字典 eval_assign_status：assigned待接收 / accepted已接收 / scoring评分中 / submitted已提交 / coi_locked冲突锁定 / exempted人工豁免 / re_assigned已重派 / timeout逾期", example = "assigned")
    private String assignStatus;

    /** COI 状态 dict: eval_coi_status */
    @Size(max = 20, message = "COI 状态最长20个字符")
    @Schema(description = "COI 状态，字典 eval_coi_status：unfilled未申报 / cleared无冲突 / hit命中回避", example = "unfilled")
    private String coiStatus;

    /** 分配人 */
    @Schema(description = "分配人用户ID", example = "1")
    private Long assignUserId;

    /** 分配时间 */
    @Schema(description = "分配时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date assignTime;

    /** 专家接收时间 */
    @Schema(description = "专家接收时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date acceptTime;

    /** 评分截止时间 */
    @Schema(description = "评分截止时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deadlineAt;

    /** 提交时间 */
    @Schema(description = "评分提交时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date submitTime;

    /** 是否终评（1是 0否） */
    @Schema(description = "是否终评（1是 0否）", example = "1")
    private String isFinalFlag;

    /** 匿名编号（当前不消费：专家实名评审） */
    @Size(max = 16, message = "匿名编号最长16个字符")
    @Schema(description = "匿名编号（留列不消费：当前为专家实名评审）", example = "A-01")
    private String anonymousNo;

    /** 材料不全标记（1是 0否；仅作页面提醒，不拦截） */
    @Schema(description = "材料不全标记（1是 0否）。仅用于页面提醒，不限制专家结论类别", example = "0")
    private String materialIncompleteFlag;
}
