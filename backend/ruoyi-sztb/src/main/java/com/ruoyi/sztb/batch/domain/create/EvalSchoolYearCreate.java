package com.ruoyi.sztb.batch.domain.create;

import lombok.Data;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 学年新增参数
 *
 * 主键 year_id 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * is_current 不在本参数中 —— 主时钟只能通过 setCurrent 接口切换（BR-ACAD-01）。
 *
 * @author ocy
 */
@Data
@Schema(description = "学年新增参数")
public class EvalSchoolYearCreate {

    /** 学年号，如 2026-2027 */
    @NotBlank(message = "学年号不能为空")
    @Size(max = 16, message = "学年号长度不能超过 16 个字符")
    @Pattern(regexp = "^\\d{4}-\\d{4}$", message = "学年号格式应为 YYYY-YYYY，如 2026-2027")
    @Schema(description = "学年号（uk_year_code 唯一），格式 YYYY-YYYY", example = "2026-2027")
    private String yearCode;

    /** 学年显示名，如 2026-2027 学年 */
    @NotBlank(message = "学年显示名不能为空")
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
    @Schema(description = "学年状态，字典 eval_year_status：plan规划 / running进行 / closed已归档；不传默认 plan", example = "running")
    private String yearStatus;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
