package com.ruoyi.sztb.org.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 产业链新增申请单新增参数
 *
 * 主键 apply_id 自增，不由前端传入；审批相关字段（applyStatus/auditUserId/auditTime/auditReason/createdChainId）
 * 由审批接口落地，不在本参数中。排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业链新增申请单新增参数")
public class DimChainApplyCreate
{
    /** 申请链名 */
    @NotBlank(message = "申请链名不能为空")
    @Size(max = 100, message = "申请链名长度不能超过 100 个字符")
    @Schema(description = "申请链名", example = "海洋装备产业链")
    private String chainName;

    /** 拟挂行业分类ID */
    @Schema(description = "拟挂行业分类ID（dim_gb_industry.gb_id）", example = "1")
    private Long gbId;

    /** 拟挂行业代码 */
    @Size(max = 16, message = "拟挂行业代码长度不能超过 16 个字符")
    @Schema(description = "拟挂行业代码", example = "C3962")
    private String gbCode;

    /** 拟建环节序列 [{link_code,link_name,link_order}] */
    @Schema(description = "拟建环节序列（json）：[{link_code,link_name,link_order}]", example = "[{\"link_code\":\"L-01\",\"link_name\":\"研发设计\",\"link_order\":1}]")
    private String linksJson;

    /** 发起专业ID（产业图挂接时发起，BR-CHAIN-03） */
    @NotNull(message = "发起专业不能为空")
    @Schema(description = "发起专业ID（org_major.major_id，产业图挂接时发起）", example = "1")
    private Long applyMajorId;

    /** 发起人 */
    @NotNull(message = "发起人不能为空")
    @Schema(description = "发起人用户ID（sys_user.user_id）", example = "2")
    private Long applyUserId;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
