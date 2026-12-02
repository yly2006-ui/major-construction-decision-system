package com.ruoyi.sztb.fill.domain.vo;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 填报台账统计视图对象（模块 04 / T04-1）
 *
 * 驾驶舱与学院台账共用同一份口径：各状态计数互斥（一份册子同时只在一个状态），
 * 所以 draftCount + submittedCount + collegeAuditCount + rejectedCount + lockedCount +
 * snapshotCount 应当等于 total。
 * <p>
 * completeRate <b>可为 null</b>：total 为 0 时无意义，返回 null 而不是 0——
 * 前端拿到 null 显示「—」，显示 0% 会让「还没生成册子」被误读成「完成率为零」。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "填报台账统计视图对象")
public class SubmissionStatsVo
{
    /** 册子总数 */
    @Schema(description = "册子总数（筛选条件下的总量）", example = "41")
    private Long total;

    /** 草稿数 */
    @Schema(description = "草稿数（status=draft）", example = "10")
    private Long draftCount;

    /** 已提交数 */
    @Schema(description = "已提交数（status=submitted）", example = "0")
    private Long submittedCount;

    /** 学院审核中数 */
    @Schema(description = "学院审核中数（status=college_audit）", example = "20")
    private Long collegeAuditCount;

    /** 已驳回数 */
    @Schema(description = "已驳回数（status=rejected）", example = "5")
    private Long rejectedCount;

    /** 已锁定数 */
    @Schema(description = "已锁定数（status=locked）", example = "6")
    private Long lockedCount;

    /** 已快照数 */
    @Schema(description = "已快照数（status=snapshot，由 B 线冻结时写入）", example = "0")
    private Long snapshotCount;

    /** 完成率 */
    @Schema(description = "完成率（已锁定+已快照 占 总数 的比例，保留 4 位小数；total=0 时为 null，前端显示「—」）",
            example = "0.1463")
    private BigDecimal completeRate;
}
