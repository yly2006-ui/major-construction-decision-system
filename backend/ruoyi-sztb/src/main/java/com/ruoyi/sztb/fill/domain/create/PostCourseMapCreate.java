package com.ruoyi.sztb.fill.domain.create;

import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 岗位→能力点→课程三级映射新增参数（模块 04 / T04-5）
 *
 * 主键 mapId 自增，不由前端传入；审计字段由 SztbMetaObjectHandler 自动填充，故本参数均不含。
 * <p>
 * <b>courseId 用 0 而不是 null 表示「暂无对应课程」</b>：库中该列是 NOT NULL DEFAULT 0，
 * 因为可空会让唯一键 (post_id, cap_id, course_id) 对 NULL 行失效（MySQL 唯一索引不约束 NULL）。
 * 前端下拉也必须给 value=0 的选项。
 * <p>
 * isGapFlag 是派生列（supportLevel=gap 时置 1），不在此参数中。
 *
 * @author ocy
 */
@Data
@Schema(description = "三级映射新增参数")
public class PostCourseMapCreate
{
    /** 册子ID（冗余，便于按专业整体查询/导出） */
    @NotNull(message = "册子ID不能为空")
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 岗位行ID */
    @NotNull(message = "岗位不能为空")
    @Schema(description = "岗位行ID（fill_post_map.post_id）", example = "1")
    private Long postId;

    /** 能力点ID */
    @NotNull(message = "能力点不能为空")
    @Schema(description = "能力点ID（dim_capability_point.cap_id，能力点允许专业自填 source_type=manual）", example = "1")
    private Long capId;

    /** 能力点名称快照 */
    @Size(max = 150, message = "能力点名称快照长度不能超过 150 个字符")
    @Schema(description = "能力点名称快照（专业自填时留痕）")
    private String capNameSnap;

    /** 课程ID（0=暂无对应课程） */
    @NotNull(message = "课程不能为空，暂无对应课程请传 0")
    @Schema(description = "课程ID（dim_course.course_id；0=暂无对应课程，支撑程度=缺时允许填 0）", example = "1")
    private Long courseId;

    /** 课程名称快照 */
    @Size(max = 150, message = "课程名称快照长度不能超过 150 个字符")
    @Schema(description = "课程名称快照")
    private String courseNameSnap;

    /** 支撑程度 dict: fill_support_level */
    @NotBlank(message = "支撑程度不能为空")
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
