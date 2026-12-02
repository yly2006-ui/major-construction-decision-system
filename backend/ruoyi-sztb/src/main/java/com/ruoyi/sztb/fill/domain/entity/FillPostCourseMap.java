package com.ruoyi.sztb.fill.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 岗位→能力点→课程三级映射对象 fill_post_course_map（模块 04 / T04-5）
 *
 * 这是产业图「知识模块 / 技能模块 / 核心课程」三列的落点：
 * 能力点区分知识/技能（dim_capability_point.cap_type），课程是第三级。
 *
 * 约束：
 * 1. (post_id, cap_id, course_id) 唯一（uk_fpcm_post_cap_course）——同一岗位下
 *    能力点-课程组合唯一；
 * 2. <b>course_id 是 NOT NULL DEFAULT 0，0 表示「暂无对应课程」</b>。
 *    原设计允许可空，但可空会让唯一键对 NULL 行失效（MySQL 唯一索引不约束 NULL），
 *    故改为 NOT NULL + 0 哨兵。因此<b>入参不要用 null 表达「暂无课程」，要用 0</b>，
 *    前端下拉也必须给 value=0 的选项；
 * 3. support_level 字典 fill_support_level（strong强 / medium中 / gap缺），
 *    支撑=gap 时 gap_action（缺口动作）必填；
 * 4. is_gap_flag 是派生列，「缺口」自动汇入能力表课程维度；
 * 5. cap_name_snap / course_name_snap 是名称快照——能力点允许专业自填，快照留痕；
 * 6. 本表无 del_flag。
 *
 * 注：B 线课程/能力点删除守卫会 count 本表（只读），删本表行会解开守卫，属预期行为。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "岗位→能力点→课程三级映射")
@TableName("fill_post_course_map")
public class FillPostCourseMap extends BaseEntity
{
    /** 三维映射中间表ID */
    @Schema(description = "主键ID（三维映射独立中间表，见待确认清单 Q-21）", example = "1")
    @TableId(value = "map_id", type = IdType.AUTO)
    private Long mapId;

    /** 册子ID（冗余，便于按专业整体查询/导出） */
    @Schema(description = "册子ID（冗余，便于按专业整体查询/导出）", example = "1")
    private Long submissionId;

    /** 岗位行ID */
    @Schema(description = "岗位行ID（fill_post_map.post_id）", example = "1")
    private Long postId;

    /** 能力点ID */
    @Schema(description = "能力点ID（dim_capability_point.cap_id，能力点允许专业自填 source_type=manual）", example = "1")
    private Long capId;

    /** 能力点名称快照 */
    @Schema(description = "能力点名称快照（专业自填时留痕）")
    private String capNameSnap;

    /** 课程ID（0=暂无对应课程） */
    @Schema(description = "课程ID（dim_course.course_id；0=暂无对应课程，支撑程度=缺时允许填 0）", example = "1")
    private Long courseId;

    /** 课程名称快照 */
    @Schema(description = "课程名称快照")
    private String courseNameSnap;

    /** 支撑程度 dict: fill_support_level */
    @Schema(description = "支撑程度，字典 fill_support_level：strong强 / medium中 / gap缺", example = "strong")
    private String supportLevel;

    /** 缺口动作（支撑=缺时必填） */
    @Schema(description = "缺口动作（主观填，支撑程度=gap 时必填）")
    private String gapAction;

    /** 是否缺口（1是，派生列，汇入能力表课程维度） */
    @Schema(description = "是否缺口（1是，派生列，支撑程度=gap 时置 1）", example = "0")
    private String isGapFlag;

    /** 排序号 */
    @Schema(description = "排序号", example = "1")
    private Integer seqNo;
}
