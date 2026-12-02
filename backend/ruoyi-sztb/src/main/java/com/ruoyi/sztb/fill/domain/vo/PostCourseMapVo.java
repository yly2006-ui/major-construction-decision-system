package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位→能力点→课程三级映射视图对象（模块 04 / T04-5，展示用，不含审计字段）
 *
 * capName / courseName / supportLevelLabel 均为<b>派生字段，由服务层回填</b>
 * （join 能力点库、课程库 + 查 fill_support_level 字典）。
 * <p>
 * 三个名字字段要分清：
 * capName / courseName 是主数据<b>当前</b>名称；
 * capNameSnap / courseNameSnap 是<b>落库当时的快照</b>——能力点允许专业自填、课程可能被改名，
 * 展示优先用主数据名、快照缺失（如能力点已被删）时回退到快照，这样才能解释历史册子里的旧名。
 * <p>
 * courseName 为空且 courseId=0 时表示「暂无对应课程」，此时 supportLevel 通常为 gap。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "三级映射视图对象")
public class PostCourseMapVo
{
    /** 映射行ID */
    @Schema(description = "映射行ID", example = "1")
    private Long mapId;

    /** 册子ID */
    @Schema(description = "册子ID（冗余，便于按专业整体查询/导出）", example = "1")
    private Long submissionId;

    /** 岗位行ID */
    @Schema(description = "岗位行ID（fill_post_map.post_id）", example = "1")
    private Long postId;

    /** 能力点ID */
    @Schema(description = "能力点ID（dim_capability_point.cap_id）", example = "1")
    private Long capId;

    /** 能力点名称（由服务层回填） */
    @Schema(description = "能力点名称（由服务层 join 能力点库回填，取当前名）", example = "系统架构设计能力")
    private String capName;

    /** 能力点名称快照 */
    @Schema(description = "能力点名称快照（落库当时留痕，专业自填时尤其重要）")
    private String capNameSnap;

    /** 课程ID（0=暂无对应课程） */
    @Schema(description = "课程ID（dim_course.course_id；0=暂无对应课程，支撑程度=缺时允许填 0）", example = "1")
    private Long courseId;

    /** 课程名称（由服务层回填） */
    @Schema(description = "课程名称（由服务层 join 课程库回填；courseId=0 时为空）", example = "数据结构")
    private String courseName;

    /** 课程名称快照 */
    @Schema(description = "课程名称快照（落库当时留痕，课程改名后回退展示用）")
    private String courseNameSnap;

    /** 支撑程度 dict: fill_support_level */
    @Schema(description = "支撑程度，字典 fill_support_level：strong强 / medium中 / gap缺", example = "strong")
    private String supportLevel;

    /** 支撑程度中文标签（由服务层回填） */
    @Schema(description = "支撑程度中文标签（由服务层按字典回填，前端直接展示）", example = "强")
    private String supportLevelLabel;

    /** 缺口动作（支撑=缺时必填） */
    @Schema(description = "缺口动作（支撑程度=gap 时必填）")
    private String gapAction;

    /** 是否缺口（1是，派生列） */
    @Schema(description = "是否缺口（1是，派生列：支撑程度=gap 时置 1，自动汇入能力表课程维度）", example = "0")
    private String isGapFlag;

    /** 排序号 */
    @Schema(description = "排序号（同岗位下的展示顺序）", example = "1")
    private Integer seqNo;
}
