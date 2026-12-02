package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家企业关系·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "专家企业关系·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertRelationVo
{
    @Schema(description = "主键")
    private Long id;

    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "专家业务编号（关联 B 线 eval_expert，仅展示用，由 Service 批量补名）", example = "EXP-001")
    private String expertCode;

    @Schema(description = "专家姓名（关联 B 线 eval_expert，仅展示用，由 Service 批量补名）", example = "张海明")
    private String expertName;

    @Schema(description = "关联企业ID，0 表示企业未入库（此时必须填 entNameText）")
    private Long entId;

    @Schema(description = "企业展示名：entId>0 取共享企业库 dim_sample_enterprise，entId=0 回落 entNameText；由 Service 批量补名",
            example = "福建新大陆软件工程有限公司")
    private String entName;

    @Schema(description = "企业名称文本，entId=0 时必填；COI 比对按名称与曾用名精确匹配（非模糊查询）")
    private String entNameText;

    @Schema(description = "关系类型，字典 eval_expert_ent_rel：employment任职 / parttime兼职 / shareholding持股 / cooperation合作")
    private String relationType;

    @Schema(description = "起始日期")
    private Date beginDate;

    @Schema(description = "结束日期，为空表示至今")
    private Date endDate;
}
