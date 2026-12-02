package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专业负责人可填报批次视图对象（模块 04，工作台入口）
 *
 * <p>是「批次 + 我在该批次的册子」的合并视图：批次字段来自 eval_batch，
 * 册子字段来自 eval_submission，册子还没生成时后者整组为空。
 *
 * <p>stage 与 submissionStatus 都只回原始字典值，不回 label——与 EvalBatchVo 一致，
 * 前端读字典 eval_batch_stage / eval_submission_status 自行翻译，避免服务端再维护一份
 * 与字典可能漂移的中文映射。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "专业负责人可填报批次视图对象")
public class SubmissionBatchVo
{
    /** 批次ID */
    @Schema(description = "批次ID，拿到后即可调 /sztb/fill/submission/my/{batchId} 打开工作台", example = "1")
    private Long batchId;

    /** 批次号 */
    @Schema(description = "批次号，如 B-2026-2027", example = "B-2026-2027")
    private String batchCode;

    /** 批次规范名 */
    @Schema(description = "批次规范名（BR-ACAD-02）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    /** 批次类型 dict: eval_batch_type */
    @Schema(description = "批次类型，字典 eval_batch_type：annual年度评审 / special专项", example = "annual")
    private String batchType;

    /** 阶段 dict: eval_batch_stage */
    @Schema(description = "批次阶段，字典 eval_batch_stage：prepare筹备 / filling填报期 / snapshot快照定格 / "
            + "reviewing评审期 / verdict审定 / list_lock清单锁定；已归档(archived)的批次不出现在本列表", example = "filling")
    private String stage;

    /** 填报截止时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "填报截止时间，供工作台倒计时；批次未设置时为空", example = "2026-11-15 23:59:59")
    private Date fillDeadline;

    /** 快照定格日 */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "快照定格日；填报期结束的硬边界", example = "2026-11-30")
    private Date snapshotDate;

    /** 册子ID */
    @Schema(description = "我在本批次的册子ID；**为空表示还没打开过工作台**——册子是打开时才懒生成的，"
            + "前端看到空值应引导用户进入填报，而不是当成异常", example = "902")
    private Long submissionId;

    /** 册子状态 dict: eval_submission_status */
    @Schema(description = "册子状态，字典 eval_submission_status；册子不存在时为空", example = "draft")
    private String submissionStatus;

    /** 册子状态中文名 */
    @Schema(description = "册子状态中文名（服务端按字典翻译，前端可直接展示）", example = "草稿")
    private String submissionStatusLabel;
}
