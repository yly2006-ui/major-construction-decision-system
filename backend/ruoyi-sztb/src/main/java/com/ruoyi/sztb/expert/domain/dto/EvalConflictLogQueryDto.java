package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 冲突匹配与处置日志（只追加）·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "冲突匹配与处置日志（只追加）·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalConflictLogQueryDto
{
    @Schema(description = "处置动作，字典 eval_conflict_action：locked锁定分配 / re_assigned重派任务 / exempted人工豁免")
    private String actionTaken;

    @Schema(description = "评审任务ID，可为空（人工发现时可能还没有分配单）")
    private Long assignId;

    @Schema(description = "评审批次ID")
    private Long batchId;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "被评专业ID")
    private Long majorId;

    @Schema(description = "命中来源，字典 eval_coi_source：auto_assign分配时自动匹配 / coi_survey问卷申报 / manual人工发现")
    private String matchSource;

    @Schema(description = "匹配方式，字典 eval_match_type：uscc 同一家企业（ent_id 相等） / name 名称完全相同 / alias 曾用名完全相同（均精确比对）")
    private String matchType;
}
