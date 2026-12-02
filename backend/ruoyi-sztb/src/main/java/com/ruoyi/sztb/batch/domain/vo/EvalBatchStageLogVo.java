package com.ruoyi.sztb.batch.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次阶段迁移留痕视图对象
 *
 * 本表无审计字段，故这里也没有 createBy/createTime 等；operatorUserId 是本表自己的操作人列。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次阶段迁移留痕视图对象")
public class EvalBatchStageLogVo {

    /** 日志ID */
    @Schema(description = "日志ID", example = "1")
    private Long logId;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 原阶段 dict: eval_batch_stage */
    @Schema(description = "原阶段，字典 eval_batch_stage；批次首个阶段可为空", example = "prepare")
    private String fromStage;

    /** 新阶段 dict: eval_batch_stage */
    @Schema(description = "新阶段，字典 eval_batch_stage", example = "filling")
    private String toStage;

    /** 是否顺向迁移（1顺向 0逆向） */
    @Schema(description = "是否顺向迁移（1顺向 0逆向）", example = "1")
    private String forwardFlag;

    /** 逆向迁移二级审批人 */
    @Schema(description = "逆向迁移二级审批人用户ID（BR-ACAD-04，逆向时非空）", example = "1")
    private Long secondApproveBy;

    /** 操作人 */
    @Schema(description = "操作人用户ID", example = "1")
    private Long operatorUserId;

    /** 操作时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "操作时间", example = "2026-09-01 09:00:00")
    private Date operateTime;

    /** 迁移理由 */
    @Schema(description = "迁移理由；逆向迁移必填（BR-ACAD-04）", example = "填报数据大面积缺失，回退补充")
    private String reason;
}
