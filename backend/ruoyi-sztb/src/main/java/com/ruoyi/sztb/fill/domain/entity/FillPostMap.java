package com.ruoyi.sztb.fill.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位图核心岗位清单对象 fill_post_map（模块 04 / T04-3）
 *
 * 一个专业填写的核心岗位，每岗挂样本企业（≥3 家达标）与三级映射（岗位→能力点→课程）。
 *
 * 约束：
 * 1. (submission_id, post_name) 唯一（uk_fpm_sub_post）——同一册子里岗位名不能重复；
 * 2. chain_id / link_id / edu_req 在库中都是 <b>NULLABLE</b>，但 BR-FILL-03 要求岗位归属，
 *    故本实现在提交校验里按必填处理（BLOCK），由服务层兜住，不能指望数据库约束；
 * 3. chain_id 必须是本册子 fill_industry_map 里已挂接的链，否则岗位挂在没申报的产业上；
 * 4. source_flags 是逗号分隔多选，BR-FILL-03 要求 ≥2 类才算「证据充分」；
 * 5. sample_count / sample_ok_flag / source_enough_flag 是派生列，由服务层在样本企业
 *    增删后同事务回填；
 * 6. edu_warn_flag / bias_warn_flag 是<b>软提醒</b>（不阻断提交），前者在全部岗位学历
 *    都是高中/专科时置 1，后者在岗位环节既不等于切入环节也不等于增长环节时置 1；
 * 7. 本表无 del_flag。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位图核心岗位清单")
@TableName("fill_post_map")
public class FillPostMap extends BaseEntity
{
    /** 岗位行ID */
    @Schema(description = "岗位行ID", example = "1")
    @TableId(value = "post_id", type = IdType.AUTO)
    private Long postId;

    /** 册子ID（隔离键） */
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 核心岗位名称 */
    @Schema(description = "核心岗位名称", example = "嵌入式软件工程师")
    private String postName;

    /** 所属产业链ID（必须为已选链，BR-FILL-03） */
    @Schema(description = "所属产业链ID（必须是本册子已挂接的链，BR-FILL-03）", example = "1")
    private Long chainId;

    /** 所属环节ID */
    @Schema(description = "所属环节ID（dim_chain_link.link_id）", example = "1")
    private Long linkId;

    /** 学历需求 dict: eval_post_edu_req */
    @Schema(description = "学历需求，字典 eval_post_edu_req：high_school高中及以下 / college专科 / "
            + "bachelor本科 / master硕士 / doctor博士", example = "bachelor")
    private String eduReq;

    /** 典型工作任务 */
    @Schema(description = "典型工作任务（BR-FILL-03 必填）")
    private String postTaskDesc;

    /** 岗位需求趋势 */
    @Schema(description = "岗位需求趋势")
    private String trendText;

    /** 数据来源多选（逗号分隔）dict: eval_post_source */
    @Schema(description = "数据来源多选（逗号分隔），字典 eval_post_source：enterprise_survey企业调研 / "
            + "job_platform招聘平台 / alumni校友访谈", example = "enterprise_survey,job_platform")
    private String sourceFlags;

    /** 证据是否充分（来源≥2 类，派生列） */
    @Schema(description = "证据是否充分（1是，派生列：来源类别数 ≥ 参数 evidenceFloor.postSourceKinds）", example = "0")
    private String sourceEnoughFlag;

    /** 岗位样本企业数（派生列，≥3 达标） */
    @Schema(description = "岗位样本企业数（派生列，服务层回填，≥3 达标）", example = "0")
    private Integer sampleCount;

    /** 样本企业是否达标（派生列） */
    @Schema(description = "样本企业是否达标（1是，派生列；不足只黄标不阻断提交）", example = "0")
    private String sampleOkFlag;

    /** 本科定位偏差复核提示（软提醒，不拦截） */
    @Schema(description = "本科定位偏差复核提示（1是，软提醒不拦截：该册子全部岗位学历均为高中及以下或专科）", example = "0")
    private String eduWarnFlag;

    /** 岗位与切入环节偏离提示（软提醒，不卡提交） */
    @Schema(description = "岗位与切入环节偏离提示（1是，软提醒不卡提交：岗位环节既非切入环节也非增长环节）", example = "0")
    private String biasWarnFlag;
}
