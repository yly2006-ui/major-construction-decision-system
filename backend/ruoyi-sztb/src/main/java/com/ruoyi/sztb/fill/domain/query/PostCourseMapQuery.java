package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位→能力点→课程三级映射查询参数（模块 04 / T04-5）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "三级映射查询参数")
public class PostCourseMapQuery
{
    /** 册子ID（隔离键，必带） */
    @Schema(description = "册子ID（隔离键，必须携带）", example = "1")
    private Long submissionId;

    /** 岗位行ID */
    @Schema(description = "岗位行ID（fill_post_map.post_id）", example = "1")
    private Long postId;

    /** 支撑程度 dict: fill_support_level */
    @Schema(description = "支撑程度，字典 fill_support_level：strong强 / medium中 / gap缺", example = "strong")
    private String supportLevel;

    /** 是否缺口（1是，派生列） */
    @Schema(description = "是否缺口（1是，派生列：支撑程度=gap 时置 1），筛选「只看缺口」用", example = "1")
    private String isGapFlag;
}
