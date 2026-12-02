package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 评审任务分配（专家×专业×轮次）·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "评审任务分配（专家×专业×轮次）·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalReviewAssignVo
{
    @Schema(description = "分配ID")
    private Long assignId;

    @Schema(description = "分配编码，新增时留空则自动生成")
    private String assignCode;

    @Schema(description = "评审批次ID（A 线 eval_batch）")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "被评专业提报册ID（A 线 eval_submission）")
    private Long submissionId;

    @Schema(description = "专业ID（A 线 org_major）")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "学院ID")
    private Long collegeId;

    @Schema(description = "学院名称（关联 A 线 org_college，仅展示用，由 Service 批量补名）", example = "经济与管理学院")
    private String collegeName;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "专家姓名（关联 B 线 eval_expert，仅展示用，由 Service 批量补名）", example = "张伟")
    private String expertName;

    @Schema(description = "轮次，默认 1")
    private Integer roundNo;

    @Schema(description = "分配状态，字典 eval_assign_status：assigned待接收 / accepted已接收 / scoring评分中 / submitted已提交 / coi_locked冲突锁定 / exempted人工豁免 / re_assigned已重派 / timeout逾期")
    private String assignStatus;

    @Schema(description = "COI 状态，字典 eval_coi_status：unfilled未申报 / cleared无冲突 / hit命中回避")
    private String coiStatus;

    @Schema(description = "分配人用户ID")
    private Long assignUserId;

    @Schema(description = "分配人姓名（关联 sys_user.nick_name，仅展示用，由 Service 批量补名）", example = "孙七")
    private String assignUserName;

    @Schema(description = "分配时间")
    private Date assignTime;

    @Schema(description = "专家接收时间")
    private Date acceptTime;

    @Schema(description = "评分截止时间")
    private Date deadlineAt;

    @Schema(description = "评分提交时间")
    private Date submitTime;

    @Schema(description = "是否终评（1是 0否）")
    private String isFinalFlag;

    @Schema(description = "匿名编号（留列不消费：当前为专家实名评审）")
    private String anonymousNo;

    @Schema(description = "材料不全标记（1是 0否）。当前不计算、恒为 0，前端无需传值")
    private String materialIncompleteFlag;

    @Schema(description = "该任务的专家评分总分档位（1-5，关联 eval_score.total_level；未评为 null），服务端批量关联")
    private java.math.BigDecimal scoreOverall;

    @Schema(description = "冲突原因文案（取该分配单最新一条冲突日志的命中企业名，无冲突日志为 null），服务端批量关联")
    private String conflictReason;
}
