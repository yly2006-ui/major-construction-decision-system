package com.ruoyi.sztb.snapshot.domain.entity;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 双闸门审核留痕 wf_verdict_audit（模块 06）
 *
 * 闸门顺序：college 学院初审 → office 教务处审定。
 * {@code college_cross}（兄弟学院交叉审核）当前不触发——
 * {@code submitGateAudit} 只接受 college / office 两种闸门，
 * 对应的字典值与状态值已预留，将来启用交叉审核时再补。
 *
 * 本表只有 create_by/create_time，不继承 BaseEntity。
 *
 * @author yly
 */
@Schema(description = "双闸门审核留痕")
@TableName("wf_verdict_audit")
@Getter
@Setter
@NoArgsConstructor
public class WfVerdictAudit
{
    /** 主键 */
    @Schema(description = "留痕ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 审定记录ID */
    @Schema(description = "审定记录ID（eval_verdict.verdict_id）", example = "1")
    private Long verdictId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 闸门类型 */
    @Schema(description = "闸门 dict: eval_gate_type（college 学院初审 / college_cross 兄弟学院交叉审核 / office 教务处审定）",
            example = "college")
    private String gateType;

    /** 审核人 */
    @Schema(description = "审核人用户ID", example = "202")
    private Long auditorUserId;

    /** 审核人所属 */
    @Schema(description = "审核人所属（交叉审核时记录兄弟学院）", example = "经济与管理学院")
    private String auditorDept;

    /** 审核结果 */
    @Schema(description = "结果 dict: eval_audit_result（pass 通过 / reject 退回）", example = "pass")
    private String auditResult;

    /** 审核意见 */
    @Schema(description = "退回/审核意见（退回必填）")
    private String reason;

    /** 形式审查勾选项 */
    @Schema(description = "形式审查勾选项 JSON（交叉审核只审程序合规与数据真实性）")
    private String formalCheckJson;

    /** SLA 到期时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "时限（学院 15 / 教务处 10 工作日，D1）")
    private Date slaDueAt;

    /** 审核时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "审核时间")
    private Date auditTime;

    /** 第几轮 */
    @Schema(description = "第几轮（多次往返有记录）", example = "1")
    private Integer roundNo;

    /** 创建者 */
    @Schema(description = "创建者（存登录名）")
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "创建时间")
    private Date createTime;
}
