package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 账号绑定学院 入参
 *
 * <p><b>刻意只有 collegeId 一个字段</b>：部门不收（由 {@code org_college.dept_id} 反推，
 * 前端别传、传了也不读），用户ID走路径变量不收在 body 里。
 *
 * <p>「部门由学院反推」是本接口的核心约定：学院档案里的 {@code dept_id} 是现成的映射，
 * 让前端各传各的必然漂移 —— 库里已有先例（账号 239 业务绑学院 2、部门却挂在根节点 100）。
 *
 * <p>首绑与改绑是同一个接口——{@code sys_user_ext.user_id} 是主键，天然 upsert。
 *
 * @author ocy
 */
@Schema(description = "账号绑定学院（学院管理员）")
@Getter
@Setter
@NoArgsConstructor
public class UserCollegeBindBo
{
    @Schema(description = "学院ID（org_college.college_id，必须存在且未删除）", example = "1",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "学院ID不能为空")
    private Long collegeId;
}
