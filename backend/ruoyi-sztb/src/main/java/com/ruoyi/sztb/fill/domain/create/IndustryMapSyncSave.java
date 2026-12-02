package com.ruoyi.sztb.fill.domain.create;

import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业图挂接同步保存参数（模块 04 / T04-2）
 *
 * <p><b>为什么要有这个参数</b>：原接口把「挂接行」与「链上证据企业」切成两套 REST 路径，
 * 而证据表的 {@code map_id} 是 NOT NULL——挂接行没落库就拿不到 ID，证据企业根本挂不上去。
 * 用户在页面上明明是「填一条链、顺手选 3 家企业、点一次保存」，
 * 却被要求先保存、再回来选企业（甲方 2026-10-29 反馈「逻辑顺序有待改善」）。
 * 本参数把两者合成一次请求，服务端在同一事务里先落挂接行拿 ID，再落证据企业。
 *
 * <p><b>新增与修改共用</b>：{@code mapId} 为空走新增，有值走修改。
 * 修改时 {@code submissionId} / {@code chainId} 可省略（服务端按库里的行反查），
 * 传了则必须与库中一致——这是防「拿别人的 mapId 写自家数据」的那道校验。
 *
 * <p><b>evidences 是「整体声明」语义</b>，不是增量：
 * <ul>
 *   <li>{@code null}：本次不动证据企业（只改趋势文字等），与旧接口行为一致；</li>
 *   <li>空列表：清空该链全部证据企业；</li>
 *   <li>有元素：库里以它为准——交集保留（角色不同则改）、新增插入、不在声明里的删除。</li>
 * </ul>
 * 服务端不做「整表删了重建」：证据行上挂着佐证附件，删重会让已上传的材料全部丢失。
 *
 * <p>与 {@link IndustryMapCreate} 一样，{@code seqNo}、{@code chainCode}、
 * {@code evidenceCount / evidenceOkFlag} 都不接受前端传值（服务端分配 / 派生）。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业图挂接同步保存参数（挂接行 + 链上证据企业一次提交）")
public class IndustryMapSyncSave
{
    /** 产业图挂接行ID（空=新增） */
    @Schema(description = "产业图挂接行ID：为空表示新增，有值表示修改该行", example = "1")
    private Long mapId;

    /** 册子ID（新增必填；修改可省，服务端按 mapId 反查） */
    @Schema(description = "册子ID（隔离键）。新增必填；修改时可省，服务端按 mapId 反查并校验是否同一份册子", example = "1")
    private Long submissionId;

    /** 产业链ID（新增必填；修改时不可换链，传了必须与原值一致） */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）。新增必填；修改时传了必须与原值相同——换链等于删旧增新", example = "1")
    private Long chainId;

    /** 切入环节ID */
    @Schema(description = "切入环节ID（dim_chain_link.link_id，必须属于所选链）", example = "1")
    private Long linkId;

    /** 学校切入位置 dict: eval_school_position（六分类多选，英文逗号分隔） */
    @Size(max = 128, message = "学校切入位置长度不能超过 128 个字符")
    @Schema(description = "学校切入位置，字典 eval_school_position 的码值，多个用英文逗号分隔：product_design产品设计 / "
            + "intelligent_mfg智能制造 / industrial_ctrl工业控制 / industrial_software工业软件 / "
            + "digital_ops数字化运营 / tech_service技术服务与人才培训（新增必填）", example = "intelligent_mfg,digital_ops")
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
    @Schema(description = "三年产业趋势研判（BR-FILL-01 要求 ≤500 字；新增必填）")
    private String trendText;

    /** 信息来源类型 dict: eval_trend_source */
    @Size(max = 24, message = "趋势研判信息来源长度不能超过 24 个字符")
    @Schema(description = "趋势研判信息来源，字典 eval_trend_source：industry_report产业报告 / policy政策文件 / "
            + "enterprise_survey企业调研 / alumni校友访谈 / other其他（新增必填）", example = "policy")
    private String trendSource;

    /**
     * 链上证据企业（整体声明）
     *
     * <p>{@code null} = 不动证据；空列表 = 清空；有值 = 以它为准做差集同步。
     * 同一家企业只能出现一次，重复由服务层拦。
     */
    @Valid
    @Schema(description = "链上证据企业清单（整体声明：以本次提交为准做差集同步；null=不动证据，空列表=清空）")
    private List<IndustryEvidenceItem> evidences;
}
