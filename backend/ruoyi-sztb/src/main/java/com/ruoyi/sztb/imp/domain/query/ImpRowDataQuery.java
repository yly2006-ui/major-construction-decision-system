package com.ruoyi.sztb.imp.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入指标明细查询参数
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * <p><b>注意：本类没有 batchId 字段，取「某个批次的行数据」要用 importId。</b>
 * {@code imp_row_data} 只挂 {@code import_id}（导入批次），{@code batch_id}（评审批次）
 * 在 {@code imp_batch} 上 —— 两者不是一回事：一个评审批次下可以有多份导入批次。
 * 传了 {@code batchId} 不会被报错，Spring MVC 会**静默忽略未知查询参数**，
 * 结果是「按批次筛」变成「返回范围内全部行数据」，看起来正常但数据是全的。
 * 2026-09-29 复核时确认过这一点，当时的结论是**保持现状 + 在此写明**，不新增字段。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入指标明细查询参数")
public class ImpRowDataQuery {

    /** 导入批次ID */
    @Schema(description = "导入批次ID（精确查询）", example = "1")
    private Long importId;

    /** 专业ID */
    @Schema(description = "专业ID（精确查询），供模块 04 按专业取招生图 / 就业图数据", example = "1")
    private Long majorId;

    /** 指标ID */
    @Schema(description = "指标ID（精确查询）", example = "8009")
    private Long indicatorId;

    /** 指标编码 */
    @Schema(description = "指标编码（精确查询，如 enroll.completeRate）", example = "enroll.completeRate")
    private String indicatorCode;

    /** 数据年份 */
    @Schema(description = "数据年份（精确查询）", example = "2025")
    private Integer dataYear;

    /** 维度细分键 */
    @Schema(description = "维度细分键（精确查询）", example = "")
    private String dimKey;

    /** 数据质量标签 dict: eval_quality_tag */
    @Schema(description = "数据质量标签，字典 eval_quality_tag：auto_verified / manual / suspect", example = "auto_verified")
    private String qualityTag;

    /** 行状态 dict: eval_row_status */
    @Schema(description = "行状态，字典 eval_row_status：ok通过 / fail失败", example = "ok")
    private String rowStatus;
}
