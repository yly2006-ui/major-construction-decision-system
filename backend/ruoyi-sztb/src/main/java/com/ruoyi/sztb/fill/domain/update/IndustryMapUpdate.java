package com.ruoyi.sztb.fill.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 产业图挂接更新参数（模块 04 / T04-2）
 *
 * 只传需要变更的字段，未传字段保持原值。审计字段由 SztbMetaObjectHandler 自动填充。
 * <p>
 * submissionId / chainId / seqNo <b>刻意不在本参数中</b>：
 * 换链等价于「删一条再挂一条」，改 seqNo 会打乱「按挂接先后分配」的序号语义，
 * 两者都该走 delete + create，而不是 update。evidenceCount / evidenceOkFlag 是派生列，同样不可直接改。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业图挂接更新参数")
public class IndustryMapUpdate
{
    /** 产业图挂接行ID */
    @NotNull(message = "产业图挂接行ID不能为空")
    @Schema(description = "产业图挂接行ID（fill_industry_map.map_id）", example = "1")
    private Long mapId;

    /** 切入环节ID */
    @Schema(description = "切入环节ID（dim_chain_link.link_id，必须属于所选链）", example = "1")
    private Long linkId;

    /** 学校切入位置 dict: eval_school_position（六分类多选，英文逗号分隔） */
    @Size(max = 128, message = "学校切入位置长度不能超过 128 个字符")
    @Schema(description = "学校切入位置，字典 eval_school_position 的码值，多个用英文逗号分隔：product_design产品设计 / "
            + "intelligent_mfg智能制造 / industrial_ctrl工业控制 / industrial_software工业软件 / "
            + "digital_ops数字化运营 / tech_service技术服务与人才培训", example = "intelligent_mfg,digital_ops")
    private String schoolPosition;

    /** 增长环节ID（0=未选） */
    @Schema(description = "增长环节ID（dim_chain_link.link_id，0=未选；允许与切入环节不同）", example = "2")
    private Long growthLinkId;

    /** 技术场景判断 */
    @Size(max = 300, message = "技术场景判断长度不能超过 300 个字符")
    @Schema(description = "技术场景判断（BR-FILL-01 产业图必填项）")
    private String techScenario;

    /** 三年产业趋势研判（≤500 字） */
    @Size(max = 500, message = "三年产业趋势研判长度不能超过 500 个字符")
    @Schema(description = "三年产业趋势研判（BR-FILL-01 要求 ≤500 字，与库中列长对齐）")
    private String trendText;

    /** 信息来源类型 dict: eval_trend_source */
    @Size(max = 24, message = "趋势研判信息来源长度不能超过 24 个字符")
    @Schema(description = "趋势研判信息来源，字典 eval_trend_source：industry_report产业报告 / policy政策文件 / "
            + "enterprise_survey企业调研 / alumni校友访谈 / other其他", example = "industry_report")
    private String trendSource;
}
