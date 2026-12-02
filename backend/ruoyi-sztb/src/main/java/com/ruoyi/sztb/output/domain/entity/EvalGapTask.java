package com.ruoyi.sztb.output.domain.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 差异说明任务 eval_gap_task（模块 07）
 *
 * 专业自评与专家校评档位差 ≥2 时自动生成，推送给专业负责人/专家组说明原因。
 * 主键刻意叫 gap_task_id（decision_task 已占用 task_id，同名会让 *_task_id 类外键混淆）。
 *
 * <p><b>本类当前无任何调用方</b>：差异说明流程尚未启用，实体与 {@code EvalGapTaskMapper}
 * 刻意保留，将来启用时补 Service / Controller 即可，表结构无需改动。
 * 看到「字段齐全但没有 Service」时不必误判为功能漏做。
 *
 * @author yly
 */
@Schema(description = "差异说明任务")
@TableName("eval_gap_task")
@Getter
@Setter
@NoArgsConstructor
public class EvalGapTask extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "差异说明任务ID", example = "1")
    @TableId(value = "gap_task_id", type = IdType.AUTO)
    private Long gapTaskId;

    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 学院ID（冗余，学院待办过滤） */
    @Schema(description = "学院ID（冗余，学院待办过滤）", example = "1")
    private Long collegeId;

    /** 维度 dict: eval_ability_dim（faculty师资 course课程 training实训 enterprise企业合作 cost成本） */
    @Schema(description = "维度 dict: eval_ability_dim（faculty师资 course课程 training实训 enterprise企业合作 cost成本）", example = "faculty")
    private String dimCode;

    /** 专业自评档位 1-5 */
    @Schema(description = "专业自评档位 1-5", example = "4")
    private Integer selfLevel;

    /** 专家校评均分档位 */
    @Schema(description = "专家校评均分档位", example = "2.00")    private BigDecimal expertAvgLevel;

    /** 档位差（自评与校评之差的绝对值） */
    @Schema(description = "档位差（自评与校评之差的绝对值）", example = "2")
    private Integer gapValue;

    /** 推送对象 dict: eval_gap_push（prof专业负责人 expert专家组 both双方） */
    @Schema(description = "推送对象 dict: eval_gap_push（prof专业负责人 expert专家组 both双方）", example = "both")
    private String pushTarget;

    /** 状态 dict: eval_gap_status（pending待说明 responded已说明 accepted已采纳 rejected已驳回） */
    @Schema(description = "状态 dict: eval_gap_status（pending待说明 responded已说明 accepted已采纳 rejected已驳回）", example = "pending")
    private String verifyStatus;

    /** 差异说明正文（被推送方填写） */
    @Schema(description = "差异说明正文（被推送方填写）")
    private String responseText;

    /** 说明佐证附件ID */
    @Schema(description = "说明佐证附件ID")
    private Long responseFileId;

    /** 说明提交时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "说明提交时间")
    private Date respondTime;

    /** 说明时限 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "说明时限")
    private Date dueAt;
}
