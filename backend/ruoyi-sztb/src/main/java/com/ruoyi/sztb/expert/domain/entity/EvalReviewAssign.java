package com.ruoyi.sztb.expert.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 评审任务分配对象 eval_review_assign
 *
 * 一个「专家 × 专业 × 轮次」就是一条分配记录，是专家打分的入口单据。
 * COI 问卷、冲突日志、评分三张表都通过 assign_id 挂在它下面。
 *
 * 约束：
 * 1. uk_ra_code——分配编码全局唯一；
 * 2. uk_ra_batch_major_expert_round——同一批次下，同一专家对同一专业同一轮次只能有一条；
 * 3. 本表无删除标志，删除为物理删除，但**已有 COI 问卷/冲突日志/评分引用时拒绝删除**，
 *    否则那些记录会指向一条不存在的分配单；
 * 4. batch_id / submission_id 指向 A 线表，落库前校验存在性（2026-09-26 补，A 线批次/填报已上线）；
 *    major_id / college_id 暂只校验非空（学院归属待改服务端反查时一并收敛）。
 *
 * @author yly
 */
@Schema(description = "评审任务分配（专家×专业×轮次）")
@TableName("eval_review_assign")
@Getter
@Setter
@NoArgsConstructor
public class EvalReviewAssign extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 分配ID */
    @Schema(description = "分配ID", example = "1")
    @TableId(value = "assign_id", type = IdType.AUTO)
    private Long assignId;

    /** 分配编码 */
    @Schema(description = "分配编码，新增时留空则自动生成", example = "RA-000001")
    private String assignCode;

    /** 评审批次ID */
    @Schema(description = "评审批次ID（A 线 eval_batch）", example = "1")
    private Long batchId;

    /** 被评专业提报册ID */
    @Schema(description = "被评专业提报册ID（A 线 eval_submission）", example = "1")
    private Long submissionId;

    /** 专业ID */
    @Schema(description = "专业ID（A 线 org_major）", example = "1")
    private Long majorId;

    /** 学院ID */
    @Schema(description = "学院ID", example = "1")
    private Long collegeId;

    /** 专家ID */
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 轮次 */
    @Schema(description = "轮次，默认 1", example = "1")
    private Integer roundNo;

    /** 分配状态 dict: eval_assign_status */
    @Schema(description = "分配状态，字典 eval_assign_status：assigned待接收 / accepted已接收 / scoring评分中 / submitted已提交 / coi_locked冲突锁定 / exempted人工豁免 / re_assigned已重派 / timeout逾期", example = "assigned")
    private String assignStatus;

    /** COI 状态 dict: eval_coi_status */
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

    /**
     * 匿名编号
     *
     * <p>当前为专家实名评审、直接看被评专业材料，不做匿名。
     * 字段按库设计保留，不写入、不返回、不参与任何判断。
     */
    @Schema(description = "匿名编号（留列不消费：当前为专家实名评审）", example = "A-01")
    private String anonymousNo;

    /** 材料不全标记（1是 0否；仅作页面提醒，不拦截） */
    @Schema(description = "材料不全标记（1是 0否）。仅用于页面提醒，不限制专家结论类别", example = "0")
    private String materialIncompleteFlag;
}
