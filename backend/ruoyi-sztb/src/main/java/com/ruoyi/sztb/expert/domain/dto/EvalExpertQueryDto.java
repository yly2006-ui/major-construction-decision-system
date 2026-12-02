package com.ruoyi.sztb.expert.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家档案·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "专家档案·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertQueryDto
{
    @Schema(description = "专家编码，新增时留空则自动生成")
    private String expertCode;

    @Schema(description = "姓名")
    private String expertName;

    @Schema(description = "状态，字典 eval_expert_status：active启用 / inactive停用 / blacklist黑名单")
    private String expertStatus;

    @Schema(description = "专家类型，字典 eval_expert_type：academic校内学术 / industry产业 / peer兄弟院校")
    private String expertType;

    @Schema(description = "所在单位/学校")
    private String orgName;

    @Schema(description = "来源，字典 eval_data_source，默认 manual")
    private String sourceType;
}
