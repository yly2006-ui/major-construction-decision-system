package com.ruoyi.sztb.fill.domain.vo;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专业年度提报册子视图对象（模块 04 / T04-1，展示用，不含审计字段）
 *
 * batchName / yearName / majorName / collegeName / ownerName / statusLabel 都是<b>派生字段，由服务层回填</b>：
 * 册子表里只存 ID 与字典码，名称要 join 批次、学年、专业、学院、用户表才有，
 * MapStruct 侧一律 ignore，不允许「映射出个 null 名称」这种半成品。
 * <p>
 * elapsedMinutes 是从 eval_time_cost 三模块汇总来的净编辑耗时快照列，
 * 不是实时值——实时值看耗时报表接口。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "提报册子视图对象")
public class SubmissionVo
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 业务编码 */
    @Schema(description = "业务编码（uk_sub_code 唯一），如 FILL-CS-001-2026", example = "FILL-CS-001-2026")
    private String submissionCode;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 批次名称（由服务层回填） */
    @Schema(description = "批次名称（由服务层回填）", example = "2026 年度专业建设评审")
    private String batchName;

    /**
     * 批次阶段（由服务层回填，字典 eval_batch_stage）
     *
     * <p>回填它是为了让「哪一份册子该填」在<b>同一份数据里可判</b>：册子表只存 batch_id，
     * 光看 batchId 大小推不出批次处在 prepare / filling / verdict 哪一段，
     * 前端于是只能靠「批次号最大」猜——那正是串台的来源（详见 {@link #current}）。
     */
    @Schema(description = "批次阶段（由服务层回填，字典 eval_batch_stage）："
            + "prepare筹备 / filling填报期 / snapshot快照定格 / reviewing评审期 / "
            + "verdict审定 / list_lock清单锁定 / archived归档", example = "filling")
    private String batchStage;

    /**
     * 是否该专业「当前该填/该看」的那一份册子（服务端判定，列表接口回填）
     *
     * <p><b>为什么要服务端定这一份</b>：一个专业可以同时挂着十几份册子（跨批次、跨学年，
     * 实测某专业 10 份，其中一份是被驳回的老批次）。前端进填报页时是按 majorId 把整份
     * 列表捞回去自己挑的——而「进入填报」的入口只带 majorId、不带批次，于是挑出来的
     * 可能不是用户刚在填的那一份，甚至是被驳回的往届批次，页面上就出现了莫名其妙的
     * 产业链数据。判定规则必须在服务端只有一份，前端才不用猜。
     *
     * <p><b>规则</b>：候选 = 批次阶段在 filling ~ list_lock 之间（排除 archived 与
     * prepare——归档批次是历史、筹备期批次还没派活）；取阶段序位最小的那一份
     * （填报期优先于已快照/已审定），同阶段取批次号最大的。没有候选时不标。
     *
     * <p>按 majorId 分组判定，故台账页一次列多个专业时每个专业各标中一份；
     * 专业无候选册子（或该册子被分页截断在页外）时整页一份都不为 true，
     * 调用方仍须保留原有的兜底挑法。
     */
    @Schema(description = "是否该专业当前该填/该看的那一份册子（服务端判定：非归档非筹备批次里"
            + "阶段序位最小的一份，同阶段取批次号最大）。仅列表接口回填，其余接口为 null", example = "true")
    private Boolean current;

    /** 学年ID */
    @Schema(description = "学年ID（BR-ACAD-01 强制携带）", example = "1")
    private Long yearId;

    /** 学年名称（由服务层回填） */
    @Schema(description = "学年名称（由服务层回填）", example = "2026-2027")
    private String yearName;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 专业名称（由服务层回填） */
    @Schema(description = "专业名称（由服务层回填）", example = "计算机科学与技术")
    private String majorName;

    /** 学院ID（冗余列） */
    @Schema(description = "学院ID（冗余自专业档案，学院台账过滤与行级权限用）", example = "1")
    private Long collegeId;

    /** 学院名称（由服务层回填） */
    @Schema(description = "学院名称（由服务层回填）", example = "计算机与信息工程学院")
    private String collegeName;

    /** 专业负责人用户ID */
    @Schema(description = "专业负责人用户ID（生成时留空，首次打开填报时认领）", example = "1")
    private Long ownerUserId;

    /** 专业负责人姓名（由服务层回填） */
    @Schema(description = "专业负责人姓名（由服务层回填）", example = "张三")
    private String ownerName;

    /** 册子状态 dict: eval_submission_status */
    @Schema(description = "册子状态，字典 eval_submission_status：draft草稿 / submitted已提交 / "
            + "college_audit学院审核中 / rejected已驳回 / locked已锁定 / snapshot已快照", example = "draft")
    private String status;

    /** 状态中文标签（由服务层回填） */
    @Schema(description = "状态中文标签（由服务层按字典回填，前端直接展示）", example = "学院审核中")
    private String statusLabel;

    /** 首次提交时间 */
    @Schema(description = "首次提交时间")
    private Date submitTime;

    /** 最近一次提交时间 */
    @Schema(description = "最近一次提交时间（驳回重提会变）")
    private Date lastSubmitTime;

    /** 锁定时间 */
    @Schema(description = "锁定时间（提交即锁，BR-FILL-05）")
    private Date lockTime;

    /** 被驳回次数 */
    @Schema(description = "被驳回次数", example = "0")
    private Integer rejectCount;

    /** 净编辑耗时（分钟） */
    @Schema(description = "净编辑耗时（分钟，由 eval_time_cost 三模块汇总写入的快照列，BR-FILL-07）", example = "0")
    private Integer elapsedMinutes;

    /** 超填报基准线标记（1是） */
    @Schema(description = "超填报基准线标记（1是，BR-FILL-08 派帮扶工单依据）", example = "0")
    private String helpFlag;

    /** 快照ID */
    @Schema(description = "快照ID（冻结后由 B 线模块 06 回填，A 线只读）")
    private Long snapshotId;

    /** 内容版本号 */
    @Schema(description = "内容版本号（每次提交+1，便于证据链回溯）", example = "1")
    private Integer contentVersion;

    /** 填报进度（由服务层回填） */
    @Schema(description = "填报进度（由服务层回填，列表页不需要时可为 null）")
    private SubmissionProgressVo progress;
}
