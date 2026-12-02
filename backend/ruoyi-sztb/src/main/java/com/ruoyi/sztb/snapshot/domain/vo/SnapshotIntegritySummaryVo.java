package com.ruoyi.sztb.snapshot.domain.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 快照完整性批量校验汇总
 *
 * <p>只回「不一致」的明细，一致的不占篇幅——审计关心的是异常项。
 *
 * @author yly
 */
@Schema(description = "快照完整性批量校验汇总")
@Getter
@Setter
@NoArgsConstructor
public class SnapshotIntegritySummaryVo
{
    @Schema(description = "校验范围：全部 或 batch:<批次ID>", example = "batch:1")
    private String scope;

    @Schema(description = "参与校验的快照总数")
    private int total;

    @Schema(description = "一致（MATCH）")
    private int match;

    @Schema(description = "不一致（MISMATCH）")
    private int mismatch;

    @Schema(description = "早期格式，未判定（LEGACY）")
    private int legacy;

    @Schema(description = "无登记 hash（NO_HASH）")
    private int noHash;

    @Schema(description = "载荷为空（NO_PAYLOAD）")
    private int noPayload;

    @Schema(description = "不一致明细（仅 MISMATCH；如需看 LEGACY 明细请单条查询）")
    private List<SnapshotIntegrityVo> mismatches;
}
