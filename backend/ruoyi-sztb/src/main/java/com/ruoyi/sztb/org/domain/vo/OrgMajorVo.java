package com.ruoyi.sztb.org.domain.vo;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专业档案视图对象（展示用，不含审计字段）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "专业档案视图对象")
public class OrgMajorVo
{
    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 国家专业目录编码，如 080901 */
    @Schema(description = "国家专业目录编码", example = "080901")
    private String majorCode;

    /** 专业名称 */
    @Schema(description = "专业名称", example = "计算机科学与技术")
    private String majorName;

    /** 所属学院 org_college.college_id */
    @Schema(description = "所属学院ID", example = "1")
    private Long collegeId;

    /** 学制（年），本科 4 */
    @Schema(description = "学制（年）", example = "4")
    private Integer schoolingYear;

    /** 设立年份 */
    @Schema(description = "设立年份", example = "2006")
    private Integer setupYear;

    /** 专业状态 dict: eval_major_status */
    @Schema(description = "专业状态，字典 eval_major_status：active在招 / paused暂停 / revoked撤销", example = "active")
    private String majorStatus;

    /** 是否参与本学年评审（1是 0否） */
    @Schema(description = "是否参与本学年评审（1是 0否）", example = "1")
    private String evalFlag;

    /** 授予学位 dict: eval_degree_type */
    @Schema(description = "授予学位，字典 eval_degree_type", example = "engineering")
    private String degreeType;

    /** 是否新设专业（1是） */
    @Schema(description = "是否新设专业（1是）", example = "0")
    private String isNewFlag;

    /** 排序号 */
    @Schema(description = "排序号", example = "1")
    private Integer sortNo;

    /** 招生计划数（导入指标 enroll.planCount 最新年份数据，教务处经模块 03 导入） */
    @Schema(description = "招生计划数（人），取导入指标 enroll.planCount 最新年份数据；教务处尚未导入该专业招生数据时为 null", example = "140")
    private BigDecimal enrollPlanCount;

    /** 招生计划完成率（导入指标 enroll.completeRate 最新年份数据） */
    @Schema(description = "招生计划完成率（%），取导入指标 enroll.completeRate 与招生计划数同一年份的数据；无数据时为 null", example = "98.57")
    private BigDecimal enrollCompleteRate;

    /** 招生数据年份 */
    @Schema(description = "招生数据对应年份（招生计划数/完成率的取数年份）；无数据时为 null", example = "2025")
    private Integer enrollDataYear;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
