package com.ruoyi.sztb.expert.domain.vo;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 命中明细·行数据
 *
 * @author yly
 */
@Schema(description = "COI 命中明细·行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiHitVo
{
    /** 主键 */
    @Schema(description = "主键", example = "1")
    private Long id;

    /** 问卷ID */
    @Schema(description = "问卷ID", example = "1")
    private Long surveyId;

    /** 命中项 dict: eval_coi_item */
    @Schema(description = "命中项，字典 eval_coi_item：graduate本校任职 / enterprise合作企业任职 / project近三年横向课题 / student师生关系", example = "enterprise")
    private String itemCode;

    /** 命中说明（关系描述） */
    @Schema(description = "命中说明（关系描述）", example = "2020-2024 在该企业任职技术顾问")
    private String detailText;

    /** 命中企业ID */
    @Schema(description = "命中企业ID，企业任职项可填", example = "1")
    private Long matchedEntId;

    /** 命中企业名称 */
    @Schema(description = "命中企业名称（关联共享企业库 dim_sample_enterprise，仅展示用，由 Service 批量补名）",
            example = "福州京东方光电科技有限公司")
    private String matchedEntName;

    /** 创建时间 */
    @Schema(description = "创建时间")
    private Date createTime;
}
