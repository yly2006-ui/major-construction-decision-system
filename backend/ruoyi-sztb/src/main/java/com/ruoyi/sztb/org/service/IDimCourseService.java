package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimCourseCreate;
import com.ruoyi.sztb.org.domain.query.DimCourseQuery;
import com.ruoyi.sztb.org.domain.update.DimCourseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCourseVo;

/**
 * 课程主数据服务（模块 01，T01-1）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 事务约定：create / updateCourse / deleteCourse 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimCourseService {

    /**
     * 查询课程列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（courseCode/courseName 模糊，majorId/courseType/courseLevel/sourceType/status 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimCourseVo> pageQuery(DimCourseQuery query);

    /**
     * 按ID查询课程详情
     *
     * @param courseId 课程ID
     * @return 课程视图对象
     */
    R<DimCourseVo> detail(Long courseId);

    /**
     * 新增课程
     *
     * majorId 留空按校级公共课（0）处理；「专业+课程编码」联合唯一（uk_course_major_code）。
     *
     * @param create 课程新增参数
     * @return 操作结果
     */
    R<?> create(DimCourseCreate create);

    /**
     * 修改课程（课程编码不可修改）
     *
     * 仅更新传入的字段，未传字段保持原值；delFlag 不通过本接口改动。
     *
     * @param update 课程更新参数
     * @return 操作结果
     */
    R<?> updateCourse(DimCourseUpdate update);

    /**
     * 删除课程（逻辑删除，del_flag=2）
     *
     * 课程被三维映射引用时不允许删除。
     *
     * @param courseId 课程ID
     * @return 操作结果
     */
    R<?> deleteCourse(Long courseId);
}
