package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 冲突匹配与处置日志（只追加）·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "冲突匹配与处置日志（只追加）·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalConflictLogVo
{
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "评审批次ID")
    private Long batchId;

    @Schema(description = "批次名称（关联 A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "评审任务ID，可为空（人工发现时可能还没有分配单）")
    private Long assignId;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "专家姓名（关联 B 线 eval_expert，仅展示用，由 Service 批量补名）", example = "张伟")
    private String expertName;

    @Schema(description = "被评专业ID")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "命中来源，字典 eval_coi_source：auto_assign分配时自动匹配 / coi_survey问卷申报 / manual人工发现")
    private String matchSource;

    @Schema(description = "匹配方式，字典 eval_match_type：uscc 同一家企业（ent_id 相等） / name 名称完全相同 / alias 曾用名完全相同（均精确比对）")
    private String matchType;

    @Schema(description = "匹配命中的企业ID")
    private Long matchedEntId;

    @Schema(description = "命中企业当前名称（关联 dim_sample_enterprise，由 Service 批量补名；"
            + "conflictEntName 为登记时的名称快照，两者可能不同）")
    private String matchedEntName;

    @Schema(description = "命中企业名称（快照，便于回查）")
    private String conflictEntName;

    @Schema(description = "处置动作，字典 eval_conflict_action：locked锁定分配 / re_assigned重派任务 / exempted人工豁免")
    private String actionTaken;

    @Schema(description = "人工豁免理由，actionTaken=exempted 时必填")
    private String exemptReason;

    @Schema(description = "操作人用户ID")
    private Long operatorUserId;

    @Schema(description = "操作人姓名（关联 sys_user.nick_name，仅展示用，由 Service 批量补名）", example = "赵六")
    private String operatorName;

    @Schema(description = "操作时间")
    private Date operateTime;
}
