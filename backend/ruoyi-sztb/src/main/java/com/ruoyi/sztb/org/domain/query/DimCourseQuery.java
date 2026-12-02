package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 课程主数据查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "课程主数据查询参数")
public class DimCourseQuery
{
    /** 课程ID */
    @Schema(description = "课程ID", example = "1")
    private Long courseId;

    /** 课程编码（模糊查询） */
    @Schema(description = "课程编码（模糊查询）", example = "CO-0")
    private String courseCode;

    /** 课程名称（模糊查询） */
    @Schema(description = "课程名称（模糊查询）", example = "数据")
    private String courseName;

    /** 所属专业（0=校级公共课） */
    @Schema(description = "所属专业ID（org_major.major_id；0=校级公共课）", example = "1")
    private Long majorId;

    /** 课程类型 dict: eval_course_type */
    @Schema(description = "课程类型，字典 eval_course_type：通识/学科基础/专业核心/实践", example = "core")
    private String courseType;

    /** 课程级别 dict: eval_course_level */
    @Schema(description = "课程级别，字典 eval_course_level：国家级一流/省级一流/校级", example = "provincial")
    private String courseLevel;

    /** 来源 dict: eval_data_source */
    @Schema(description = "来源，字典 eval_data_source：import导入 / manual人工", example = "import")
    private String sourceType;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
