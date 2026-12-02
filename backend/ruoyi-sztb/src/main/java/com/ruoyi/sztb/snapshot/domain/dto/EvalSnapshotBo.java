package com.ruoyi.sztb.snapshot.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 年度数据快照·新增/修改入参（不含审计字段，主键可空）
 *
 * @author yly
 */
@Schema(description = "年度数据快照·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalSnapshotBo
{
    @Schema(description = "快照ID，新增留空、修改必填")
    private Long snapshotId;

    @NotNull(message = "批次ID不能为空")
    @Schema(description = "批次ID")
    private Long batchId;

    @NotNull(message = "学年ID不能为空")
    @Schema(description = "学年ID")
    private Long yearId;

    @NotNull(message = "专业ID不能为空")
    @Schema(description = "专业ID")
    private Long majorId;

    @NotNull(message = "提报册ID不能为空")
    @Schema(description = "提报册ID")
    private Long submissionId;

    @NotBlank(message = "snapshotVersion不能为空")
    @Size(max = 24, message = "快照版本号最长24个字符")
    @Schema(description = "快照版本号，如 v20261130（快照定格日）")
    private String snapshotVersion;

    @Schema(description = "定格时册子的内容版本号")
    private Integer contentVersion;

    @NotNull(message = "定格时间不能为空")
    @Schema(description = "定格时间")
    private Date frozenAt;

    @Schema(description = "定格时规则分档位（规则分计算后回填）")
    private BigDecimal ruleLevel;

    @Size(max = 64, message = "对 payload_json 整包做的 SHA-256（证据链防篡改）最长64个字符")
    @Schema(description = "对 payload_json 整包做的 SHA-256（证据链防篡改）")
    private String payloadHash;

    @Schema(description = "定格载荷整包 JSON（册子+评分摘要+佐证清单+参数版本）")
    private String payloadJson;
}
