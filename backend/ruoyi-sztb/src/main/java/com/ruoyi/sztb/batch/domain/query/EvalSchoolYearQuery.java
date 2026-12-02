package com.ruoyi.sztb.batch.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学年查询参数
 *
 * 只放过滤字段，分页参数由 PageQuery 单独传入。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学年查询参数")
public class EvalSchoolYearQuery {

    /** 学年号，如 2026-2027 */
    @Schema(description = "学年号，如 2026-2027", example = "2026-2027")
    private String yearCode;

    /** 学年显示名 */
    @Schema(description = "学年显示名（模糊查询）", example = "2026-2027 学年")
    private String yearName;

    /** 学年状态 dict: eval_year_status */
    @Schema(description = "学年状态，字典 eval_year_status：plan规划 / running进行 / closed已归档", example = "running")
    private String yearStatus;

    /** 是否当前学年（1是 0否） */
    @Schema(description = "是否当前学年（1是 0否）", example = "1")
    private String isCurrent;
}
