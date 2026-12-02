package com.ruoyi.sztb.fill.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 产业图链上证据企业新增参数（模块 04 / T04-2）
 *
 * 主键 evidenceId 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * <p>
 * 本表没有 submission_id，(mapId, entId) 唯一——服务层须先校验 mapId 属于当前册子，
 * 否则会把证据挂到别的专业的链上。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业图链上证据企业新增参数")
public class IndustryEvidenceCreate
{
    /** 产业图挂接行ID */
    @NotNull(message = "产业图挂接行不能为空")
    @Schema(description = "产业图挂接行ID（fill_industry_map.map_id，须属于当前册子）", example = "1")
    private Long mapId;

    /** 证据企业ID */
    @NotNull(message = "证据企业不能为空")
    @Schema(description = "证据企业ID（dim_sample_enterprise.ent_id，须从企业库选）", example = "1")
    private Long entId;

    /** 企业在本链中的角色 dict: eval_ent_attr */
    @Size(max = 20, message = "企业角色长度不能超过 20 个字符")
    @Schema(description = "企业在本链中的角色，字典 eval_ent_attr：dragon链上龙头 / "
            + "dragon_support龙头配套 / normal一般", example = "dragon")
    private String entRole;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）")
    private Long fileId;

    /** 佐证访问地址（冗余） */
    @Size(max = 500, message = "佐证访问地址长度不能超过 500 个字符")
    @Schema(description = "佐证访问地址（冗余，便于只读预览）")
    private String fileUrl;
}
