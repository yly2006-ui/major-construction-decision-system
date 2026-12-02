package com.ruoyi.sztb.org.domain.update;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 产业链新增申请单更新参数（仅 pending 待审状态可修改）
 *
 * 只传需要变更的字段，未传字段保持原值；审批相关字段（applyStatus/auditUserId/auditTime/auditReason/createdChainId）
 * 不可通过本接口改动，故不在本参数中。排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业链新增申请单更新参数")
public class DimChainApplyUpdate
{
    /** 申请ID */
    @NotNull(message = "申请单ID不能为空")
    @Schema(description = "申请ID", example = "1")
    private Long applyId;

    /** 申请链名 */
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
    @Schema(description = "发起专业ID（org_major.major_id，产业图挂接时发起）", example = "1")
    private Long applyMajorId;

    /** 发起人 */
    @Schema(description = "发起人用户ID（sys_user.user_id）", example = "2")
    private Long applyUserId;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @Schema(description = "备注")
    private String remark;
}
