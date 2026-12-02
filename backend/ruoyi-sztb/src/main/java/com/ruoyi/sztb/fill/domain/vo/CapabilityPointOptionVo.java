package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力点下拉项视图对象（模块 04 填报选项）
 *
 * 1.0 的能力点库不做校级预置，由专业负责人在填报时自主新增（source_type=manual），
 * 所以这个下拉是「本专业已有的能力点 + 新增入口」，不是一份全校统一的受控词表。
 * <p>
 * capType 下发是为了让三级映射的表单能把知识/技能/素养分列展示——
 * 产业图「知识模块 / 技能模块」两列就是按它分开的。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力点下拉项")
public class CapabilityPointOptionVo
{
    /** 能力点ID */
    @Schema(description = "能力点ID", example = "1")
    private Long capId;

    /** 能力点名称 */
    @Schema(description = "能力点名称", example = "系统架构设计能力")
    private String capName;

    /** 能力类型 dict: eval_cap_type */
    @Schema(description = "能力类型，字典 eval_cap_type：知识 / 技能 / 素养", example = "skill")
    private String capType;
}
