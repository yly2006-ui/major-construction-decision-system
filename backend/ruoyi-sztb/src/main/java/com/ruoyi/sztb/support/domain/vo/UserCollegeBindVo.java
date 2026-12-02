package com.ruoyi.sztb.support.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 账号绑定学院 出参
 *
 * <p>回显绑定后的最终状态，供前端在绑定成功后直接刷新表单。
 * 比绑专业多带 {@code deptId} / {@code deptName}：本接口是**唯一**写部门的入口，
 * 前端要拿它把「部门」那一格回填并置灰。
 *
 * @author ocy
 */
@Schema(description = "账号绑定学院·绑定结果")
@Getter
@Setter
@NoArgsConstructor
public class UserCollegeBindVo
{
    @Schema(description = "用户ID（sys_user.user_id）", example = "223")
    private Long userId;

    @Schema(description = "登录账号（sys_user.user_name）", example = "college4")
    private String userName;

    @Schema(description = "显示名（nick_name，为空时回落 user_name）", example = "李四")
    private String displayName;

    @Schema(description = "绑定学院ID（org_college.college_id）", example = "4")
    private Long collegeId;

    @Schema(description = "学院名称（仅展示用）", example = "人工智能学院")
    private String collegeName;

    @Schema(description = "联动写入的若依部门ID（sys_user.dept_id，由学院反推）", example = "203")
    private Long deptId;

    @Schema(description = "部门名称（仅展示用）", example = "人工智能学院")
    private String deptName;

    @Schema(description = "本次是否新建了绑定（false = 改绑或重复绑定，绑定行本已存在）", example = "true")
    private Boolean firstBind;

    /**
     * 本次解绑是否真的产生了变更（仅 college-unbind 出参使用；bind 恒为 null）
     *
     * <p>false = 幂等重放：该账号本就没有学院绑定、角色也已回收，什么都没动。
     * 与 bind 的 {@code firstBind} 同一个设计意图：让调用方能区分「动了库」与「没动库」。
     */
    @Schema(description = "（仅解绑接口）本次是否真的解除了一点东西；false = 幂等重放，账号本就未绑定",
            example = "true")
    private Boolean unbound;
}
