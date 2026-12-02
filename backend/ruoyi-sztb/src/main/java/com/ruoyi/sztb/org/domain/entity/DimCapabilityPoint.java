package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力点主数据对象 dim_capability_point（模块 01 / T01-6）
 *
 * 三维映射（岗位→能力点→课程）的中间级。1.0 由专业负责人在填报时自主新增
 * （source_type=manual），不做校级预置。
 *
 * 约束：
 * 1. uk_cap_major_name(major_id, cap_name) 唯一；major_id=0 表示暂未归属专业；
 * 2. cap_type 字典 eval_cap_type（知识/技能/素养）；
 * 3. cap_code 可空（专业自主新增时可不编校码）；
 * 4. 删除为逻辑删除（del_flag=2）。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力点主数据（三维映射的中间级）")
@TableName("dim_capability_point")
public class DimCapabilityPoint extends BaseEntity
{
    /** 能力点ID */
    @Schema(description = "能力点ID", example = "1")
    @TableId(value = "cap_id", type = IdType.AUTO)
    private Long capId;

    /** 能力点编码 */
    @Schema(description = "能力点编码（专业自主新增时可空）", example = "CP-001")
    private String capCode;

    /** 能力点名称 */
    @Schema(description = "能力点名称（同专业内唯一 uk_cap_major_name）", example = "系统架构设计能力")
    private String capName;

    /** 能力类型 dict: eval_cap_type（知识/技能/素养） */
    @Schema(description = "能力类型，字典 eval_cap_type：知识/技能/素养", example = "skill")
    private String capType;

    /** 归属专业（1.0 由专业负责人在填报时自主新增；0=暂未归属） */
    @Schema(description = "归属专业ID（org_major.major_id；0=暂未归属）", example = "1")
    private Long majorId;

    /** 来源 dict: eval_data_source */
    @Schema(description = "来源，字典 eval_data_source（默认 manual，专业自主新增）", example = "manual")
    private String sourceType;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
