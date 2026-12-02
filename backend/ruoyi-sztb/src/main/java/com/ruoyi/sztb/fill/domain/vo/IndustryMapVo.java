package com.ruoyi.sztb.fill.domain.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业图挂接视图对象（模块 04 / T04-2，展示用，不含审计字段）
 *
 * chainName / chainCode / linkName / growthLinkName / schoolPositionList / schoolPositionLabel 均为
 * <b>派生字段，由服务层回填</b>（join 产业库 + 字典翻译/多值拆分），MapStruct 侧一律 ignore。
 * 实体里只冗余了 chainCode，chainName 与环节名都要现查。
 * <p>
 * evidences 只在详情/打包接口里带，列表接口留 null 以免 N+1。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图挂接视图对象")
public class IndustryMapVo
{
    /** 产业图挂接行ID */
    @Schema(description = "产业图挂接行ID", example = "1")
    private Long mapId;

    /** 册子ID */
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 序号（服务端按挂接先后分配，1 起递增，无上限） */
    @Schema(description = "序号（服务端按挂接先后分配，1 起递增；条数不设上限）", example = "1")
    private Integer seqNo;

    /** 产业链ID */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）", example = "1")
    private Long chainId;

    /** 产业链名称（由服务层回填） */
    @Schema(description = "产业链名称（由服务层回填）", example = "新一代信息技术产业链")
    private String chainName;

    /** 链编码 */
    @Schema(description = "链编码（冗余自产业库）", example = "IC-001")
    private String chainCode;

    /** 切入环节ID */
    @Schema(description = "切入环节ID（dim_chain_link.link_id）", example = "1")
    private Long linkId;

    /** 切入环节名称（由服务层回填） */
    @Schema(description = "切入环节名称（由服务层回填）", example = "研发设计")
    private String linkName;

    /** 学校切入位置 dict: eval_school_position（多选，英文逗号分隔） */
    @Schema(description = "学校切入位置，字典 eval_school_position 的多值串（英文逗号分隔，如 "
            + "intelligent_mfg,digital_ops）：product_design产品设计 / intelligent_mfg智能制造 / "
            + "industrial_ctrl工业控制 / industrial_software工业软件 / digital_ops数字化运营 / "
            + "tech_service技术服务与人才培训", example = "intelligent_mfg,digital_ops")
    private String schoolPosition;

    /** 切入点码值列表（由服务层从 schoolPosition 拆出，供前端多选回显） */
    @Schema(description = "切入点码值列表（派生：schoolPosition 拆分后的码值，保序，供前端多选回显）",
            example = "[\"intelligent_mfg\",\"digital_ops\"]")
    private List<String> schoolPositionList;

    /** 切入位置中文标签（由服务层回填，多值用「、」连接） */
    @Schema(description = "切入位置中文标签（由服务层按字典回填，多值用「、」连接，前端直接展示）",
            example = "智能制造、数字化运营")
    private String schoolPositionLabel;

    /** 增长环节ID（0=未选） */
    @Schema(description = "增长环节ID（0=未选；允许与切入环节不同）", example = "2")
    private Long growthLinkId;

    /** 增长环节名称（由服务层回填） */
    @Schema(description = "增长环节名称（由服务层回填；growthLinkId=0 时为空）", example = "系统集成")
    private String growthLinkName;

    /** 技术场景判断 */
    @Schema(description = "技术场景判断（BR-FILL-01 产业图必填项）")
    private String techScenario;

    /** 三年产业趋势研判 */
    @Schema(description = "三年产业趋势研判（BR-FILL-01 要求 ≤500 字）")
    private String trendText;

    /** 信息来源类型 dict: eval_trend_source */
    @Schema(description = "趋势研判信息来源，字典 eval_trend_source：industry_report产业报告 / policy政策文件 / "
            + "enterprise_survey企业调研 / alumni校友访谈 / other其他", example = "industry_report")
    private String trendSource;

    /** 链上证据企业数（派生列） */
    @Schema(description = "链上证据企业数（派生列，服务层回填，≥3 达标 BR-FILL-02）", example = "3")
    private Integer evidenceCount;

    /** 证据是否达标（1达标） */
    @Schema(description = "证据是否达标（1达标，派生列：数量达标且含龙头/龙头配套 ≥1）", example = "1")
    private String evidenceOkFlag;

    /** 链上证据企业明细 */
    @Schema(description = "链上证据企业明细（仅详情/打包接口回填，列表接口为 null）")
    private List<IndustryEvidenceVo> evidences;
}
