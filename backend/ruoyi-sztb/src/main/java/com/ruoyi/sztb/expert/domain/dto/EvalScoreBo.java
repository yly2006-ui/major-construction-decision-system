package com.ruoyi.sztb.expert.domain.dto;

import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import com.ruoyi.sztb.expert.domain.entity.EvalScoreDim;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家评分·新增/修改入参
 *
 * <p><b>校验分组</b>：本 Bo 同时服务 {@code POST}（新增）与 {@code PUT}（修改），
 * 两者必填项不同：
 * <ul>
 *   <li>{@code Create}：{@code assignId} 必传（新增靠它定位归属的册子/专业/批次）；</li>
 *   <li>{@code Update}：{@code scoreId} 必传；归属字段（assignId/submissionId/majorId/
 *       batchId/expertId/scaleVersion）<b>不接受传值</b>，服务端从库回填，故不标必填。</li>
 * </ul>
 * 控制器用 {@code @Validated(ValidateGroups.Create.class / Update.class)} 分流。
 * 若不分流、一律标 {@code @NotNull}，{@code @Valid} 会先于 Service 拦截，
 * 前端只传「主键 + 要改的业务字段」时必返 500。
 *
 * @author yly
 */
@Schema(description = "专家评分·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class EvalScoreBo
{
    /** 评分ID（新增留空，修改必填） */
    @NotNull(message = "评分ID不能为空", groups = ValidateGroups.Update.class)
    @Schema(description = "评分ID，新增留空、修改必填", example = "1")
    private Long scoreId;

    /** 评审任务ID（仅新增必传：用来定位归属；修改时服务端从库回填并禁止改动） */
    @NotNull(message = "评审任务ID（eval_review_assign.assign_id）不能为空", groups = ValidateGroups.Create.class)
    @Schema(description = "评审任务ID（eval_review_assign.assign_id），一份任务只能有一条评分；仅新增必传，修改时忽略", example = "1")
    private Long assignId;

    /** 提报册ID（服务端从分配单带出，不接受前端传值） */
    @Schema(description = "提报册ID，服务端从分配单带出，不接受前端传值", example = "1")
    private Long submissionId;

    /** 被评专业ID（服务端从分配单带出，不接受前端传值） */
    @Schema(description = "被评专业ID，服务端从分配单带出，不接受前端传值", example = "1")
    private Long majorId;

    /** 批次ID（服务端从分配单带出，不接受前端传值） */
    @Schema(description = "评审批次ID，服务端从分配单带出，不接受前端传值", example = "1")
    private Long batchId;

    /** 专家ID（服务端从分配单带出，不接受前端传值） */
    @Schema(description = "专家ID，服务端从分配单带出，不接受前端传值", example = "1")
    private Long expertId;

    /** 量表版本号（服务端取自五维明细，不接受前端传值） */
    @Size(max = 24, message = "本次评分使用的量表版本号最长24个字符")
    @Schema(description = "本次评分使用的量表版本号，服务端取自五维明细，不接受前端传值", example = "AS-1.0")
    private String scaleVersion;

    /** 五维加权档位 */
    @Schema(description = "五维加权档位（1-5，服务端按 weights.* 参数计算，不接受前端传值）", example = "4.20")
    private BigDecimal totalLevel;

    /** 总体判断 */
    @Size(max = 200, message = "总体判断最长200个字符")
    @Schema(description = "总体判断，如「维持原类」「建议升级」（材料不完整时不限制结论类别）", example = "维持原类")
    private String overallJudge;

    /** 评语 */
    @Size(max = 2000, message = "评语最长2000个字符")
    @Schema(description = "评语，提交时不得少于 score.commentMinLength 个字", example = "该专业师资结构合理……")
    private String commentText;

    /** 材料引用 */
    @Size(max = 500, message = "评语引用的材料页码/附件名最长500个字符")
    @Schema(description = "评语引用的材料页码/附件名，非必填", example = "《专业建设自评报告》P12-P15")
    private String commentRef;

    /** 材料完整性 */
    @Schema(description = "材料是否完整（1 完整 0 不完整；仅作页面提示，不限制结论类别）", example = "1")
    private String materialFullFlag;

    /** 署名姓名 */
    @Size(max = 50, message = "署名姓名（对教务处/校领导实名最长50个字符")
    @Schema(description = "署名姓名（对教务处/校领导实名）", example = "张海明")
    private String signName;

    /** 署名单位 */
    @Size(max = 150, message = "署名单位最长150个字符")
    @Schema(description = "署名单位", example = "福建江夏学院")
    private String signOrg;

    /** 署名时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "署名时间（提交时由服务端写入）", example = "2026-12-10 16:30:00")
    private Date signTime;

    /** 评分状态 */
    @Size(max = 20, message = "状态 dict: eval_score_status（draft 暂存 submitted 已提交 withdrawn 已撤回 locked 已锁定）最长20个字符")
    @Schema(description = "状态 dict: eval_score_status（draft 暂存 submitted 已提交 withdrawn 已撤回 locked 已锁定）", example = "submitted")
    private String scoreStatus;

    /** 提交时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "提交时间", example = "2026-12-10 16:30:00")
    private Date submitTime;

    /** 离群标记 */
    @Schema(description = "离群标记（偏离同专业均值超过 score.outlierLevel 档时置 1）", example = "0")
    private String isOutlierFlag;

    /** 离群偏移 */
    @Schema(description = "离群 z 偏移值（预留字段，供后续版本校准使用）", example = "1.20")
    private BigDecimal outlierZ;

    /** 五维明细（随主表一起提交） */
    @Schema(description = "五维评分明细，新增/修改时随主表一起提交")
    private List<EvalScoreDim> dims;
}
