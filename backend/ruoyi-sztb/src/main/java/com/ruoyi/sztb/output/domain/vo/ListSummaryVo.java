package com.ruoyi.sztb.output.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策驾驶舱 · 三清单摘要（模块 07 · T07-10）
 *
 * @author yly
 */
@Schema(description = "决策驾驶舱·三清单摘要")
@Getter
@Setter
@NoArgsConstructor
public class ListSummaryVo
{
    @Schema(description = "清单类型 dict: eval_list_type（key_build重点强化 upgrade升级培育 restrict限制撤销）")
    private String listType;

    @Schema(description = "清单状态 dict: eval_list_status")
    private String listStatus;

    @Schema(description = "条目数")
    private Integer itemCount;

    @Schema(description = "清单版本号")
    private String listVersion;
}
