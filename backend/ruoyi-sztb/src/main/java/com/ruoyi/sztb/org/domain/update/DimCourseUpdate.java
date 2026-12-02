package com.ruoyi.sztb.org.domain.update;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 课程主数据更新参数
 *
 * 只传需要变更的字段，未传字段保持原值；courseCode 不可变更（传了必须与原值一致）；
 * delFlag 不在本参数中，不通过接口改动。审计字段由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@Schema(description = "课程主数据更新参数")
public class DimCourseUpdate {

    @NotNull(message = "课程ID不能为空")
    @Schema(description = "课程ID", example = "1")
    private Long courseId;

    @Size(max = 32, message = "课程编码长度不能超过 32 个字符")
    @Schema(description = "课程编码，不可修改，传了必须与原值一致", example = "CO-001")
    private String courseCode;

    @Size(max = 150, message = "课程名称长度不能超过 150 个字符")
    @Schema(description = "课程名称", example = "数据结构")
    private String courseName;

    @Schema(description = "所属专业ID（org_major.major_id；0=校级公共课）", example = "1")
    private Long majorId;

    @Size(max = 20, message = "课程类型长度不能超过 20 个字符")
    @Schema(description = "课程类型，字典 eval_course_type：通识/学科基础/专业核心/实践", example = "core")
    private String courseType;

    @Schema(description = "学分（decimal(4,1)，取值 0.5~20）", example = "3.5")
    private BigDecimal credit;

    @Size(max = 20, message = "课程级别长度不能超过 20 个字符")
    @Schema(description = "课程级别，字典 eval_course_level：国家级一流/省级一流/校级", example = "provincial")
    private String courseLevel;

    @Size(max = 20, message = "来源长度不能超过 20 个字符")
    @Schema(description = "来源，字典 eval_data_source：import导入 / manual人工", example = "import")
    private String sourceType;

    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
