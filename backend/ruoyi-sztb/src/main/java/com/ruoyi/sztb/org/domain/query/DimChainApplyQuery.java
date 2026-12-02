package com.ruoyi.sztb.org.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链新增申请单查询参数
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链新增申请单查询参数")
public class DimChainApplyQuery
{
    /** 申请ID */
    @Schema(description = "申请ID", example = "1")
    private Long applyId;

    /** 申请链名（模糊查询） */
    @Schema(description = "申请链名（模糊查询）", example = "海洋")
    private String chainName;

    /** 发起专业ID */
    @Schema(description = "发起专业ID（org_major.major_id）", example = "1")
    private Long applyMajorId;

    /** 审批状态 dict: eval_apply_status（pending待审 approved已入库 rejected已驳回） */
    @Schema(description = "审批状态，字典 eval_apply_status：pending待审 / approved已入库 / rejected已驳回", example = "pending")
    private String applyStatus;
}
