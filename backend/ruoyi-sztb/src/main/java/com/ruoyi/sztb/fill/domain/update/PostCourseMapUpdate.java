package com.ruoyi.sztb.fill.domain.update;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 岗位→能力点→课程三级映射更新参数（模块 04 / T04-5）
 *
 * 只传需要变更的字段，未传字段保持原值。审计字段由 SztbMetaObjectHandler 自动填充。
 * <p>
 * submissionId / postId 不在本参数中：(post_id, cap_id, course_id) 是唯一键，
 * 换岗位或换册子都是换归属，应删旧增新。isGapFlag 是派生列，由 supportLevel 驱动，不接受直改。
 * <p>
 * <b>courseId 传 0 表示「暂无对应课程」</b>，不要传 null——库中该列 NOT NULL DEFAULT 0，
 * 唯一键依赖哨兵值生效（MySQL 唯一索引不约束 NULL）。
 *
 * @author ocy
 */
@Data
@Schema(description = "三级映射更新参数")
public class PostCourseMapUpdate
{
    /** 映射行ID */
    @NotNull(message = "映射行ID不能为空")
    @Schema(description = "映射行ID（fill_post_course_map.map_id）", example = "1")
    private Long mapId;

    /** 能力点ID */
    @Schema(description = "能力点ID（dim_capability_point.cap_id）", example = "1")
    private Long capId;

    /** 能力点名称快照 */
    @Size(max = 150, message = "能力点名称快照长度不能超过 150 个字符")
    @Schema(description = "能力点名称快照（专业自填时留痕）")
    private String capNameSnap;

    /** 课程ID（0=暂无对应课程） */
    @Schema(description = "课程ID（dim_course.course_id；0=暂无对应课程，支撑程度=缺时允许填 0）", example = "1")
    private Long courseId;

    /** 课程名称快照 */
    @Size(max = 150, message = "课程名称快照长度不能超过 150 个字符")
    @Schema(description = "课程名称快照")
    private String courseNameSnap;

    /** 支撑程度 dict: fill_support_level */
    @Size(max = 8, message = "支撑程度长度不能超过 8 个字符")
    @Schema(description = "支撑程度，字典 fill_support_level：strong强 / medium中 / gap缺", example = "strong")
    private String supportLevel;

    /** 缺口动作（支撑=缺时必填） */
    @Size(max = 500, message = "缺口动作长度不能超过 500 个字符")
    @Schema(description = "缺口动作（支撑程度=gap 时必填，本处只卡长度，必填关系在提交校验里判）")
    private String gapAction;

    /** 排序号 */
    @Schema(description = "排序号（同岗位下的展示顺序）", example = "1")
    private Integer seqNo;
}
