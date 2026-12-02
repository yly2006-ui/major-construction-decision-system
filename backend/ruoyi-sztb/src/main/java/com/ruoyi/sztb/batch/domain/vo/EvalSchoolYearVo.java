package com.ruoyi.sztb.batch.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学年视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学年视图对象")
public class EvalSchoolYearVo {

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 学年号，如 2026-2027 */
    @Schema(description = "学年号，如 2026-2027", example = "2026-2027")
    private String yearCode;

    /** 学年显示名 */
    @Schema(description = "学年显示名", example = "2026-2027 学年")
    private String yearName;

    /** 学年开始日期（9月1日） */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "学年开始日期（9月1日）", example = "2026-09-01")
    private Date startDate;

    /** 学年结束日期（次年8月31日） */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    @Schema(description = "学年结束日期（次年8月31日）", example = "2027-08-31")
    private Date endDate;

    /** 是否当前学年（1是 0否） */
    @Schema(description = "是否当前学年（1是 0否），全局唯一一个为1", example = "1")
    private String isCurrent;

    /** 学年状态 dict: eval_year_status */
    @Schema(description = "学年状态，字典 eval_year_status：plan规划 / running进行 / closed已归档", example = "running")
    private String yearStatus;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
