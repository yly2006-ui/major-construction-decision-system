package com.ruoyi.sztb.expert.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 批次评审进度（模块 05 · 页面 P11a「评审进度」）
 *
 * <p>一个批次的评审推进情况：总体四项 + 逾期专家清单 + 任务明细。
 *
 * <p><b>与驾驶舱「评审进度摘要」的区别</b>：
 * 驾驶舱那份（{@code /sztb/dashboard/review-progress-summary}）是**全局 / 按学年**的概览，
 * 给大屏用；本 VO 是**按单个批次**的运营视图，给教务处逐条催办用。
 * 两者口径一致（已提交取 {@code assign_status='submitted'}），但作用域不同，不要互相替代。
 *
 * @author yly
 */
@Schema(description = "批次评审进度")
@Getter
@Setter
@NoArgsConstructor
public class BatchReviewProgressVo
{
    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "批次号，如 B-2026-2027")
    private String batchCode;

    @Schema(description = "批次规范名")
    private String batchName;

    @Schema(description = "批次当前阶段，字典 eval_batch_stage")
    private String stage;

    @Schema(description = "总体进度")
    private Overall overall;

    @Schema(description = "逾期未提交的任务（含专家姓名，供催办）")
    private List<OverdueExpert> overdueExperts;

    @Schema(description = "任务明细（上限 500 条；需要翻页请走 /sztb/expert/assign/list）")
    private List<TaskItem> perTask;

    /**
     * 总体进度
     *
     * <p>四个分类<b>互斥且可加和</b>：
     * {@code done + pending + blocked = total}。
     * {@code overdue} 是 {@code pending} 的子集（已过截止时间但仍可评），不要相加。
     *
     * <p>{@code pending} 必须先扣掉冲突锁定的任务（{@code assign_status='coi_locked'}）：
     * 锁定任务既不能评分、也不属于「待评」，不扣会让待评虚高、且三列相加超过总数。
     */
    @Schema(description = "总体进度")
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Overall
    {
        @Schema(description = "评审任务总数")
        private Integer total;

        @Schema(description = "已完成（assign_status=submitted）")
        private Integer done;

        @Schema(description = "待评（total - done - blocked；含下面已逾期的部分）")
        private Integer pending;

        @Schema(description = "冲突锁定不可评（assign_status=coi_locked，等教务处重派或豁免）")
        private Integer blocked;

        @Schema(description = "已逾期未提交（pending 的子集，不是并列项）")
        private Integer overdue;
    }

    /**
     * 逾期未提交的任务
     */
    @Schema(description = "逾期任务")
    @Getter
    @Setter
    @NoArgsConstructor
    public static class OverdueExpert
    {
        @Schema(description = "分配ID")
        private Long assignId;

        @Schema(description = "分配编码")
        private String assignCode;

        @Schema(description = "专家ID")
        private Long expertId;

        @Schema(description = "专家姓名")
        private String expertName;

        @Schema(description = "评分截止时间")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private Date deadlineAt;
    }

    /**
     * 任务明细行
     */
    @Schema(description = "任务明细行")
    @Getter
    @Setter
    @NoArgsConstructor
    public static class TaskItem
    {
        @Schema(description = "分配ID")
        private Long assignId;

        @Schema(description = "分配编码")
        private String assignCode;

        @Schema(description = "专家ID")
        private Long expertId;

        @Schema(description = "专家姓名")
        private String expertName;

        @Schema(description = "专业ID")
        private Long majorId;

        @Schema(description = "专业名称")
        private String majorName;

        @Schema(description = "COI 状态，字典 eval_coi_status：unfilled / cleared / hit")
        private String coiStatus;

        @Schema(description = "分配状态，字典 eval_assign_status")
        private String assignStatus;

        @Schema(description = "是否已提交（= assignStatus=='submitted' 的布尔冗余，前端画勾叉更省事）")
        private Boolean submitted;

        @Schema(description = "评分截止时间")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
        private Date deadlineAt;
    }
}
