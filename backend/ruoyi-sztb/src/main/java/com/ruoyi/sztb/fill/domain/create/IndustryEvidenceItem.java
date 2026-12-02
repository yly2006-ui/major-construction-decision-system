package com.ruoyi.sztb.fill.domain.create;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 链上证据企业条目（产业图同步保存用，模块 04 / T04-2）
 *
 * <p>与 {@link IndustryEvidenceCreate} 的区别只有一点：<b>没有 mapId</b>。
 * 同步保存时挂接行还没落库、拿不到 mapId，mapId 由服务端在插完挂接行后统一回填，
 * 前端传了也会被忽略——这也是不能直接复用 {@code IndustryEvidenceCreate} 的原因
 * （那个 DTO 的 mapId 带 {@code @NotNull}）。
 *
 * <p>本表 (map_id, ent_id) 唯一，同一家企业在本清单里只能出现一次。
 *
 * @author ocy
 */
@Data
@Schema(description = "链上证据企业条目（同步保存用，不含 mapId——由服务端回填）")
public class IndustryEvidenceItem
{
    /** 证据企业ID */
    @NotNull(message = "证据企业不能为空")
    @Schema(description = "证据企业ID（dim_sample_enterprise.ent_id，须从企业库选，且已挂在本链上）", example = "1")
    private Long entId;

    /** 企业在本链中的角色 dict: eval_ent_attr；修改时留空表示沿用原角色 */
    @Size(max = 20, message = "企业角色长度不能超过 20 个字符")
    @Schema(description = "企业在本链中的角色，字典 eval_ent_attr：dragon链上龙头 / "
            + "dragon_support龙头配套 / normal一般。修改场景留空表示沿用原角色，不会被清空", example = "dragon")
    private String entRole;

    /** 佐证附件ID（保存时一般还没有，附件在保存后按 evidenceId 上传） */
    @Schema(description = "佐证附件ID（biz_file.file_id）。保存时通常为空，佐证材料在保存拿到 evidenceId 后再上传")
    private Long fileId;

    /** 佐证访问地址（冗余） */
    @Size(max = 500, message = "佐证访问地址长度不能超过 500 个字符")
    @Schema(description = "佐证访问地址（冗余，便于只读预览）")
    private String fileUrl;
}
