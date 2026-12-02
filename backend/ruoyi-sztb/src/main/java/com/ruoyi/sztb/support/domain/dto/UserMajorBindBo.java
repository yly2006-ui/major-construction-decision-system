package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 账号绑定专业 入参
 *
 * <p><b>刻意只有 majorId 一个字段</b>：学院不收（由 {@code org_major.college_id} 反推，
 * 前端别传、传了也不读），用户ID走路径变量不收在 body 里。
 *
 * <p>首绑与改绑是同一个接口——{@code sys_user_ext.user_id} 是主键，天然 upsert。
 *
 * @author ocy
 */
@Schema(description = "账号绑定专业（专业负责人）")
@Getter
@Setter
@NoArgsConstructor
public class UserMajorBindBo
{
    @Schema(description = "专业ID（org_major.major_id，必须存在且未删除）", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "专业ID不能为空")
    private Long majorId;
}
