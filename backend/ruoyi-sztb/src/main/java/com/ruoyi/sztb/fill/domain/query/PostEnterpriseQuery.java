package com.ruoyi.sztb.fill.domain.query;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位-样本企业查询参数（模块 04 / T04-3）
 *
 * 排除审计字段：createBy/createTime/updateBy/updateTime（由 SztbMetaObjectHandler 自动填充）。
 * 本表没有 submission_id，隔离靠 postId——服务层必须先按册子校验 postId 归属再查。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位-样本企业查询参数")
public class PostEnterpriseQuery
{
    /** 岗位行ID（隔离键，必带） */
    @Schema(description = "岗位行ID（fill_post_map.post_id，隔离键）", example = "1")
    private Long postId;

    /** 样本企业ID */
    @Schema(description = "样本企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;
}
