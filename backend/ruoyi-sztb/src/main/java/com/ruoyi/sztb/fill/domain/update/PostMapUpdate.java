package com.ruoyi.sztb.fill.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 岗位图核心岗位更新参数（模块 04 / T04-3）
 *
 * 只传需要变更的字段，未传字段保持原值。审计字段由 SztbMetaObjectHandler 自动填充。
 * <p>
 * submissionId 不在本参数中（改册子等于换行归属，属不可变更）；
 * postName <b>也不在本参数中</b>——(submission_id, post_name) 是唯一键，
 * 库中建了 uk_fpm_sub_post 但原型没有改名入口，本轮按不可改名处理（要改走删旧增新）。
 * <p>
 * 改 chainId / linkId / eduReq 后 eduWarnFlag / biasWarnFlag 两个软提醒需要重算，
 * 且是全册子级联的（「全部岗位学历都是高中/专科」是册子口径），由服务层负责。
 *
 * @author ocy
 */
@Data
@Schema(description = "岗位图核心岗位更新参数")
public class PostMapUpdate
{
    /** 岗位行ID */
    @NotNull(message = "岗位ID不能为空")
    @Schema(description = "岗位行ID（fill_post_map.post_id）", example = "1")
    private Long postId;

    /** 所属产业链ID */
    @Schema(description = "所属产业链ID（必须是本册子已挂接的链，BR-FILL-03）", example = "1")
    private Long chainId;

    /** 所属环节ID */
    @Schema(description = "所属环节ID（dim_chain_link.link_id）", example = "1")
    private Long linkId;

    /** 学历需求 dict: eval_post_edu_req */
    @Size(max = 20, message = "学历需求长度不能超过 20 个字符")
    @Schema(description = "学历需求，字典 eval_post_edu_req：high_school高中及以下 / college专科 / "
            + "bachelor本科 / master硕士 / doctor博士", example = "bachelor")
    private String eduReq;

    /** 典型工作任务 */
    @Size(max = 1000, message = "典型工作任务长度不能超过 1000 个字符")
    @Schema(description = "典型工作任务（BR-FILL-03 必填，本处只卡长度）")
    private String postTaskDesc;

    /** 岗位需求趋势 */
    @Size(max = 600, message = "岗位需求趋势长度不能超过 600 个字符")
    @Schema(description = "岗位需求趋势（BR-FILL-03）")
    private String trendText;

    /** 数据来源多选（逗号分隔）dict: eval_post_source */
    @Size(max = 128, message = "数据来源长度不能超过 128 个字符")
    @Schema(description = "数据来源多选（逗号分隔），字典 eval_post_source：enterprise_survey企业调研 / "
            + "job_platform招聘平台 / alumni校友访谈", example = "enterprise_survey,job_platform")
    private String sourceFlags;
}
