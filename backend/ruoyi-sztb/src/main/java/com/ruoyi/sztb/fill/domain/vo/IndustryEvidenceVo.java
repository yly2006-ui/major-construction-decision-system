package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 产业图链上证据企业视图对象（模块 04 / T04-2，展示用，不含审计字段）
 *
 * entName 与 entRoleLabel 均为<b>派生字段，由服务层回填</b>：
 * 企业名要 join dim_sample_enterprise，角色标签要查 eval_ent_attr 字典。
 * 实体里只存了 entId 与 entRole 码，不带任何名称。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图链上证据企业视图对象")
public class IndustryEvidenceVo
{
    /** 证据行ID */
    @Schema(description = "证据行ID", example = "1")
    private Long evidenceId;

    /** 产业图挂接行ID */
    @Schema(description = "产业图挂接行ID（fill_industry_map.map_id，归属看它）", example = "1")
    private Long mapId;

    /** 证据企业ID */
    @Schema(description = "证据企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;

    /** 企业名称（由服务层回填） */
    @Schema(description = "企业名称（由服务层回填）", example = "某某科技有限公司")
    private String entName;

    /** 企业在本链中的角色 dict: eval_ent_attr */
    @Schema(description = "企业在本链中的角色，字典 eval_ent_attr：dragon链上龙头 / "
            + "dragon_support龙头配套 / normal一般", example = "dragon")
    private String entRole;

    /** 企业角色中文标签（由服务层回填） */
    @Schema(description = "企业角色中文标签（由服务层按字典回填，前端直接展示）", example = "链上龙头")
    private String entRoleLabel;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）")
    private Long fileId;

    /** 佐证访问地址（冗余） */
    @Schema(description = "佐证访问地址（冗余，便于只读预览）")
    private String fileUrl;
}
