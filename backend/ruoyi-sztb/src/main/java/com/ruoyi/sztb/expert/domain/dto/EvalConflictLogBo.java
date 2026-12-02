package com.ruoyi.sztb.expert.domain.dto;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 冲突匹配与处置日志（只追加）·新增入参
 *
 * @author yly
 */
@Schema(description = "冲突匹配与处置日志（只追加）·新增入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalConflictLogBo
{
    /** 主键（新增留空） */
    @Schema(description = "主键，新增留空", example = "1")
    private Long id;

    /** 批次ID */
    @NotNull(message = "评审批次ID不能为空")
    @Schema(description = "评审批次ID", example = "1")
    private Long batchId;

    /** 评审任务ID */
    @Schema(description = "评审任务ID，可为空（人工发现时可能还没有分配单）", example = "1")
    private Long assignId;

    /** 专家ID */
    @NotNull(message = "专家ID不能为空")
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 被评专业ID */
    @NotNull(message = "被评专业ID不能为空")
    @Schema(description = "被评专业ID", example = "1")
    private Long majorId;

    /** 命中来源 dict: eval_coi_source */
    @NotBlank(message = "matchSource不能为空")
    @Size(max = 24, message = "命中来源最长24个字符")
    @Schema(description = "命中来源，字典 eval_coi_source：auto_assign分配时自动匹配 / coi_survey问卷申报 / manual人工发现", example = "coi_survey")
    private String matchSource;

    /** 匹配方式 dict: eval_match_type */
    @Size(max = 24, message = "匹配方式最长24个字符")
    @Schema(description = "匹配方式，字典 eval_match_type：uscc 同一家企业（ent_id 相等） / name 名称完全相同 / alias 曾用名完全相同（均精确比对）", example = "uscc")
    private String matchType;

    /** 命中企业ID */
    @Schema(description = "匹配命中的企业ID", example = "1")
    private Long matchedEntId;

    /** 命中企业名称（快照） */
    @Size(max = 200, message = "命中企业名称（快照最长200个字符")
    @Schema(description = "命中企业名称（快照，便于回查）", example = "某某科技有限公司")
    private String conflictEntName;

    /** 处置动作 dict: eval_conflict_action */
    @NotBlank(message = "actionTaken不能为空")
    @Size(max = 24, message = "处置动作最长24个字符")
    @Schema(description = "处置动作，字典 eval_conflict_action：locked锁定分配 / re_assigned重派任务 / exempted人工豁免", example = "locked")
    private String actionTaken;

    /** 人工豁免理由（必须填写留痕） */
    @Size(max = 1000, message = "人工豁免理由最长1000个字符")
    @Schema(description = "人工豁免理由，actionTaken=exempted 时必填", example = "经教务处核实该专家已于三年前离职，不构成利益冲突")
    private String exemptReason;

    /** 操作人 */
    @Schema(description = "操作人用户ID", example = "1")
    private Long operatorUserId;

    /** 操作时间 */
    @Schema(description = "操作时间")
    @NotNull(message = "operateTime不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operateTime;
}
