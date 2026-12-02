package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 评审任务分配（专家×专业×轮次）·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "评审任务分配（专家×专业×轮次）·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalReviewAssignQueryDto
{
    @Schema(description = "分配编码，新增时留空则自动生成")
    private String assignCode;

    @Schema(description = "分配状态，字典 eval_assign_status：assigned待接收 / accepted已接收 / scoring评分中 / submitted已提交 / coi_locked冲突锁定 / exempted人工豁免 / re_assigned已重派 / timeout逾期")
    private String assignStatus;

    @Schema(description = "评审批次ID（A 线 eval_batch）")
    private Long batchId;

    @Schema(description = "COI 状态，字典 eval_coi_status：unfilled未申报 / cleared无冲突 / hit命中回避")
    private String coiStatus;

    @Schema(description = "学院ID")
    private Long collegeId;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "是否终评（1是 0否）")
    private String isFinalFlag;

    @Schema(description = "专业ID（A 线 org_major）")
    private Long majorId;

    @Schema(description = "轮次，默认 1")
    private Integer roundNo;

    @Schema(description = "被评专业提报册ID（A 线 eval_submission）")
    private Long submissionId;
}
