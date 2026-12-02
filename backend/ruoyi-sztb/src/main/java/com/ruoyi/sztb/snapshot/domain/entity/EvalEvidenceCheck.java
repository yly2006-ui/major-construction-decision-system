package com.ruoyi.sztb.snapshot.domain.entity;

import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 佐证抽验 eval_evidence_check（模块 06）
 *
 * 审定环节每专业抽 2 份佐证由两名教务人员<b>独立</b>核验，结论一致才通过；
 * 同专业不合格率>50% 触发全量复核（need_full_check=1）。
 *
 * <p><b>本类当前无任何调用方</b>：抽验规则尚未启用。
 * 实体与 {@code EvalEvidenceCheckMapper} 刻意保留，将来启用时补 Service / Controller 即可，
 * 表结构无需改动。「字段齐全但没有 Service」是有意为之，不是功能漏做。
 *
 * @author yly
 */
@Schema(description = "佐证抽验记录")
@TableName("eval_evidence_check")
@Getter
@Setter
@NoArgsConstructor
public class EvalEvidenceCheck extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 抽验ID */
    @Schema(description = "抽验ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 抽验佐证附件ID */
    @Schema(description = "抽验佐证附件ID（biz_file.file_id）", example = "1")
    private Long fileId;

    /** 抽验序号 */
    @Schema(description = "抽验序号（每专业抽 2 份）", example = "1")
    private Integer sampleNo;

    /** 核验人1 */
    @Schema(description = "核验人1用户ID（教务人员）", example = "201")
    private Long checker1UserId;

    /** 核验人1结论 */
    @Schema(description = "核验人1结论 dict: eval_audit_result（pass/reject）", example = "pass")
    private String checker1Result;

    /** 核验人1时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "核验人1核验时间")
    private Date checker1Time;

    /** 核验人2 */
    @Schema(description = "核验人2用户ID（独立核验）", example = "202")
    private Long checker2UserId;

    /** 核验人2结论 */
    @Schema(description = "核验人2结论 dict: eval_audit_result（pass/reject）", example = "pass")
    private String checker2Result;

    /** 核验人2时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "核验人2核验时间")
    private Date checker2Time;

    /** 最终结论 */
    @Schema(description = "最终结论（两人一致即定；不一致需第三方裁定后更新）", example = "pass")
    private String finalResult;

    /** 是否触发全量复核 */
    @Schema(description = "是否触发全量复核（同专业不合格率>50%）", example = "0")
    private String needFullCheck;
}
