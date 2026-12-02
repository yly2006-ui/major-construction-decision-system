package com.ruoyi.sztb.fill.domain.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位图核心岗位视图对象（模块 04 / T04-3，展示用，不含审计字段）
 *
 * chainName / linkName / eduReqLabel / sourceFlagList 均为<b>派生字段，由服务层回填</b>：
 * 前两个 join 产业库，第三个查 eval_post_edu_req 字典，
 * sourceFlagList 是把逗号分隔的 sourceFlags 拆成数组供前端多选回显。
 * <p>
 * 三个 flag 的语义不要混：
 * sourceEnoughFlag 是「证据充分」（来源类别数达标，派生列）；
 * sampleOkFlag 是「样本企业达标」（≥3 家，派生列）；
 * eduWarnFlag / biasWarnFlag 是<b>软提醒，永不阻断提交</b>，前者在全部岗位学历都是高中/专科时置 1，
 * 后者在岗位环节既非切入也非增长环节时置 1（两者都是册子级联判断）。
 * <p>
 * enterprises 只在详情/打包接口回填，列表接口为 null。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位图核心岗位视图对象")
public class PostMapVo
{
    /** 岗位行ID */
    @Schema(description = "岗位行ID", example = "1")
    private Long postId;

    /** 册子ID */
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 核心岗位名称 */
    @Schema(description = "核心岗位名称", example = "嵌入式软件工程师")
    private String postName;

    /** 所属产业链ID */
    @Schema(description = "所属产业链ID（必须是本册子已挂接的链，BR-FILL-03）", example = "1")
    private Long chainId;

    /** 产业链名称（由服务层回填） */
    @Schema(description = "产业链名称（由服务层回填）", example = "新一代信息技术产业链")
    private String chainName;

    /** 所属环节ID */
    @Schema(description = "所属环节ID（dim_chain_link.link_id）", example = "1")
    private Long linkId;

    /** 环节名称（由服务层回填） */
    @Schema(description = "环节名称（由服务层回填）", example = "研发设计")
    private String linkName;

    /** 学历需求 dict: eval_post_edu_req */
    @Schema(description = "学历需求，字典 eval_post_edu_req：high_school高中及以下 / college专科 / "
            + "bachelor本科 / master硕士 / doctor博士", example = "bachelor")
    private String eduReq;

    /** 学历需求中文标签（由服务层回填） */
    @Schema(description = "学历需求中文标签（由服务层按字典回填，前端直接展示）", example = "本科")
    private String eduReqLabel;

    /** 典型工作任务 */
    @Schema(description = "典型工作任务（BR-FILL-03 必填）")
    private String postTaskDesc;

    /** 岗位需求趋势 */
    @Schema(description = "岗位需求趋势（BR-FILL-03）")
    private String trendText;

    /** 数据来源多选（逗号分隔）dict: eval_post_source */
    @Schema(description = "数据来源多选（逗号分隔），字典 eval_post_source：enterprise_survey企业调研 / "
            + "job_platform招聘平台 / alumni校友访谈", example = "enterprise_survey,job_platform")
    private String sourceFlags;

    /** 数据来源数组（由服务层回填） */
    @Schema(description = "数据来源数组（由服务层把 sourceFlags 按逗号拆开回填，供前端多选回显）",
            example = "[\"enterprise_survey\",\"job_platform\"]")
    private List<String> sourceFlagList;

    /** 证据是否充分（1是，派生列） */
    @Schema(description = "证据是否充分（1是，派生列：来源类别数 ≥ 参数 evidenceFloor.postSourceKinds）", example = "1")
    private String sourceEnoughFlag;

    /** 样本企业数（派生列） */
    @Schema(description = "样本企业数（派生列，服务层回填，≥3 达标）", example = "3")
    private Integer sampleCount;

    /** 样本企业是否达标（1是，派生列） */
    @Schema(description = "样本企业是否达标（1是，派生列；不足只黄标不阻断提交）", example = "1")
    private String sampleOkFlag;

    /** 本科定位偏差复核提示（软提醒，不拦截） */
    @Schema(description = "本科定位偏差复核提示（1是，软提醒不拦截：该册子全部岗位学历均为高中及以下或专科）", example = "0")
    private String eduWarnFlag;

    /** 岗位与切入环节偏离提示（软提醒，不卡提交） */
    @Schema(description = "岗位与切入环节偏离提示（1是，软提醒不卡提交：岗位环节既非切入环节也非增长环节）", example = "0")
    private String biasWarnFlag;

    /** 岗位样本企业明细 */
    @Schema(description = "岗位样本企业明细（仅详情/打包接口回填，列表接口为 null）")
    private List<PostEnterpriseVo> enterprises;
}
