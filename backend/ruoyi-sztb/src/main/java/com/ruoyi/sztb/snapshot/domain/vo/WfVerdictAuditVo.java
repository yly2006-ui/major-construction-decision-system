package com.ruoyi.sztb.snapshot.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 双闸门审核留痕·列表行数据（本表不继承 BaseEntity）
 *
 * @author yly
 */
@Schema(description = "双闸门审核留痕·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class WfVerdictAuditVo
{
    @Schema(description = "留痕ID")
    private Long id;

    @Schema(description = "审定记录ID（eval_verdict.verdict_id）")
    private Long verdictId;

    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "批次名称（A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "专业名称（A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "闸门 dict: eval_gate_type（college 学院初审 / college_cross 兄弟学院交叉审核 / office 教务处审定）")
    private String gateType;

    @Schema(description = "审核人用户ID")
    private Long auditorUserId;

    @Schema(description = "审核人姓名（关联 sys_user.nick_name，仅展示用，由 Service 批量补名）", example = "王五")
    private String auditorName;

    @Schema(description = "审核人所属（交叉审核时记录兄弟学院）")
    private String auditorDept;

    @Schema(description = "结果 dict: eval_audit_result（pass 通过 / reject 退回）")
    private String auditResult;

    @Schema(description = "退回/审核意见（退回必填）")
    private String reason;

    @Schema(description = "形式审查勾选项 JSON（交叉审核只审程序合规与数据真实性）")
    private String formalCheckJson;

    @Schema(description = "时限（学院 15 / 教务处 10 工作日，D1）")
    private Date slaDueAt;

    @Schema(description = "审核时间")
    private Date auditTime;

    @Schema(description = "第几轮（多次往返有记录）")
    private Integer roundNo;

    @Schema(description = "创建者（存登录名）")
    private String createBy;

    @Schema(description = "创建时间")
    private Date createTime;
}
