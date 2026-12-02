package com.ruoyi.sztb.expert.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * COI 命中明细对象 eval_coi_hit
 *
 * 问卷四项中任一为「是」时，为该项生成一条命中明细，记录关系说明与命中企业。
 * 随问卷一起维护：修改问卷会整体重建明细，删除问卷会级联删除明细。
 *
 * 说明：本表只有 create_time，没有 BaseEntity 的四个审计字段，故不继承 BaseEntity。
 *
 * @author yly
 */
@Schema(description = "COI 命中明细")
@TableName("eval_coi_hit")
@Getter
@Setter
@NoArgsConstructor
public class EvalCoiHit
{
    /** 主键 */
    @Schema(description = "主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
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

    /** 创建时间 */
    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;
}
