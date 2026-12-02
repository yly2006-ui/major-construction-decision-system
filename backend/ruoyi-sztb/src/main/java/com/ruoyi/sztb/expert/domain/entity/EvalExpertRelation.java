package com.ruoyi.sztb.expert.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家企业关系对象 eval_expert_relation
 *
 * 记录专家与企业的任职/兼职/持股/合作，是 COI 利益冲突自动比对的输入数据。
 *
 * 约束：
 * 1. 唯一键 (expert_id, ent_id, relation_type)——同一专家对同一企业，
 *    同一种关系类型只能登记一条；
 * 2. ent_id = 0 表示企业尚未入库，此时必须填 ent_name_text，
 *    COI 比对只能靠名称/曾用名做模糊匹配；
 * 3. ent_id > 0 时必须能在 dim_sample_enterprise 中找到该企业（A 线维护的共享企业库）；
 * 4. 本表无删除标志，删除为物理删除。
 *
 * @author yly
 */
@Schema(description = "专家企业关系")
@TableName("eval_expert_relation")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertRelation extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 专家ID */
    @Schema(description = "专家ID", example = "1")
    private Long expertId;

    /** 关联企业ID（0=企业未入库） */
    @Schema(description = "关联企业ID，0 表示企业未入库（此时必须填 entNameText）", example = "0")
    private Long entId;

    /** 企业名称文本（未入库企业） */
    @Schema(description = "企业名称文本，entId=0 时必填；COI 比对按名称与曾用名精确匹配（非模糊查询）", example = "某某科技有限公司")
    private String entNameText;

    /** 关系类型 dict: eval_expert_ent_rel（employment任职 parttime兼职 shareholding持股 cooperation合作） */
    @Schema(description = "关系类型，字典 eval_expert_ent_rel：employment任职 / parttime兼职 / shareholding持股 / cooperation合作", example = "employment")
    private String relationType;

    /** 起始日期 */
    @Schema(description = "起始日期", example = "2020-01-01")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date beginDate;

    /** 结束日期（空=至今） */
    @Schema(description = "结束日期，为空表示至今", example = "2024-12-31")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private Date endDate;
}
