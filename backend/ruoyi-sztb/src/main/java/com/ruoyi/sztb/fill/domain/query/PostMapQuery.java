package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位图核心岗位查询参数（模块 04 / T04-3）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位图核心岗位查询参数")
public class PostMapQuery
{
    /** 册子ID（隔离键，必带） */
    @Schema(description = "册子ID（隔离键，必须携带）", example = "1")
    private Long submissionId;

    /** 所属产业链ID */
    @Schema(description = "所属产业链ID（必须是本册子已挂接的链，BR-FILL-03）", example = "1")
    private Long chainId;

    /** 所属环节ID */
    @Schema(description = "所属环节ID（dim_chain_link.link_id）", example = "1")
    private Long linkId;

    /** 学历需求 dict: eval_post_edu_req */
    @Schema(description = "学历需求，字典 eval_post_edu_req：high_school高中及以下 / college专科 / "
            + "bachelor本科 / master硕士 / doctor博士", example = "bachelor")
    private String eduReq;
}
