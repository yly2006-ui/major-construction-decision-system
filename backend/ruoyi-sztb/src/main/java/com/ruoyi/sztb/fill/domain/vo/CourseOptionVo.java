package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 课程下拉项视图对象（模块 04 填报选项）
 *
 * 三级映射选课从这里取。courseCode 在导入时可能为空串（''=导入时未带编码），
 * 前端不要把空串当「未选择」——唯一判据是 courseId。
 * <p>
 * 注意：courseId=0 是「暂无对应课程」的哨兵值，<b>服务层已把它作为返回值的固定第一项</b>
 * （见 {@code IPostCourseMapService#courseOptions}），前端不必自己追加，但也不能过滤掉。
 * 判空一律以 courseId 为准——0 是合法值，且在 JS 里是假值，别用真值判断。
 * 另外列表/详情里的 courseId=0 行，courseName 返回的是 null 而不是这句文案，
 * 单元格要显示「暂无对应课程」得由前端按 0 判断。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "课程下拉项")
public class CourseOptionVo
{
    /** 课程ID */
    @Schema(description = "课程ID", example = "1")
    private Long courseId;

    /** 课程名称 */
    @Schema(description = "课程名称", example = "数据结构")
    private String courseName;

    /** 课程编码 */
    @Schema(description = "课程编码（''=导入时未带编码，判空请以 courseId 为准）", example = "CO-001")
    private String courseCode;

    /** 课程类型 dict: eval_course_type */
    @Schema(description = "课程类型，字典 eval_course_type：通识 / 学科基础 / 专业核心 / 实践", example = "core")
    private String courseType;
}
