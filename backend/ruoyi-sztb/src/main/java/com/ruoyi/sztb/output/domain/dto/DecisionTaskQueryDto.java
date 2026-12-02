package com.ruoyi.sztb.output.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策单行动任务·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "决策单行动任务·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class DecisionTaskQueryDto
{
    @Schema(description = "学院ID（冗余）")
    private Long collegeId;

    @Schema(description = "专业ID（冗余，跨学年滚动查询）")
    private Long majorId;

    @Schema(description = "决策单ID")
    private Long orderId;

    @Schema(description = "责任主体 dict: eval_decision_owner_type（college学院 major专业 office教务处）")
    private String ownerType;

    @Schema(description = "任务类别 dict: eval_task_category（evidence佐证 course课程 faculty师资 facility实训 enterprise企业）")
    private String taskCategory;

    @Schema(description = "任务编码")
    private String taskCode;

    @Schema(description = "状态 dict: eval_task_status（pending待启动 in_progress进行中 done已完成 overdue逾期 closed已归档 cancelled已取消）")
    private String taskStatus;
}
