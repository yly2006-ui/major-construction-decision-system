package com.ruoyi.sztb.org.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 专业档案新增参数
 *
 * 主键 major_id 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * 跨表校验（学院是否存在、字典是否命中）在 service 层完成，此处只拦截必填与长度。
 *
 * @author ocy
 */
@Data
@Schema(description = "专业档案新增参数")
public class OrgMajorCreate {

    /** 国家专业目录编码，如 080901 */
    @NotBlank(message = "专业编码不能为空")
    @Size(max = 32, message = "专业编码长度不能超过 32 个字符")
    @Schema(description = "国家专业目录编码（uk_major_code 唯一），如 080901", example = "080901")
    private String majorCode;

    /** 专业名称 */
    @NotBlank(message = "专业名称不能为空")
    @Size(max = 100, message = "专业名称长度不能超过 100 个字符")
    @Schema(description = "专业名称", example = "计算机科学与技术")
    private String majorName;

    /** 所属学院 org_college.college_id */
    @NotNull(message = "所属学院不能为空")
    @Schema(description = "所属学院ID（org_college.college_id）", example = "1")
    private Long collegeId;

    /** 学制（年），本科 4 */
    @Schema(description = "学制（年），本科 4", example = "4")
    private Integer schoolingYear;

    /** 设立年份 */
    @Schema(description = "设立年份", example = "2006")
    private Integer setupYear;

    /** 专业状态 dict: eval_major_status（active在招 paused暂停 revoked撤销） */
    @Size(max = 20, message = "专业状态长度不能超过 20 个字符")
    @Schema(description = "专业状态，字典 eval_major_status：active在招 / paused暂停 / revoked撤销", example = "active")
    private String majorStatus;

    /** 是否参与本学年评审（1是 0否） */
    @Size(max = 1, message = "参评标记长度不能超过 1 个字符")
    @Schema(description = "是否参与本学年评审（1是 0否），暂停招生专业可建档不参评", example = "1")
    private String evalFlag;

    /** 授予学位 dict: eval_degree_type */
    @Size(max = 20, message = "学位类型长度不能超过 20 个字符")
    @Schema(description = "授予学位，字典 eval_degree_type", example = "engineering")
    private String degreeType;

    /** 是否新设专业（1是） */
    @Size(max = 1, message = "新设标记长度不能超过 1 个字符")
    @Schema(description = "是否新设专业（1是），分层抽评风险分输入", example = "0")
    private String isNewFlag;

    /** 排序号 */
    @Schema(description = "排序号", example = "1")
    private Integer sortNo;

    /** 状态（0正常 1停用） */
    @Pattern(regexp = "^[01]$", message = "状态仅允许：0正常、1停用")
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
