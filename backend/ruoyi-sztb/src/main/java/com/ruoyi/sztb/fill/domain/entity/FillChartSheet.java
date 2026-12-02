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
 * 产业图 / 岗位图表格填报对象 fill_chart_sheet（模块 04 · 2026-11-01 甲方需求）
 *
 * <p><b>为什么另起一张表而不是改造老表</b>：2026-11-01 需求沟通会定了两条——「产业图与岗位图
 * 改为独立表格填报模式」「后端新建库表存储新数据、旧表保留」。老表 {@code fill_industry_map} /
 * {@code fill_post_map} 的列是<b>按卡片形态</b>设计的（一条链一行、一个岗位一行、证据企业单独一张表），
 * 表格是<b>栅格形态</b>（一行一个环节、每格多个值、附件挂到某个值上），两者的行主键完全不同，
 * 强行合并会把 B 线 {@code ChartServiceImpl} 的聚合口径一起推翻。
 *
 * <p><b>一张表存两张表</b>：用 {@code sheet_type} 区分 industry / post，因为两者结构同构
 * （行 + 列 + 单元格多值），且永远成对出现、按同一册子打开。
 *
 * <p><b>一个册子一张表</b>：唯一键是 {@code (submission_id, sheet_type)}。
 * 老师要求的「每批次每个专业负责人填写的表各一个独立 id」——{@code eval_submission}
 * 本身就是「批次 × 专业」，所以这张表天然满足，不需要再编一层业务号。
 *
 * <p><b>JSON 不做业务校验</b>（纪要原文「当前仅做 CRUD 不验证」），只在服务层做结构校验
 * （能否解析成对象、rows 是否为数组），因为一行坏 JSON 存进去会让整张表打不开。
 *
 * <p>约束：
 * <ol>
 *   <li>{@code uk_fcs_sub_type (submission_id, sheet_type)} —— 一册一类型只有一行，保存即整表覆盖；</li>
 *   <li>{@code version} 是乐观锁，两人同时改时后提交的被拒绝，而不是静默覆盖；</li>
 *   <li>{@code payload_hash = sha256(payload_json)}，内容没变时短路返回，避免「没改也报冲突」；</li>
 *   <li>{@code row_count} 是冗余列，从 payload 里数出来的，只供列表/统计用，不参与校验；</li>
 *   <li>本表无 del_flag —— 表格是册子的从属内容，册子删了自然该没，不做软删。</li>
 * </ol>
 *
 * <p>本表<b>不参与</b>四图渲染、三张清单、驾驶舱统计与评分规则（那些仍读老表），
 * 是否接入是下一轮的事，见 {@code FillCheckEngine} 里的「让位」注释。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图/岗位图表格填报")
@TableName("fill_chart_sheet")
public class FillChartSheet extends BaseEntity
{
    /** 表格ID */
    @Schema(description = "表格ID", example = "1")
    @TableId(value = "sheet_id", type = IdType.AUTO)
    private Long sheetId;

    /** 册子ID（隔离键，同时决定了「批次 × 专业」） */
    @Schema(description = "册子ID（隔离键，册子本身即「批次 × 专业」）", example = "1")
    private Long submissionId;

    /** 表格类型：industry=产业图 / post=岗位图 */
    @Schema(description = "表格类型：industry=产业图 / post=岗位图", example = "industry")
    private String sheetType;

    /** 整张表的 JSON（列定义 + 行数据 + 单元格附件） */
    @Schema(description = "整张表的 JSON：{columns:[],rows:[{rowId,stage,name,cells:{...}}]}", example = "{\"columns\":[],\"rows\":[]}")
    private String payloadJson;

    /** 行数（从 payload 冗余，仅供列表/统计） */
    @Schema(description = "行数（从 payload.rows 长度冗余，仅供列表/统计）", example = "5")
    private Integer rowCount;

    /** 内容摘要 sha256(payload_json)，用于「内容没变则短路」 */
    @Schema(description = "内容摘要 sha256(payload_json)，内容未变时短路返回、不推进版本号", example = "9f2c...")
    private String payloadHash;

    /** 乐观锁版本（首次保存为 1，每成功保存一次 +1） */
    @Schema(description = "乐观锁版本（首次保存为 1，每成功保存一次 +1）", example = "3")
    private Integer version;
}
