package com.ruoyi.sztb.output.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 三张清单·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "三张清单·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class OutThreeListQueryDto
{
    @Schema(description = "批次ID")
    private Long batchId;

    @Schema(description = "状态 dict: eval_list_status（draft待党委会审议 approved已审定 locked已锁定 unlocked已解锁）")
    private String listStatus;

    @Schema(description = "清单类型 dict: eval_list_type（key_build重点强化 upgrade升级培育 restrict限制撤销）")
    private String listType;

    @Schema(description = "学年ID")
    private Long yearId;
}
