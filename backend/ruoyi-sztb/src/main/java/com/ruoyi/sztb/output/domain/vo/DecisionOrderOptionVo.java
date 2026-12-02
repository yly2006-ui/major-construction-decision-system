package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 决策单下拉项视图对象（模块 07 · 新增行动任务表单的「决策单ID」下拉）
 *
 * <p>为什么不复用 {@link DecisionOrderVo}：下拉只需要「选中值 + 拼标签用的名字」，
 * 决策单上的结论正文、资源政策、调整理由、加权分、上年对比下发过去纯属浪费；
 * 而新增任务表单真正要的是「选完这张单子，就知道任务该挂到哪个专业 / 学院 / 学年」，
 * 所以这里把四个名称一次带回，并额外给一个服务端拼好的 {@code label}。
 *
 * <p><b>专业ID / 学院ID 只作回显，不作入参</b>：{@code decision_task} 上的这两个列是冗余字段，
 * 新增任务时服务端一律从决策单带出（见 {@code DecisionTaskServiceImpl#insertTask}）。
 * 前端让用户另选一遍反而能造出「任务的专业 ≠ 决策单的专业」的不一致行。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "决策单下拉项（新增行动任务表单用）")
public class DecisionOrderOptionVo
{
    /** 决策单ID（选中值，写入 decision_task.order_id） */
    @Schema(description = "决策单ID（decision_order.order_id），写入 decision_task.order_id", example = "1")
    private Long orderId;

    /** 决策单编号（下拉里可读的单号，比自增ID好认） */
    @Schema(description = "决策单编号，如 DO-2026-0001", example = "DO-2026-0001")
    private String orderCode;

    /**
     * 下拉展示标签：单号 + 专业 + 学院 + 学年（服务端拼好）
     *
     * <p>拼装口径见 {@code DecisionOrderServiceImpl#buildLabel}：缺哪一段跳哪一段，
     * 不会留下孤零零的分隔符。前端可直接用它做选项文案，也可以自己拿下面四个名称另拼。
     */
    @Schema(description = "下拉展示标签（单号 + 专业 + 学院 + 学年，服务端拼好）",
            example = "DO-2026-0001 · 软件工程 · 计算机与信息工程学院 · 2026-2027 学年")
    private String label;

    /** 批次ID */
    @Schema(description = "评审批次ID（A 线 eval_batch）", example = "1")
    private Long batchId;

    /** 批次名称（展示名，服务端批量回填） */
    @Schema(description = "批次名称（服务端回填）", example = "2026 年第一轮专业评估")
    private String batchName;

    /** 学年ID */
    @Schema(description = "学年ID（A 线 eval_school_year）", example = "1")
    private Long yearId;

    /** 学年名称（展示名，服务端批量回填） */
    @Schema(description = "学年名称（服务端回填）", example = "2026-2027 学年")
    private String yearName;

    /** 专业ID（回显用：「任务会挂到哪个专业」） */
    @Schema(description = "专业ID（回显用，新增任务时不必回传）", example = "1")
    private Long majorId;

    /** 专业名称（展示名，服务端批量回填） */
    @Schema(description = "专业名称（服务端回填）", example = "软件工程")
    private String majorName;

    /** 学院ID（回显用：「任务会挂到哪个学院」） */
    @Schema(description = "学院ID（回显用，新增任务时不必回传）", example = "1")
    private Long collegeId;

    /** 学院名称（展示名，服务端批量回填） */
    @Schema(description = "学院名称（服务端回填）", example = "计算机与信息工程学院")
    private String collegeName;

    /** 分类结论 dict: eval_verdict_category */
    @Schema(description = "分类结论，字典 eval_verdict_category（focus重点强化 transform升级培育 "
            + "restructure限制撤销 incubating培育观察）", example = "focus")
    private String category;

    /** 状态 dict: eval_order_status */
    @Schema(description = "决策单状态，字典 eval_order_status：active执行中 / rolling续办 / closed已闭环",
            example = "active")
    private String orderStatus;
}
