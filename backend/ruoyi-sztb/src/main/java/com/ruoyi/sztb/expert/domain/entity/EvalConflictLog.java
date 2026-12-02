package com.ruoyi.sztb.expert.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 冲突匹配与处置日志对象 eval_conflict_log（D3 ）
 *
 * 记录一次利益冲突的发现与处置，命中与豁免都会进入年度回检。
 * 本表为**只追加**的证据表：不提供修改与删除入口，写错了只能再追加一条更正记录。
 *
 * 说明：本表没有 BaseEntity 的四个审计字段，操作人由 operator_user_id 承担、
 * 时间由 operate_time 承担，故不继承 BaseEntity。
 *
 * @author yly
 */
@Schema(description = "冲突匹配与处置日志（只追加）")
@TableName("eval_conflict_log")
@Getter
@Setter
@NoArgsConstructor
public class EvalConflictLog
{
    /** 主键 */
    @Schema(description = "主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 批次ID */
    @Schema(description = "评审批次ID", example = "1")
    private Long batchId;

    /** 评审任务ID */
    @Schema(description = "评审任务ID，可为空（人工发现时可能还没有分配单）", example = "1")
    private Long assignId;

    /** 专家ID */
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 被评专业ID */
    @Schema(description = "被评专业ID", example = "1")
    private Long majorId;

    /** 命中来源 dict: eval_coi_source */
    @Schema(description = "命中来源，字典 eval_coi_source：auto_assign分配时自动匹配 / coi_survey问卷申报 / manual人工发现", example = "coi_survey")
    private String matchSource;

    /** 匹配方式 dict: eval_match_type */
    @Schema(description = "匹配方式，字典 eval_match_type：uscc 同一家企业（ent_id 相等） / name 名称完全相同 / alias 曾用名完全相同（均精确比对）", example = "uscc")
    private String matchType;

    /** 命中企业ID */
    @Schema(description = "匹配命中的企业ID", example = "1")
    private Long matchedEntId;

    /** 命中企业名称（快照） */
    @Schema(description = "命中企业名称（快照，便于回查）", example = "某某科技有限公司")
    private String conflictEntName;

    /** 处置动作 dict: eval_conflict_action */
    @Schema(description = "处置动作，字典 eval_conflict_action：locked锁定分配 / re_assigned重派任务 / exempted人工豁免", example = "locked")
    private String actionTaken;

    /** 人工豁免理由（必须填写留痕） */
    @Schema(description = "人工豁免理由，actionTaken=exempted 时必填", example = "经教务处核实该专家已于三年前离职，不构成利益冲突")
    private String exemptReason;

    /** 操作人 */
    @Schema(description = "操作人用户ID", example = "1")
    private Long operatorUserId;

    /** 操作时间 */
    @Schema(description = "操作时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date operateTime;
}
