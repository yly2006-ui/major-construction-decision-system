package com.ruoyi.sztb.batch.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学年对象 eval_school_year（模块 02 / T02-1、BR-ACAD-01）
 *
 * 全系统唯一的时间轴。顶部学年切换器影响所有数据页，所有业务对象强制带 year_id。
 *
 * 约束：
 * 1. year_code（学年号，如 2026-2027）全局唯一（uk_year_code）；
 * 2. is_current 全局唯一一个为 1 —— 库里只有普通索引 idx_year_current，**无唯一约束**，
 *    唯一性由 EvalSchoolYearServiceImpl#setCurrent 在同一事务内先清零再置一来保证；
 * 3. year_status 字典 eval_year_status（plan规划 running进行 closed已归档），
 *    已归档（closed）的学年不可再设为当前学年；
 * 4. 学年档案永久保留（BR-ACAD-08），**无 del_flag 列，不提供删除**。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学年主时钟")
@TableName("eval_school_year")
public class EvalSchoolYear extends BaseEntity
{
    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    @TableId(value = "year_id", type = IdType.AUTO)
    private Long yearId;

    /** 学年号，如 2026-2027 */
    @Schema(description = "学年号（uk_year_code 唯一），如 2026-2027", example = "2026-2027")
    private String yearCode;

    /** 学年显示名，如 2026-2027 学年 */
    @Schema(description = "学年显示名，如 2026-2027 学年", example = "2026-2027 学年")
    private String yearName;

    /** 学年开始日期（9月1日） */
    @Schema(description = "学年开始日期（9月1日）", example = "2026-09-01")
    private Date startDate;

    /** 学年结束日期（次年8月31日） */
    @Schema(description = "学年结束日期（次年8月31日）", example = "2027-08-31")
    private Date endDate;

    /** 是否当前学年（1是 0否），全局唯一一个为1 */
    @Schema(description = "是否当前学年（1是 0否），全局唯一一个为1；由 setCurrent 接口维护，不通过新增/修改改动", example = "1")
    private String isCurrent;

    /** 学年状态 dict: eval_year_status（plan规划 running进行 closed已归档） */
    @Schema(description = "学年状态，字典 eval_year_status：plan规划 / running进行 / closed已归档", example = "running")
    private String yearStatus;
}
