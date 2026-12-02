package com.ruoyi.sztb.snapshot.domain.dto;

import java.util.Date;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 双闸门审核留痕·批量提交入参
 *
 * <p>与单条 {@link WfVerdictAuditBo} 的分工：闸门类型、审核结论、意见、形式审查 JSON、时限
 * 这些是<b>整批共享</b>的——院长一次批一批本院册子，结论与意见本就相同——逐条变的只有审定记录 ID，
 * 所以这里收成 {@code verdictIds}，不复用单条 BO。
 *
 * <p><b>批量不支持调整最终类别</b>：教务处审定改判必须逐条填理由（理由无法在一批里共享），
 * 批量一律按系统建议通过；要改判走单条接口 {@code POST /sztb/verdict/gate/audit}。
 *
 * @author ocy
 */
@Schema(description = "双闸门审核留痕·批量提交入参")
@Getter
@Setter
@NoArgsConstructor
public class WfVerdictAuditBatchBo
{
    /** 单批上限：既防一次提交把待办全打穿，也防逐单事务攒成超长请求 */
    public static final int MAX_BATCH_SIZE = 50;

    @Schema(description = "审定记录ID列表（逐条提交，服务端按 ID 去重后保序处理）")
    @NotEmpty(message = "审定记录ID列表不能为空")
    @Size(max = MAX_BATCH_SIZE, message = "单批最多 50 条")
    private List<Long> verdictIds;

    @NotBlank(message = "gateType不能为空")
    @Size(max = 24, message = "闸门 dict: eval_gate_type（college 学院初审 / college_cross 兄弟学院交叉审核 / office 教务处审定）最长24个字符")
    @Schema(description = "闸门 dict: eval_gate_type（college 学院初审 / college_cross 兄弟学院交叉审核 / office 教务处审定）")
    private String gateType;

    @NotBlank(message = "auditResult不能为空")
    @Size(max = 20, message = "结果 dict: eval_audit_result（pass 通过 / reject 退回）最长20个字符")
    @Schema(description = "结果 dict: eval_audit_result（pass 通过 / reject 退回），整批同一结论")
    private String auditResult;

    @Size(max = 1000, message = "退回/审核意见（退回必填）最长1000个字符")
    @Schema(description = "退回/审核意见（退回必填），整批共用一条")
    private String reason;

    @Schema(description = "形式审查勾选项 JSON（学院初审用）。批量不接受 finalCategory 调整，带了直接报错")
    private String formalCheckJson;

    @Size(max = 150, message = "审核人所属（交叉审核时记录兄弟学院）最长150个字符")
    @Schema(description = "审核人所属（交叉审核时记录兄弟学院）")
    private String auditorDept;

    @Schema(description = "时限（学院 15 / 教务处 10 工作日，D1）")
    private Date slaDueAt;
}
