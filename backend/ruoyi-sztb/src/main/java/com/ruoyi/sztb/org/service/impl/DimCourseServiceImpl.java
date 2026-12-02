package com.ruoyi.sztb.org.service.impl;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.org.domain.create.DimCourseCreate;
import com.ruoyi.sztb.org.domain.entity.DimCourse;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.domain.query.DimCourseQuery;
import com.ruoyi.sztb.org.domain.update.DimCourseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCourseVo;
import com.ruoyi.sztb.org.mapper.DimCourseMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.org.mapping.DimCourseMapping;
import com.ruoyi.sztb.org.service.IDimCourseService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 课程主数据服务实现
 *
 * 三维映射（岗位→能力点→课程）的第三级，填报时从本库选课（T01-1）。
 *
 * @author ocy
 */
@Service
public class DimCourseServiceImpl implements IDimCourseService {

    private static final Logger log = LoggerFactory.getLogger(DimCourseServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 校级公共课（major_id=0） */
    private static final long MAJOR_ID_COMMON = 0L;

    /** 默认来源：导入 */
    private static final String SOURCE_IMPORT = "import";

    /** 学分下限（decimal(4,1)） */
    private static final BigDecimal CREDIT_MIN = new BigDecimal("0.5");

    /** 学分上限（decimal(4,1)） */
    private static final BigDecimal CREDIT_MAX = new BigDecimal("20.0");

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_COURSE = "dim_course";

    /** 课程名长度上限 */
    private static final int NAME_MAX_LENGTH = 150;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimCourseMapper courseMapper;

    @Autowired
    private OrgMajorMapper majorMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimCourseVo> pageQuery(DimCourseQuery query) {
        LambdaQueryWrapper<DimCourse> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimCourse::getDelFlag, DEL_FLAG_NORMAL);
        lqw.like(StringUtils.isNotEmpty(query.getCourseCode()), DimCourse::getCourseCode, query.getCourseCode());
        lqw.like(StringUtils.isNotEmpty(query.getCourseName()), DimCourse::getCourseName, query.getCourseName());
        lqw.eq(query.getMajorId() != null, DimCourse::getMajorId, query.getMajorId());
        lqw.eq(StringUtils.isNotEmpty(query.getCourseType()), DimCourse::getCourseType, query.getCourseType());
        lqw.eq(StringUtils.isNotEmpty(query.getCourseLevel()), DimCourse::getCourseLevel, query.getCourseLevel());
        lqw.eq(StringUtils.isNotEmpty(query.getSourceType()), DimCourse::getSourceType, query.getSourceType());
        lqw.eq(StringUtils.isNotEmpty(query.getStatus()), DimCourse::getStatus, query.getStatus());
        lqw.orderByDesc(DimCourse::getCourseId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimCourse> list = courseMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimCourseVo> dimCourseVos = DimCourseMapping.INSTANCE.to(list);
        TableDataInfo<DimCourseVo> table = new TableDataInfo<>(dimCourseVos , total);
        return table;
    }

    @Override
    public R<DimCourseVo> detail(Long courseId) {
        if (courseId == null)return R.fail("查询失败，课程ID不能为空");
        DimCourse course = selectExisting(courseId);
        if (course == null)return R.fail("查询失败，没有此课程");
        return R.ok(DimCourseMapping.INSTANCE.to(course));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimCourseCreate create) {
        DimCourse course = DimCourseMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        course.setCourseId(null);
        if (course.getMajorId() == null)course.setMajorId(MAJOR_ID_COMMON);
        course.setCourseCode(StringUtils.trim(course.getCourseCode()));
        if (StringUtils.isEmpty(course.getSourceType()))course.setSourceType(SOURCE_IMPORT);
        if (StringUtils.isEmpty(course.getStatus()))course.setStatus(STATUS_NORMAL);
        course.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateCourse(course);
        if (invalid != null)return R.fail("新增失败，" + invalid);
        // 「专业 + 课程编码」联合唯一（uk_course_major_code）
        if (courseMapper.countByMajorCode(course.getMajorId(), course.getCourseCode()) > 0)
            return R.fail(StringUtils.format("新增失败，该专业下已存在同名课程编码：{}", course.getCourseCode()));

        boolean save = courseMapper.insert(course) > 0;
        if (!save)throw new ServiceException("新增课程失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.COURSE_ADD, BIZ_TYPE_COURSE,
                course.getCourseId(), course.getCourseName(), null, course, false);
        log.info("课程已新增：courseId={}, courseCode={}", course.getCourseId(), course.getCourseCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateCourse(DimCourseUpdate update) {
        DimCourse existing = selectExisting(update.getCourseId());
        if (existing == null)return R.fail("编辑失败，没有此课程");
        // 课程编码不可修改（被三维映射引用）
        if (StringUtils.isNotEmpty(update.getCourseCode())
                && !update.getCourseCode().equals(existing.getCourseCode()))
            return R.fail("编辑失败，课程编码不允许修改，如需变更请新建课程");

        DimCourse course = DimCourseMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值，delFlag 不通过本接口改动（字段不在 Update 中，天然为 null）
        if (StringUtils.isEmpty(course.getCourseName()))course.setCourseName(existing.getCourseName());
        course.setCourseCode(existing.getCourseCode());
        if (course.getMajorId() == null)course.setMajorId(existing.getMajorId());

        String invalid = validateCourse(course);
        if (invalid != null)return R.fail("编辑失败，" + invalid);
        // 专业变更时查重（uk_course_major_code）
        if (!course.getMajorId().equals(existing.getMajorId())
                && courseMapper.countByMajorCode(course.getMajorId(), course.getCourseCode()) > 0)
            return R.fail(StringUtils.format("编辑失败，该专业下已存在同名课程编码：{}", course.getCourseCode()));

        boolean edit = courseMapper.updateById(course) > 0;
        if (!edit)throw new ServiceException("编辑课程失败");

        DimCourse updated = selectExisting(update.getCourseId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.COURSE_EDIT, BIZ_TYPE_COURSE,
                course.getCourseId(), existing.getCourseName(), existing, updated, false);
        log.info("课程已编辑：courseId={}, courseCode={}", course.getCourseId(), course.getCourseCode());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteCourse(Long courseId) {
        DimCourse existing = selectExisting(courseId);
        if (existing == null)return R.fail("删除失败，没有此课程");

        // 防孤儿：课程被三维映射引用时不允许删除
        long mapCount = courseMapper.countCourseMapRef(courseId);
        if (mapCount > 0)
            return R.fail(StringUtils.format("删除失败，该课程被 {} 条三维映射引用，不允许删除", mapCount));

        DimCourse course = new DimCourse();
        course.setCourseId(courseId);
        course.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = courseMapper.updateById(course) > 0;
        if (!remove)throw new ServiceException("删除课程失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.COURSE_DELETE, BIZ_TYPE_COURSE,
                courseId, existing.getCourseName(), existing, null, false);
        log.info("课程已逻辑删除：courseId={}, courseCode={}", courseId, existing.getCourseCode());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询未删除的课程
     *
     * @param courseId 课程ID
     * @return 课程，不存在或已删除返回 null
     */
    private DimCourse selectExisting(Long courseId) {
        if (courseId == null)return null;
        return courseMapper.selectOne(new LambdaQueryWrapper<DimCourse>()
                .eq(DimCourse::getCourseId, courseId)
                .eq(DimCourse::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 课程字段校验
     *
     * 只做与库内数据相关的校验（逻辑外键、字典、数值范围）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param course 课程
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateCourse(DimCourse course) {
        if (StringUtils.isEmpty(course.getCourseName()))return "课程名称不能为空";
        if (course.getCourseName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("课程名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        if (StringUtils.isEmpty(course.getCourseCode()))return "课程编码不能为空（导入模板建议强制带编码）";
        // 逻辑外键：专业可选，填了必须存在（0=校级公共课）
        if (course.getMajorId() != null && course.getMajorId() != MAJOR_ID_COMMON) {
            OrgMajor major = majorMapper.selectById(course.getMajorId());
            if (major == null || !DEL_FLAG_NORMAL.equals(major.getDelFlag()))
                return StringUtils.format("所属专业不存在或已删除：{}", course.getMajorId());
        }
        if (course.getCredit() != null
                && (course.getCredit().compareTo(CREDIT_MIN) < 0 || course.getCredit().compareTo(CREDIT_MAX) > 0))
            return StringUtils.format("学分取值非法：{}（应在 {} ~ {} 之间）", course.getCredit(), CREDIT_MIN, CREDIT_MAX);
        if (StringUtils.isNotEmpty(course.getCourseType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.COURSE_TYPE, course.getCourseType()) == null)
            return StringUtils.format("课程类型非法：{}", course.getCourseType());
        if (StringUtils.isNotEmpty(course.getCourseLevel())
                && sztbDictMapper.existsDictValue(SztbDictTypes.COURSE_LEVEL, course.getCourseLevel()) == null)
            return StringUtils.format("课程级别非法：{}", course.getCourseLevel());
        if (StringUtils.isNotEmpty(course.getSourceType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.DATA_SOURCE, course.getSourceType()) == null)
            return StringUtils.format("来源非法：{}", course.getSourceType());
        return null;
    }
}
