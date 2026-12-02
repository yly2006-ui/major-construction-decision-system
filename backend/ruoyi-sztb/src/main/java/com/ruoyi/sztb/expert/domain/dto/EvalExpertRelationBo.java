package com.ruoyi.sztb.expert.domain.dto;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家企业关系·新增/修改入参
 *
 * <p><b>校验分组</b>：{@code Create} 时 expertId/relationType 必填；
 * {@code Update} 时仅 id 必填，其余字段做部分更新（如只改结束日期）。
 *
 * @author yly
 */
@Schema(description = "专家企业关系·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertRelationBo
{
    /** 主键（新增留空，修改必填） */
    @NotNull(message = "关系ID不能为空", groups = ValidateGroups.Update.class)
    @Schema(description = "主键，新增留空、修改必填", example = "1")
    private Long id;

    /** 专家ID */
    @NotNull(message = "专家ID不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 关联企业ID（0=企业未入库） */
    @Schema(description = "关联企业ID，0 表示企业未入库（此时必须填 entNameText）", example = "0")
    private Long entId;

    /** 企业名称文本（未入库企业） */
    @Size(max = 200, message = "企业名称文本最长200个字符")
    @Schema(description = "企业名称文本，entId=0 时必填；COI 比对按名称与曾用名精确匹配（非模糊查询）", example = "某某科技有限公司")
    private String entNameText;

    /** 关系类型 dict: eval_expert_ent_rel */
    @NotBlank(message = "relationType不能为空", groups = ValidateGroups.Create.class)
    @Size(max = 24, message = "关系类型最长24个字符")
    @Schema(description = "关系类型，字典 eval_expert_ent_rel：employment任职 / parttime兼职 / shareholding持股 / cooperation合作", example = "employment")
    private String relationType;

    /** 起始日期 */
    @Schema(description = "起始日期", example = "2020-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date beginDate;

    /** 结束日期（空=至今） */
    @Schema(description = "结束日期，为空表示至今", example = "2024-12-31")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date endDate;
}
