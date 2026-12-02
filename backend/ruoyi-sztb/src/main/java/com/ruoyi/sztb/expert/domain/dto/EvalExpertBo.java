package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家档案·新增/修改入参
 *
 * <p><b>校验分组</b>：{@code Create} 时 expertName/expertType 必填；
 * {@code Update} 时仅 expertId 必填，其余字段做部分更新（如只改职称）。
 *
 * @author yly
 */
@Schema(description = "专家档案·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertBo
{
    /** 专家ID（新增留空，修改必填） */
    @NotNull(message = "专家ID不能为空", groups = ValidateGroups.Update.class)
    @Schema(description = "专家ID，新增留空、修改必填", example = "1")
    private Long expertId;

    /** 专家编码，如 EXP-001 */
    @Size(max = 32, message = "专家编码最长32个字符")
    @Schema(description = "专家编码，新增时留空则自动生成", example = "EXP-001")
    private String expertCode;

    /** 姓名 */
    @NotBlank(message = "expertName不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 50, message = "姓名最长50个字符")
    @Schema(description = "姓名", example = "张三")
    private String expertName;

    /** 所在单位/学校 */
    @Size(max = 150, message = "所在单位/学校最长150个字符")
    @Schema(description = "所在单位/学校", example = "某某大学")
    private String orgName;

    /** 专家类型 dict: eval_expert_type（academic校内学术 industry产业 peer兄弟院校） */
    @NotBlank(message = "expertType不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 24, message = "专家类型最长24个字符")
    @Schema(description = "专家类型，字典 eval_expert_type：academic校内学术 / industry产业 / peer兄弟院校", example = "industry")
    private String expertType;

    /** 职称 */
    @Size(max = 50, message = "职称最长50个字符")
    @Schema(description = "职称", example = "教授")
    private String titleName;

    /** 专业领域 */
    @Size(max = 200, message = "专业领域最长200个字符")
    @Schema(description = "专业领域", example = "计算机科学与技术")
    private String specialty;

    /** 联系电话 */
    @Size(max = 32, message = "联系电话最长32个字符")
    @Schema(description = "联系电话", example = "13800000000")
    private String phone;

    /** 邮箱 */
    @Size(max = 100, message = "邮箱最长100个字符")
    @Schema(description = "邮箱", example = "zhangsan@example.com")
    private String email;

    /** 来源 dict: eval_data_source（manual人工填报 import导入 auto系统直取） */
    @Size(max = 20, message = "来源最长20个字符")
    @Schema(description = "来源，字典 eval_data_source，默认 manual", example = "manual")
    private String sourceType;

    /** 状态 dict: eval_expert_status（active启用 inactive停用 blacklist黑名单） */
    @Size(max = 20, message = "状态最长20个字符")
    @Schema(description = "状态，字典 eval_expert_status：active启用 / inactive停用 / blacklist黑名单", example = "active")
    private String expertStatus;
}
