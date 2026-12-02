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
 * 产业图挂接对象 fill_industry_map（模块 04 / T04-2）
 *
 * 一个专业在一份册子里至少挂 2 条产业链、不设上限（2026-10-12 口径变更，原为最多 2 条），每条链记：
 * 切入环节、学校切入位置（六分类单选）、增长环节、技术场景判断、三年趋势研判。
 *
 * 约束：
 * 1. (submission_id, chain_id) 唯一（uk_fim_sub_chain）——同一条链不能挂两次；
 * 2. seq_no 从 1 起按挂接先后递增，<b>无上限</b>；条数下限「至少 2 条」在提交校验里
 *    （曾为 BR-FILL-01 的「最多 2 条」硬校验，2026-10-12 按老师要求取消上限）；
 * 3. chain_id NOT NULL 且必须来自产业库且 chain_status='active'；
 *    但 link_id 在库中是 <b>NULLABLE</b>，本实现按原型口径在提交校验里当必填（BLOCK），
 *    这条口径差异已记入 package-info 待甲方确认；
 * 4. growth_link_id NOT NULL DEFAULT 0，<b>0 表示未选</b>（不是 NULL）；
 * 5. school_position NOT NULL，字典 eval_school_position 六分类；
 * 6. evidence_count / evidence_ok_flag 是派生列，由服务层在证据企业增删后同事务回填，
 *    不通过接口直接改；
 * 7. trend_text 长度 500 与 BR-FILL-01「≤500 字」对齐，校验在服务层做；
 * 8. 本表无 del_flag。
 *
 * 注：B 线 COI 自动匹配会读本表（只读），列名与语义已冻结。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图挂接")
@TableName("fill_industry_map")
public class FillIndustryMap extends BaseEntity
{
    /** 产业图挂接行ID */
    @Schema(description = "产业图挂接行ID", example = "1")
    @TableId(value = "map_id", type = IdType.AUTO)
    private Long mapId;

    /** 册子ID（隔离键） */
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 序号（服务端按挂接先后分配，1 起递增，无上限） */
    @Schema(description = "序号（服务端按挂接先后分配，1 起递增；条数不设上限）", example = "1")
    private Integer seqNo;

    /** 产业链ID（必须来自产业库） */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id，必须来自产业库）", example = "1")
    private Long chainId;

    /** 链编码（冗余） */
    @Schema(description = "链编码（冗余自产业库）", example = "IC-001")
    private String chainCode;

    /** 切入环节ID（必须属于所选链） */
    @Schema(description = "切入环节ID（dim_chain_link.link_id，必须属于所选链）", example = "1")
    private Long linkId;

    /** 学校切入位置（六分类多选，英文逗号分隔）dict: eval_school_position */
    @Schema(description = "学校切入位置，字典 eval_school_position 的码值，多个用英文逗号分隔（如 "
            + "intelligent_mfg,digital_ops）：product_design产品设计 / intelligent_mfg智能制造 / "
            + "industrial_ctrl工业控制 / industrial_software工业软件 / digital_ops数字化运营 / "
            + "tech_service技术服务与人才培训", example = "intelligent_mfg,digital_ops")
    private String schoolPosition;

    /** 增长环节ID（0=未选） */
    @Schema(description = "增长环节ID（dim_chain_link.link_id，0=未选；允许与切入环节不同）", example = "2")
    private Long growthLinkId;

    /** 技术场景判断 */
    @Schema(description = "技术场景判断（BR-FILL-01 产业图必填项）")
    private String techScenario;

    /** 三年产业趋势研判（≤500 字） */
    @Schema(description = "三年产业趋势研判（BR-FILL-01 要求 ≤500 字，字段长度与之对齐）")
    private String trendText;

    /** 信息来源类型 dict: eval_trend_source */
    @Schema(description = "趋势研判信息来源，字典 eval_trend_source：industry_report产业报告 / policy政策文件 / "
            + "enterprise_survey企业调研 / alumni校友访谈 / other其他", example = "industry_report")
    private String trendSource;

    /** 链上证据企业数（派生列，≥3 达标） */
    @Schema(description = "链上证据企业数（派生列，服务层回填，≥3 达标 BR-FILL-02）", example = "0")
    private Integer evidenceCount;

    /** 证据是否达标（1达标，含龙头或配套≥1） */
    @Schema(description = "证据是否达标（1达标，派生列：数量达标且含龙头/龙头配套 ≥1）", example = "0")
    private String evidenceOkFlag;
}
