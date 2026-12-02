package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业图链上证据企业查询参数（模块 04 / T04-2）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 * 本表没有 submission_id，隔离靠 mapId——服务层必须先按册子校验 mapId 归属再查，
 * 不能把 mapId 当无主键直取。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图链上证据企业查询参数")
public class IndustryEvidenceQuery
{
    /** 产业图挂接行ID（隔离键，必带） */
    @Schema(description = "产业图挂接行ID（fill_industry_map.map_id，隔离键）", example = "1")
    private Long mapId;

    /** 证据企业ID */
    @Schema(description = "证据企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;
}
