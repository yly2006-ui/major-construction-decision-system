package com.ruoyi.sztb.support.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 账号绑定专业 出参
 *
 * <p>回显绑定后的最终状态，供前端在绑定成功后直接刷新表单
 * （尤其是<b>学院</b>：前端不让选，绑完拿这个值置灰展示）。
 *
 * @author ocy
 */
@Schema(description = "账号绑定专业·绑定结果")
@Getter
@Setter
@NoArgsConstructor
public class UserMajorBindVo
{
    @Schema(description = "用户ID（sys_user.user_id）", example = "203")
    private Long userId;

    @Schema(description = "登录账号（sys_user.user_name）", example = "major01")
    private String userName;

    @Schema(description = "显示名（nick_name，为空时回落 user_name）", example = "黄志强")
    private String displayName;

    @Schema(description = "绑定专业ID（org_major.major_id）", example = "1")
    private Long majorId;

    @Schema(description = "专业名称（仅展示用）", example = "计算机科学与技术")
    private String majorName;

    @Schema(description = "反推的学院ID（org_college.college_id）", example = "1")
    private Long collegeId;

    @Schema(description = "学院名称（仅展示用）", example = "计算机与信息工程学院")
    private String collegeName;

    @Schema(description = "本次是否新建了绑定（false = 改绑或重复绑定，绑定行本已存在）", example = "true")
    private Boolean firstBind;
}
