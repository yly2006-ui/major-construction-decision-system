package com.ruoyi.sztb.imp.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 口径异议发起参数（模块 03 / T03-5、BR-DQ-05）
 *
 * 发起人（applyUserId）与发起时间由服务端取当前登录用户与当前时刻，
 * **不接受前端传入** —— 留痕字段让别人代填，留痕就失去意义。
 * 核复相关字段（replyStatus / replyContent / replyUserId / replyTime）由核复接口落地。
 * 排除审计字段：createBy / createTime / updateBy / updateTime / remark（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@Schema(description = "口径异议发起参数")
public class DqObjectionCreate
{
    /** 批次ID */
    @NotNull(message = "评审批次不能为空")
    @Schema(description = "评审批次ID（eval_batch.batch_id）", example = "1")
    private Long batchId;

    /** 专业ID */
    @NotNull(message = "发起专业不能为空")
    @Schema(description = "发起异议的专业ID（org_major.major_id）", example = "1")
    private Long majorId;

    /** 册子ID */
    @Schema(description = "提报册ID（eval_submission.submission_id）；可空，填了必须存在且属于本专业", example = "1")
    private Long submissionId;

    /** 异议指标编码 */
    @Size(max = 48, message = "指标编码长度不能超过 48 个字符")
    @Schema(description = "异议指标编码（dim_indicator.indicator_code）；填了就必须在指标字典中存在", example = "enroll.completeRate")
    private String indicatorCode;

    /** 异议内容 */
    @NotBlank(message = "异议内容不能为空")
    @Size(max = 1000, message = "异议内容长度不能超过 1000 个字符")
    @Schema(description = "异议内容（专业自述争议点与依据）", example = "我专业 2025 年对口就业率应为 92%，导入值为 82%，差异来自统计口径未含升学")
    private String content;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id，bizType=objection）；允许不传", example = "10001")
    private Long fileId;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注，落 dq_objection.remark")
    private String remark;
}
