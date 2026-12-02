package com.ruoyi.sztb.snapshot.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 年度数据快照（只读，冻结后不可改）·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "年度数据快照（只读，冻结后不可改）·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalSnapshotVo
{
    @Schema(description = "快照ID")
    private Long snapshotId;

    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "批次名称（A 线 eval_batch，仅展示用，由 Service 批量补名）", example = "2026-2027 学年·年度评审批次")
    private String batchName;

    @Schema(description = "学年ID")
    private Long yearId;

    @Schema(description = "学年名称（A 线 eval_school_year，仅展示用，由 Service 批量补名）", example = "2026-2027 学年")
    private String yearName;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "专业名称（A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "提报册ID")
    private Long submissionId;

    @Schema(description = "快照版本号，如 v20261130（快照定格日）")
    private String snapshotVersion;

    @Schema(description = "定格时册子的内容版本号")
    private Integer contentVersion;

    @Schema(description = "定格时间")
    private Date frozenAt;

    @Schema(description = "规则分档位（由 Service 按 snapshot_id 从 eval_rule_score 补值；"
            + "eval_snapshot.rule_level 表内恒为空，详见实体说明）", example = "3.60")
    private BigDecimal ruleLevel;

    @Schema(description = "对 payload_json 整包做的 SHA-256（证据链防篡改）")
    private String payloadHash;

    @Schema(description = "定格载荷整包 JSON（册子+评分摘要+佐证清单+参数版本）")
    private String payloadJson;
}
