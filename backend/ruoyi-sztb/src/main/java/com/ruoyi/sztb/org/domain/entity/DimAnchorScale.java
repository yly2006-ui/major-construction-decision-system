package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 锚点评级量表对象 dim_anchor_scale（模块 01 / T01-7、BR-DICT-05）
 *
 * 五维（师资/课程/实训/企业合作/成本）× 五档（1-5）的锚点行为量表，
 * 能力表自评与专家校评共用同一张量表。
 *
 * 约束：
 * 1. uk_scale_ver_dim_level(scale_version, dim_code, anchor_level) 三元唯一；
 * 2. 版本化：新增档位 = 新版本行，不改旧行（历史评分引旧版本，T01-7）；
 * 3. dim_code 字典 eval_ability_dim（faculty师资 course课程 training实训
 *    enterprise企业合作 cost成本）。
 *
 * 本表无 del_flag 列：条目不可删除，仅可停用（status=1）。
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "锚点评级量表（五维×五档，版本化）")
@TableName("dim_anchor_scale")
public class DimAnchorScale extends BaseEntity
{
    /** 自增主键 */
    @Schema(description = "量表条目ID", example = "1")
    @TableId(value = "scale_id", type = IdType.AUTO)
    private Long scaleId;

    /** 量表版本号，如 AS-1.0（版本化，历史评分引旧版本） */
    @Schema(description = "量表版本号，如 AS-1.0（版本化，历史评分引旧版本）", example = "AS-1.0")
    private String scaleVersion;

    /** 维度 dict: eval_ability_dim（faculty师资 course课程 training实训 enterprise企业合作 cost成本） */
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    /** 档位 1-5 */
    @Schema(description = "档位 1-5", example = "5")
    private Integer anchorLevel;

    /** 档位标签，如「国家级团队」 */
    @Schema(description = "档位标签，如「国家级团队」", example = "国家级团队")
    private String levelLabel;

    /** 行为化描述 */
    @Schema(description = "行为化描述", example = "拥有国家级教学团队或国家级人才称号的教师团队")
    private String descriptor;

    /** 数据区间提示，如「≥2 名国家级人才」 */
    @Schema(description = "数据区间提示，如「≥2 名国家级人才」", example = "≥2 名国家级人才")
    private String rangeHint;

    /** 生效日期 */
    @Schema(description = "生效日期", example = "2026-09-01")
    private Date effectiveFrom;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;
}
