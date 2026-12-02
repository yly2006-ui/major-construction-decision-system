package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 评审任务下拉项视图对象（模块 05 · 新增 COI 问卷表单的「评审任务ID」下拉）
 *
 * <p>为什么单独一个 Vo 而不复用 {@link EvalReviewAssignVo}：
 * <ol>
 *   <li>下拉只需要「选中值 + 拼标签用的名字 + 待办状态」，分配单上的 20 多个字段（deadlineAt、
 *       materialIncompleteFlag、anonymousNo…）下发过去纯属浪费；</li>
 *   <li>{@code surveyId} 不在分配单上，是 {@code eval_coi_survey} 的左连接结果，
 *       分配单 Vo 里没有这一列。</li>
 * </ol>
 *
 * <p><b>状态字段是给页面标待办用的</b>：{@code assignStatus}（assigned/accepted/scoring/submitted/
 * coi_locked/exempted/re_assigned/timeout）与 {@code coiStatus}（unfilled/cleared/hit）都是字典编码，
 * 前端按 {@code eval_assign_status} / {@code eval_coi_status} 翻译成标签。
 *
 * @author yly
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "评审任务下拉项（新增 COI 问卷用）")
public class EvalReviewAssignOptionVo
{
    /** 评审任务ID（选中值，写入 eval_coi_survey.assign_id） */
    @Schema(description = "评审任务ID（eval_review_assign.assign_id），写入 COI 问卷的 assign_id", example = "1")
    private Long assignId;

    /** 分配编码（下拉里可读的单号，比自增ID好认） */
    @Schema(description = "分配编码，如 RA-000001", example = "RA-000001")
    private String assignCode;

    /** 评审批次ID */
    @Schema(description = "评审批次ID（A 线 eval_batch）", example = "1")
    private Long batchId;

    /** 批次名称（展示名，服务端批量回填） */
    @Schema(description = "批次名称（服务端回填，前端无需再映射）", example = "2026 年第一轮专业评估")
    private String batchName;

    /** 专家ID */
    @Schema(description = "专家ID（eval_expert.expert_id）", example = "1")
    private Long expertId;

    /** 专家姓名（展示名，服务端批量回填） */
    @Schema(description = "专家姓名（服务端回填，前端无需再映射）", example = "张三")
    private String expertName;

    /** 被评专业ID */
    @Schema(description = "被评专业ID（A 线 org_major）", example = "1")
    private Long majorId;

    /** 专业名称（展示名，服务端批量回填） */
    @Schema(description = "专业名称（服务端回填，前端无需再映射）", example = "软件工程")
    private String majorName;

    /** 学院ID */
    @Schema(description = "学院ID（可能为空——历史分配单有此列为 null 的行）", example = "1")
    private Long collegeId;

    /** 学院名称（展示名，服务端批量回填；学院为空时为 null） */
    @Schema(description = "学院名称（服务端回填，分配单未填学院时为 null）", example = "计算机与信息工程学院")
    private String collegeName;

    /** 轮次 */
    @Schema(description = "轮次", example = "1")
    private Integer roundNo;

    /** 分配状态 dict: eval_assign_status */
    @Schema(description = "分配状态，字典 eval_assign_status：assigned待接收 / accepted已接收 / scoring评分中 / "
            + "submitted已提交 / coi_locked冲突锁定 / exempted人工豁免 / re_assigned已重派 / timeout逾期", example = "assigned")
    private String assignStatus;

    /** COI 状态 dict: eval_coi_status */
    @Schema(description = "COI 状态，字典 eval_coi_status：unfilled未申报 / cleared无冲突 / hit命中回避", example = "unfilled")
    private String coiStatus;

    /**
     * 该任务已有的 COI 问卷ID
     *
     * <p>默认候选已把「已有问卷」的任务滤掉了，所以走默认口径时这里恒为 null；
     * 只有传 {@code includeSurveyed=true} 才会看到非空值（那时前端应把这些项置灰——
     * {@code uk_coi_assign} 唯一键 + 服务层校验都会拒绝第二份问卷）。
     */
    @Schema(description = "已有 COI 问卷ID（默认候选已滤掉这类任务，故默认为 null）", example = "1")
    private Long surveyId;
}
