package com.ruoyi.sztb.fill.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.fill.domain.create.PostCourseMapCreate;
import com.ruoyi.sztb.fill.domain.query.PostCourseMapQuery;
import com.ruoyi.sztb.fill.domain.update.PostCourseMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.CapabilityPointOptionVo;
import com.ruoyi.sztb.fill.domain.vo.CourseOptionVo;
import com.ruoyi.sztb.fill.domain.vo.PostCourseMapVo;

/**
 * 岗位→能力点→课程三级映射服务（模块 04 / T04-5）
 *
 * <p>这是「知识模块 / 技能模块 / 核心课程」三列的落点：能力点用
 * {@code dim_capability_point.cap_type} 区分知识/技能，课程是第三级。
 *
 * <p><b>支撑程度为「缺」时缺口动作用必填</b>（BR-FILL-03），且 {@code is_gap_flag}
 * 由服务层按支撑程度回填，不接受前端传入——这个标记会汇入能力表课程维度，
 * 让前端能改等于让填报结果可被伪造。
 *
 * <p><b>course_id 用 0 表示「暂无对应课程」而不是 null</b>：库里该列是
 * NOT NULL DEFAULT 0，原设计允许可空会让唯一键 {@code (post_id, cap_id, course_id)}
 * 对 NULL 行失效（MySQL 唯一索引不约束 NULL，同一组合能插无限行）。
 * 因此本服务与下拉选项都遵守 0 哨兵约定。
 *
 * @author ocy
 */
public interface IPostCourseMapService
{
    /**
     * 查询三级映射
     *
     * @param query 查询条件
     * @return 分页列表
     */
    TableDataInfo<PostCourseMapVo> pageQuery(PostCourseMapQuery query);

    /**
     * 三级映射详情
     *
     * @param mapId 映射行ID
     * @return 映射行
     */
    R<PostCourseMapVo> detail(Long mapId);

    /**
     * 新增映射行
     *
     * <p>校验：岗位必须属于该册子、能力点必须存在、课程必须存在（{@code courseId=0} 除外）、
     * 支撑程度须命中字典、支撑程度为 gap 时缺口动作必填、同一岗位下
     * {@code (cap_id, course_id)} 组合不能重复。
     *
     * @param create 新增入参
     * @return 操作结果
     */
    R<?> create(PostCourseMapCreate create);

    /**
     * 修改映射行
     *
     * @param update 修改入参
     * @return 操作结果
     */
    R<?> updateMap(PostCourseMapUpdate update);

    /**
     * 删除映射行
     *
     * @param mapIds 映射行ID集合
     * @return 操作结果
     */
    R<?> remove(List<Long> mapIds);

    /**
     * 能力点下拉选项（按专业过滤，含专业自填的能力点）
     *
     * @param majorId 专业ID
     * @return 能力点选项
     */
    R<List<CapabilityPointOptionVo>> capabilityPointOptions(Long majorId);

    /**
     * 课程下拉选项
     *
     * <p><b>返回值的第一项固定是 {@code {courseId: 0, courseName: "暂无对应课程"}}</b>，
     * 让前端能表达「支撑程度为缺、暂时没有对应课程」这种真实情况。
     *
     * @param majorId 专业ID
     * @return 课程选项，含 0 哨兵项
     */
    R<List<CourseOptionVo>> courseOptions(Long majorId);
}
