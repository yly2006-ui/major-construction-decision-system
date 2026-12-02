package com.ruoyi.sztb.snapshot.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 年度数据快照（只读，冻结后不可改）·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "年度数据快照（只读，冻结后不可改）·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalSnapshotQueryDto
{
    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "快照版本号，如 v20261130（快照定格日）")
    private String snapshotVersion;

    @Schema(description = "提报册ID")
    private Long submissionId;
}
