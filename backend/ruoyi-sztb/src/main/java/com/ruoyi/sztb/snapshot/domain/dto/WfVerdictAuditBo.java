package com.ruoyi.sztb.snapshot.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 双闸门审核留痕·提交入参（不含审计字段，主键可空）
 *
 * @author yly
 */
@Schema(description = "双闸门审核留痕·提交入参")
@Getter
@Setter
@NoArgsConstructor
public class WfVerdictAuditBo
{
    @Schema(description = "留痕ID")
    private Long id;

    @NotNull(message = "审定记录ID（eval_verdict.verdict_id）不能为空")
    @Schema(description = "审定记录ID（eval_verdict.verdict_id）")
    private Long verdictId;

    @Schema(description = "批次ID（服务端按 verdictId 反查后回填，调用方无需传）")
    private Long batchId;

    @Schema(description = "专业ID（服务端按 verdictId 反查后回填，调用方无需传）")
    private Long majorId;

    @NotBlank(message = "gateType不能为空")
    @Size(max = 24, message = "闸门 dict: eval_gate_type（college 学院初审 / college_cross 兄弟学院交叉审核 / office 教务处审定）最长24个字符")
    @Schema(description = "闸门 dict: eval_gate_type（college 学院初审 / college_cross 兄弟学院交叉审核 / office 教务处审定）")
    private String gateType;

    @Schema(description = "审核人用户ID")
    private Long auditorUserId;

    @Size(max = 150, message = "审核人所属（交叉审核时记录兄弟学院）最长150个字符")
    @Schema(description = "审核人所属（交叉审核时记录兄弟学院）")
    private String auditorDept;

    @NotBlank(message = "auditResult不能为空")
    @Size(max = 20, message = "结果 dict: eval_audit_result（pass 通过 / reject 退回）最长20个字符")
    @Schema(description = "结果 dict: eval_audit_result（pass 通过 / reject 退回）")
    private String auditResult;

    @Size(max = 1000, message = "退回/审核意见（退回必填）最长1000个字符")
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
}
