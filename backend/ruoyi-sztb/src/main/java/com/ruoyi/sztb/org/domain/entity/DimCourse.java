package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 课程主数据对象 dim_course（模块 01 / T01-1）
 *
 * 三维映射（岗位→能力点→课程）的第三级，填报时从本库选课。
 *
 * 约束：
 * 1. uk_course_major_code(major_id, course_code) 唯一；major_id=0 表示校级公共课；
 * 2. course_code 建议导入模板强制带编码（''=导入时未带编码，避免唯一键失效）；
 * 3. credit 学分保留 1 位小数（decimal(4,1)）；
 * 4. 三个字典字段：course_type（eval_course_type）、course_level（eval_course_level）、
 *    source_type（eval_data_source）；删除为逻辑删除（del_flag=2）。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "课程主数据（三维映射的第三级）")
@TableName("dim_course")
public class DimCourse extends BaseEntity
{
    /** 课程ID */
    @Schema(description = "课程ID", example = "1")
    @TableId(value = "course_id", type = IdType.AUTO)
    private Long courseId;

    /** 课程编码（''=导入时未带编码） */
    @Schema(description = "课程编码（''=导入时未带编码，导入模板建议强制带编码）", example = "CO-001")
    private String courseCode;

    /** 课程名称 */
    @Schema(description = "课程名称", example = "数据结构")
    private String courseName;

    /** 所属专业（0=校级公共课） */
    @Schema(description = "所属专业ID（org_major.major_id；0=校级公共课）", example = "1")
    private Long majorId;

    /** 课程类型 dict: eval_course_type（通识/学科基础/专业核心/实践） */
    @Schema(description = "课程类型，字典 eval_course_type：通识/学科基础/专业核心/实践", example = "core")
    private String courseType;

    /** 学分 */
    @Schema(description = "学分（decimal(4,1)）", example = "3.5")
    private BigDecimal credit;

    /** 课程级别 dict: eval_course_level（国家级一流/省级一流/校级） */
    @Schema(description = "课程级别，字典 eval_course_level：国家级一流/省级一流/校级", example = "provincial")
    private String courseLevel;

    /** 来源 dict: eval_data_source（import导入 manual人工） */
    @Schema(description = "来源，字典 eval_data_source：import导入 / manual人工", example = "import")
    private String sourceType;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
