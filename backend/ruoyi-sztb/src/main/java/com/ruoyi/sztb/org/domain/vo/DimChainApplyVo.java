package com.ruoyi.sztb.org.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链新增申请单视图对象（展示用；含创建时间，其余审计字段不外露）
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链新增申请单视图对象")
public class DimChainApplyVo
{
    /** 申请ID */
    @Schema(description = "申请ID", example = "1")
    private Long applyId;

    /** 申请链名 */
    @Schema(description = "申请链名", example = "海洋装备产业链")
    private String chainName;

    /** 拟挂行业分类ID */
    @Schema(description = "拟挂行业分类ID", example = "1")
    private Long gbId;

    /** 拟挂行业代码 */
    @Schema(description = "拟挂行业代码", example = "C3962")
    private String gbCode;

    /** 拟建环节序列 [{link_code,link_name,link_order}] */
    @Schema(description = "拟建环节序列（json）", example = "[{\"link_code\":\"L-01\",\"link_name\":\"研发设计\",\"link_order\":1}]")
    private String linksJson;

    /** 发起专业ID */
    @Schema(description = "发起专业ID", example = "1")
    private Long applyMajorId;

    /** 发起人 */
    @Schema(description = "发起人用户ID", example = "2")
    private Long applyUserId;

    /** 审批状态 dict: eval_apply_status */
    @Schema(description = "审批状态，字典 eval_apply_status：pending待审 / approved已入库 / rejected已驳回", example = "pending")
    private String applyStatus;

    /** 审批人（教务处） */
    @Schema(description = "审批人用户ID（教务处）", example = "1")
    private Long auditUserId;

    /** 审批时间 */
    @Schema(description = "审批时间", example = "2026-09-15 14:00:00")
    private Date auditTime;

    /** 审批意见/驳回理由 */
    @Schema(description = "审批意见/驳回理由", example = "该链与现有 IC-001 重复，已驳回")
    private String auditReason;

    /** 审批通过后生成的 chain_id */
    @Schema(description = "审批通过后生成的产业链ID", example = "9")
    private Long createdChainId;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;

    /** 创建时间（继承自 BaseEntity 的审计字段，列表页展示用） */
    @Schema(description = "创建时间", example = "2026-10-12 14:52:26")
    private Date createTime;
}
