package com.ruoyi.sztb.org.domain.create;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 锚点评级量表新增参数
 *
 * 版本化数据（T01-7 / BR-DICT-05）：新增档位 = 新增一行，不改旧行。
 * 主键 scale_id 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 *
 * @author ocy
 */
@Data
@Schema(description = "锚点评级量表新增参数")
public class DimAnchorScaleCreate {

    @NotBlank(message = "量表版本号不能为空")
    @Size(max = 24, message = "量表版本号长度不能超过 24 个字符")
    @Schema(description = "量表版本号，如 AS-1.0（版本化，历史评分引旧版本）", example = "AS-1.0")
    private String scaleVersion;

    @NotBlank(message = "维度不能为空")
    @Size(max = 24, message = "维度长度不能超过 24 个字符")
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    @NotNull(message = "档位不能为空")
    @Min(value = 1, message = "档位取值 1-5")
    @Max(value = 5, message = "档位取值 1-5")
    @Schema(description = "档位 1-5", example = "5")
    private Integer anchorLevel;

    @NotBlank(message = "档位标签不能为空")
    @Size(max = 50, message = "档位标签长度不能超过 50 个字符")
    @Schema(description = "档位标签，如「国家级团队」", example = "国家级团队")
    private String levelLabel;

    @Size(max = 1000, message = "行为化描述长度不能超过 1000 个字符")
    @Schema(description = "行为化描述", example = "拥有国家级教学团队或国家级人才称号的教师团队")
    private String descriptor;

    @Size(max = 200, message = "数据区间提示长度不能超过 200 个字符")
    @Schema(description = "数据区间提示，如「≥2 名国家级人才」", example = "≥2 名国家级人才")
    private String rangeHint;

    @Schema(description = "生效日期", example = "2026-09-01")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private Date effectiveFrom;

    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用），不传默认 0正常", example = "0")
    private String status;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
