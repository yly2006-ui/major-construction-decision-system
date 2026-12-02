package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专业年度提报册子查询参数（模块 04 / T04-1）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 * batchId 与 yearId 都过滤是刻意的——批次本身带学年，但台账页允许「按学年跨批次」看，
 * 两个条件并存时取交集，由服务层原样下发到 Wrapper。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "提报册子查询参数")
public class SubmissionQuery
{
    /** 学年ID */
    @Schema(description = "学年ID（BR-ACAD-01 强制携带）", example = "1")
    private Long yearId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学院ID（学院台账口径，冗余列） */
    @Schema(description = "学院ID（冗余列，学院台账过滤与行级权限用）", example = "1")
    private Long collegeId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 册子状态 dict: eval_submission_status */
    @Schema(description = "册子状态，字典 eval_submission_status：draft草稿 / submitted已提交 / "
            + "college_audit学院审核中 / rejected已驳回 / locked已锁定 / snapshot已快照", example = "draft")
    private String status;

    /** 超填报基准线标记（1是） */
    @Schema(description = "超填报基准线派帮扶工单标记（1是，BR-FILL-08）", example = "1")
    private String helpFlag;

    /** 业务编码（模糊查询） */
    @Schema(description = "业务编码（模糊查询），如 FILL-CS-001-2026", example = "FILL-CS")
    private String submissionCode;
}
