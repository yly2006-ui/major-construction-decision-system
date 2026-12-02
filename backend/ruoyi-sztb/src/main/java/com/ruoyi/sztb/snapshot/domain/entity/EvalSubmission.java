package com.ruoyi.sztb.snapshot.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 提报册（A 线表 eval_submission）—— B 线只读映射
 *
 * ⚠️ 边界约定：本表属 A 线，B 线一律只读；<b>唯一例外</b>是
 * {@code snapshot_id} 字段——冻结快照时由模块 06 回填（两阶段写入的第二次写入），
 * 除此之外不允许任何写操作。表结构仅映射 B 线需要的字段。
 *
 * @author yly
 */
@Schema(description = "提报册（A 线表，B 线只读）")
@TableName("eval_submission")
@Getter
@Setter
@NoArgsConstructor
public class EvalSubmission
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    @TableId(value = "submission_id", type = IdType.AUTO)
    private Long submissionId;

    /** 业务编码 */
    @Schema(description = "业务编码，如 FILL-CS-001-2026", example = "FILL-CS-001-2026")
    private String submissionCode;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 学院ID（冗余） */
    @Schema(description = "学院ID", example = "1")
    private Long collegeId;

    /** 册子状态 */
    @Schema(description = "状态 dict: eval_submission_status（snapshot=已快照）", example = "snapshot")
    private String status;

    /** 内容版本号 */
    @Schema(description = "内容版本号（每次提交+1）", example = "2")
    private Integer contentVersion;

    /** 定格后指向的快照ID */
    @Schema(description = "快照ID（冻结后由模块 06 回填）", example = "1")
    private Long snapshotId;
}
