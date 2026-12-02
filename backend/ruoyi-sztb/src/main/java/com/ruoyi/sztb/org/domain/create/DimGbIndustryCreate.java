package com.ruoyi.sztb.org.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 国标行业分类新增参数
 *
 * 主键 gb_id 自增，不由前端传入；本表无 create_by/update_* 等审计字段，
 * 只有 create_time 由 SztbMetaObjectHandler 自动填充，故本参数不含。
 * 跨表校验（层级是否命中字典 eval_gb_level、父级是否存在、行业代码是否重复）在 service 层完成，
 * 此处只拦截必填与长度。
 *
 * @author ocy
 */
@Data
@Schema(description = "国标行业分类新增参数")
public class DimGbIndustryCreate {

    /** GB/T 4754 行业代码，如 C3962 */
    @NotBlank(message = "行业代码不能为空")
    @Size(max = 16, message = "行业代码长度不能超过 16 个字符")
    @Schema(description = "GB/T 4754 行业代码（uk_gb_code 唯一），如 C3962", example = "C3962")
    private String gbCode;

    /** 行业名称 */
    @NotBlank(message = "行业名称不能为空")
    @Size(max = 100, message = "行业名称长度不能超过 100 个字符")
    @Schema(description = "行业名称", example = "计算机、通信和其他电子设备制造业")
    private String gbName;

    /** 层级 dict: eval_gb_level（section门类 division大类） */
    @NotBlank(message = "层级不能为空")
    @Size(max = 12, message = "层级长度不能超过 12 个字符")
    @Schema(description = "层级，字典 eval_gb_level：section门类 / division大类", example = "division")
    private String gbLevel;

    /** 父级ID（大类挂门类） */
    @Schema(description = "父级ID（大类挂门类）", example = "1")
    private Long parentId;

    /** 状态（0正常 1停用） */
    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
