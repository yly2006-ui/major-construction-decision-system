package com.ruoyi.sztb.imp.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入指标明细对象 imp_row_data（模块 03 / T03-3、BR-DQ-01）
 *
 * 长表存储：一行 = 一个指标值，靠 (指标 × 年份 × 维度) 三个坐标撑起招生 5 年 /
 * 就业 3 年的趋势图，不需要为每年每指标加列。P07 招生图、P08 就业图从这里取数。
 *
 * 约束：
 * 1. uk_imp_row (import_id, major_id, indicator_id, data_year, dim_key) 是
 *    BR-DQ-02「不覆盖既有数据」的兜底：服务层先查重、查不到才插，
 *    并发下由该唯一键拦住后落库的那一条；
 * 2. indicator_id 是 NOT NULL DEFAULT 0，**0 表示未识别指标**。表注释原文写明
 *    「导入校验应拦截」，所以校验不通过的行走 imp_error_row、不落本表，
 *    正常导入路径上不会出现 0；
 * 3. 本表**没有 del_flag 列** —— 导入行带 source_row_no 可回溯到源文件行号，
 *    是证据链的一部分，不软删。
 *
 * 本表**不继承 BaseEntity** —— 它有 create_by / create_time / update_by / update_time
 * 四个审计列，但**没有 remark 列**（同 imp_error_row 的情况，见
 * sql/sztb-schema-m03-imp-ref.sql）。BaseEntity 的 remark 没有 @TableField(exist = false)，
 * 继承会让 MyBatis-Plus 把它拼进 SELECT 列表，查询直接报 Unknown column 'remark'。
 * 四个审计字段因此在本类声明并带填充注解，仍由 SztbMetaObjectHandler 自动填充
 * （与 DimEnterpriseChain / ImpErrorRow 同一做法）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入指标明细")
@TableName("imp_row_data")
public class ImpRowData
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 导入批次ID */
    @Schema(description = "导入批次ID（imp_batch.import_id）", example = "1")
    private Long importId;

    /** 专业ID */
    @Schema(description = "专业ID（org_major.major_id）；按专业编码匹配成功后写入", example = "1")
    private Long majorId;

    /** 指标ID */
    @Schema(description = "指标ID（dim_indicator.indicator_id）；0 表示未识别指标，正常导入路径上不会出现", example = "8009")
    private Long indicatorId;

    /** 指标编码（冗余） */
    @Schema(description = "指标编码（冗余自 dim_indicator，便于离线核对）", example = "enroll.completeRate")
    private String indicatorCode;

    /** 数据年份 */
    @Schema(description = "数据年份；招生为自然年、就业为毕业年（BR-GEN-01/02 的 5 年 / 3 年趋势轴）", example = "2025")
    private Integer dataYear;

    /** 维度细分键 */
    @Schema(description = "维度细分键（如就业去向结构中的单位类型），无则空串（服务端写 ''，不写 null）", example = "")
    private String dimKey;

    /** 数值 */
    @Schema(description = "数值；与 valueText 至少填一个", example = "98.500000")
    private BigDecimal valueNum;

    /** 文本值 */
    @Schema(description = "文本值（口径备注等非数值场景）", example = "")
    private String valueText;

    /** 对标值（省均等） */
    @Schema(description = "对标值（省均等），就业图对标注明的来源值", example = "95.200000")
    private BigDecimal compareValue;

    /** 对标值来源年份 */
    @Schema(description = "对标值来源年份（BR-GEN-02 要求必须注明来源年份）", example = "2025")
    private Integer compareYear;

    /** 数据质量标签 dict: eval_quality_tag */
    @Schema(description = "数据质量标签，字典 eval_quality_tag：auto_verified系统直取已校验 / manual人工填报 / suspect存疑待核（BR-GEN-04）", example = "auto_verified")
    private String qualityTag;

    /** 行状态 dict: eval_row_status */
    @Schema(description = "行状态，字典 eval_row_status：ok通过 / fail失败；本表只存 ok", example = "ok")
    private String rowStatus;

    /** 失败原因 */
    @Schema(description = "失败原因；本表只存通过行，故恒为 null（失败原因见 imp_error_row）")
    private String failReason;

    /** 源文件行号（溯源） */
    @Schema(description = "源文件行号（含表头的物理行号，用于回溯）", example = "12")
    private Integer sourceRowNo;

    /** 创建者（存登录名 user_name，不是 user_id） */
    @Schema(description = "创建者（存登录名 user_name，不是 user_id）", example = "admin")
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @Schema(description = "创建时间", example = "2026-09-26 10:59:00")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /** 更新者（存登录名 user_name，不是 user_id） */
    @Schema(description = "更新者（存登录名 user_name，不是 user_id）", example = "admin")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @Schema(description = "更新时间", example = "2026-09-26 10:59:00")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;
}
