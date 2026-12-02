package com.ruoyi.sztb.fill.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 产业图挂接新增参数（模块 04 / T04-2）
 *
 * 主键 mapId 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * <p>
 * 两点刻意留白（不在此处校验，由服务层兜）：
 * <ul>
 *   <li>seqNo 不开放给前端——序号由服务层按「当前册子已有几条链」顺序分配，允许前端传会串号；</li>
 *   <li>linkId / growthLinkId 只校验非空与归属，不做「必须属于所选链」的跨表校验，
 *       那条规则要查 dim_chain_link，属服务层职责（库中 link_id 是 NULLABLE，
 *       按原型口径在提交校验里当必填，见 fill/package-info 待确认清单）。</li>
 * </ul>
 * evidenceCount / evidenceOkFlag 是派生列，同样不在此参数中。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业图挂接新增参数")
public class IndustryMapCreate
{
    /** 册子ID（隔离键） */
    @NotNull(message = "册子ID不能为空")
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 产业链ID */
    @NotNull(message = "产业链不能为空")
    @Schema(description = "产业链ID（dim_industry_chain.chain_id，须来自产业库且 chain_status='active'）", example = "1")
    private Long chainId;

    /** 切入环节ID */
    @Schema(description = "切入环节ID（dim_chain_link.link_id，必须属于所选链）", example = "1")
    private Long linkId;

    /** 学校切入位置 dict: eval_school_position（六分类多选，英文逗号分隔） */
    @NotBlank(message = "学校切入位置不能为空")
    @Size(max = 128, message = "学校切入位置长度不能超过 128 个字符")
    @Schema(description = "学校切入位置，字典 eval_school_position 的码值，多个用英文逗号分隔：product_design产品设计 / "
            + "intelligent_mfg智能制造 / industrial_ctrl工业控制 / industrial_software工业软件 / "
            + "digital_ops数字化运营 / tech_service技术服务与人才培训（六个全选为 91 字符，列长 128）",
            example = "intelligent_mfg,digital_ops")
    private String schoolPosition;

    /** 增长环节ID（0=未选） */
    @Schema(description = "增长环节ID（dim_chain_link.link_id，0=未选；允许与切入环节不同）", example = "2")
    private Long growthLinkId;

    /** 技术场景判断 */
    @Size(max = 300, message = "技术场景判断长度不能超过 300 个字符")
    @Schema(description = "技术场景判断（BR-FILL-01 产业图必填项）")
    private String techScenario;

    /** 三年产业趋势研判（≤500 字） */
    @NotBlank(message = "三年产业趋势研判不能为空")
    @Size(max = 500, message = "三年产业趋势研判长度不能超过 500 个字符")
    @Schema(description = "三年产业趋势研判（BR-FILL-01 要求 ≤500 字，与库中列长对齐）")
    private String trendText;

    /** 信息来源类型 dict: eval_trend_source */
    @NotBlank(message = "信息来源类型不能为空")
    @Size(max = 24, message = "趋势研判信息来源长度不能超过 24 个字符")
    @Schema(description = "趋势研判信息来源，字典 eval_trend_source：industry_report产业报告 / policy政策文件 / "
            + "enterprise_survey企业调研 / alumni校友访谈 / other其他", example = "industry_report")
    private String trendSource;
}
