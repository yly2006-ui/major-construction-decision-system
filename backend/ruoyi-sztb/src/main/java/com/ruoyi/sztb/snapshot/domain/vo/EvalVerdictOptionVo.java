package com.ruoyi.sztb.snapshot.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 审定记录下拉项视图对象（模块 06 · 「生成决策单」表单的「审定记录ID」下拉）
 *
 * <p>为什么不复用 {@link EvalVerdictVo}：下拉只需要「选中值 + 拼标签用的名字 +
 * 一眼能认出这是哪一条的类别与分数」，审定记录上那 30 多个字段（命中层级、闸门状态、
 * 调整理由、参数版本号…）下发过去纯属浪费。
 *
 * <p><b>本接口出的每一行都是可直接生成决策单的</b>：审定已通过（approved）且最终类别非空。
 * 两个条件是写路径 {@code DecisionOrderServiceImpl#generateByVerdict} 的前置校验，
 * 候选口径与写路径严格对齐——候选里选得到的，提交就必须能成功。
 *
 * <p><b>{@code batchId} / {@code majorId} / {@code collegeId} 只作回显，不作入参</b>：
 * 生成决策单时服务端一律从审定记录带出（见 {@code DecisionOrderServiceImpl#generateByVerdict}），
 * 前端让用户另选一遍反而能造出「决策单的专业 ≠ 审定记录的专业」的不一致行。
 *
 * @author ocy
 */
@Getter
@Setter
@NoArgsConstructor
@Schema(description = "审定记录下拉项（生成决策单表单用）")
public class EvalVerdictOptionVo
{
    /** 审定记录ID（选中值，用于 POST /sztb/output/order/generate/{verdictId}） */
    @Schema(description = "审定记录ID（eval_verdict.verdict_id），生成决策单时作为路径参数", example = "1")
    private Long verdictId;

    /**
     * 下拉展示标签：专业 + 学院 + 批次（服务端拼好）
     *
     * <p>拼装口径见 {@code EvalVerdictServiceImpl#buildLabel}：缺哪一段跳哪一段，
     * 不会留下孤零零的分隔符。前端可直接用它做选项文案，也可以自己拿下面几个名称另拼。
     */
    @Schema(description = "下拉展示标签（专业 + 学院 + 批次，服务端拼好）",
            example = "软件工程 · 计算机与信息工程学院 · 2026-2027 学年·年度评审批次")
    private String label;

    /** 批次ID */
    @Schema(description = "评审批次ID（A 线 eval_batch），回显用", example = "1")
    private Long batchId;

    /** 批次名称（展示名，服务端批量回填） */
    @Schema(description = "批次名称（服务端回填）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    /** 学年ID */
    @Schema(description = "学年ID（A 线 eval_school_year），回显用", example = "1")
    private Long yearId;

    /** 学年名称（展示名，服务端批量回填） */
    @Schema(description = "学年名称（服务端回填）", example = "2026-2027 学年")
    private String yearName;

    /** 专业ID（回显用：「这张决策单会落在哪个专业」） */
    @Schema(description = "专业ID（A 线 org_major），回显用，生成时不必回传", example = "1")
    private Long majorId;

    /** 专业名称（展示名，服务端批量回填） */
    @Schema(description = "专业名称（服务端回填）", example = "软件工程")
    private String majorName;

    /** 学院ID（回显用：「这张决策单会落在哪个学院」） */
    @Schema(description = "学院ID（A 线 org_college），回显用，生成时不必回传", example = "1")
    private Long collegeId;

    /** 学院名称（展示名，服务端批量回填；学院为空时为 null） */
    @Schema(description = "学院名称（服务端回填）", example = "计算机与信息工程学院")
    private String collegeName;

    /**
     * 教务处最终类别 dict: eval_verdict_category
     *
     * <p>决策单会照这个类别写 category，选单前值得让用户看一眼——同一个专业跨批次会有多条审定，
     * 批次名不一样但类别可能完全不同（本批次定为重点强化、上一批次定为结构调整）。
     */
    @Schema(description = "教务处最终类别，字典 eval_verdict_category（focus重点强化 transform升级培育 "
            + "restructure限制撤销 incubating培育观察 cross交叉融合）", example = "focus")
    private String finalCategory;

    /** 加权分（决策单的 score 就是它，选单前预览用） */
    @Schema(description = "加权分（直接写进决策单的 score）", example = "4.20")
    private BigDecimal weightedScore;

    /**
     * 该审定记录已生成的决策单ID
     *
     * <p>默认候选已把「已生成过」的审定滤掉了，所以走默认口径时这里恒为 null；
     * 只有传 {@code includeGenerated=true} 才会看到非空值（那时前端应把这些项置灰——
     * 生成接口对同一审定记录是幂等的，再点一次只会返回既有那张单子，不会新建）。
     */
    @Schema(description = "已生成的决策单ID（默认候选已滤掉这类审定，故默认为 null）", example = "1")
    private Long orderId;

    /** 已生成的决策单编号（默认候选恒为 null，口径同上） */
    @Schema(description = "已生成的决策单编号（默认候选恒为 null）", example = "DO-2026-0001")
    private String orderCode;
}
