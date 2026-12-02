package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业链新增申请单对象 dim_chain_apply（模块 01 / T01-3、BR-CHAIN-03）
 *
 * 专业在产业图挂接时发起新增链申请 → 教务处审批 → 通过后落地成
 * dim_industry_chain 一行（回填 created_chain_id）。
 *
 * 约束：
 * 1. apply_status 字典 eval_apply_status（pending待审 approved已入库 rejected已驳回）；
 * 2. links_json 存拟建环节序列 [{link_code,link_name,link_order}]，
 *    审批通过后同步生成 dim_chain_link 环节行；
 * 3. 驳回必须填 audit_reason（审批意见/驳回理由）。
 *
 * 删除为逻辑删除（del_flag=2，仅 pending 可删，审计留痕）。
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链新增申请单（专业提报→教务处审批）")
@TableName("dim_chain_apply")
public class DimChainApply extends BaseEntity
{
    /** 申请ID */
    @Schema(description = "申请ID", example = "1")
    @TableId(value = "apply_id", type = IdType.AUTO)
    private Long applyId;

    /** 申请链名 */
    @Schema(description = "申请链名", example = "海洋装备产业链")
    private String chainName;

    /** 拟挂行业分类ID */
    @Schema(description = "拟挂行业分类ID（dim_gb_industry.gb_id）", example = "1")
    private Long gbId;

    /** 拟挂行业代码 */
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

    /** 审批状态 dict: eval_apply_status（pending待审 approved已入库 rejected已驳回） */
    @Schema(description = "审批状态，字典 eval_apply_status：pending待审 / approved已入库 / rejected已驳回", example = "pending")
    private String applyStatus;

    /** 审批人（教务处） */
    @Schema(description = "审批人用户ID（教务处）", example = "1")
    private Long auditUserId;

    /** 审批时间 */
    @Schema(description = "审批时间", example = "2026-09-15 14:00:00")
    private Date auditTime;

    /** 审批意见/驳回理由 */
    @Schema(description = "审批意见/驳回理由（驳回必填）", example = "该链与现有 IC-001 重复，已驳回")
    private String auditReason;

    /** 审批通过后生成的 chain_id */
    @Schema(description = "审批通过后生成的产业链ID（dim_industry_chain.chain_id）", example = "9")
    private Long createdChainId;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
