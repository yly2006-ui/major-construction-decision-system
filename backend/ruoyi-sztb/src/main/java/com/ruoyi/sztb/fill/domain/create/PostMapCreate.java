package com.ruoyi.sztb.fill.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 岗位图核心岗位新增参数（模块 04 / T04-3）
 *
 * 主键 postId 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * <p>
 * chainId / linkId / eduReq 在库中都是 NULLABLE，但 BR-FILL-03 要求岗位归属，
 * 这条必填口径放在<b>提交校验</b>（BLOCK）而不是入参校验：允许存草稿时先建一个空岗位，
 * 边填边看红标。postName 与 submissionId 是建行最小集，所以在这里就卡死。
 * <p>
 * sampleCount / sourceEnoughFlag / sampleOkFlag / eduWarnFlag / biasWarnFlag 均为派生列，
 * 由服务层在同事务回填，不通过本参数直接改。
 *
 * @author ocy
 */
@Data
@Schema(description = "岗位图核心岗位新增参数")
public class PostMapCreate
{
    /** 册子ID（隔离键） */
    @NotNull(message = "册子ID不能为空")
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 核心岗位名称 */
    @NotBlank(message = "岗位名称不能为空")
    @Size(max = 150, message = "岗位名称长度不能超过 150 个字符")
    @Schema(description = "核心岗位名称（同册子内唯一 uk_fpm_sub_post）", example = "嵌入式软件工程师")
    private String postName;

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
