package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业图挂接查询参数（模块 04 / T04-2）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图挂接查询参数")
public class IndustryMapQuery
{
    /** 册子ID（隔离键，必带） */
    @Schema(description = "册子ID（隔离键，必须携带，否则会跨册子串数据）", example = "1")
    private Long submissionId;

    /** 产业链ID */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）", example = "1")
    private Long chainId;
}
