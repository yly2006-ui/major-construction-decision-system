package com.ruoyi.sztb.fill.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 产业图链上证据企业更新参数（模块 04 / T04-2）
 *
 * 只传需要变更的字段，未传字段保持原值。审计字段由 SztbMetaObjectHandler 自动填充。
 * <p>
 * mapId / entId 不在本参数中：本行内容只有「角色 + 佐证」两个可变项，
 * 换企业等于删旧增新（(map_id, ent_id) 唯一），换链更是要动隔离键，都不该走 update。
 * 改完 entRole 后是否需要重算父行 evidence_ok_flag（含龙头/配套 ≥1），由服务层负责。
 *
 * @author ocy
 */
@Data
@Schema(description = "产业图链上证据企业更新参数")
public class IndustryEvidenceUpdate
{
    /** 证据行ID */
    @NotNull(message = "证据行ID不能为空")
    @Schema(description = "证据行ID（fill_industry_evidence.evidence_id）", example = "1")
    private Long evidenceId;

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
