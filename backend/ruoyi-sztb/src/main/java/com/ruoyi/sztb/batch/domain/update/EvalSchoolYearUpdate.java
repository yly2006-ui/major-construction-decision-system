package com.ruoyi.sztb.batch.domain.update;

import lombok.Data;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 学年修改参数
 *
 * 只传需要变更的字段，未传字段保持原值。
 * year_code 与 is_current 不可通过本参数改动：前者是唯一键（改则失去历史可追溯性），
 * 后者走 setCurrent 接口（BR-ACAD-01）。
 *
 * @author ocy
 */
@Data
@Schema(description = "学年修改参数")
public class EvalSchoolYearUpdate {

    /** 学年ID */
    @NotNull(message = "学年ID不能为空")
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 学年显示名，如 2026-2027 学年 */
    @Size(max = 50, message = "学年显示名长度不能超过 50 个字符")
    @Schema(description = "学年显示名，如 2026-2027 学年", example = "2026-2027 学年")
    private String yearName;

    /** 学年开始日期（9月1日） */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "学年开始日期（9月1日）", example = "2026-09-01")
    private Date startDate;

    /** 学年结束日期（次年8月31日） */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "学年结束日期（次年8月31日）", example = "2027-08-31")
    private Date endDate;

    /** 学年状态 dict: eval_year_status（plan规划 running进行 closed已归档） */
    @Size(max = 20, message = "学年状态长度不能超过 20 个字符")
    @Schema(description = "学年状态，字典 eval_year_status：plan规划 / running进行 / closed已归档", example = "closed")
    private String yearStatus;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
