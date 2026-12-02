package com.ruoyi.sztb.fill.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageInfo;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.create.PostCourseMapCreate;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.FillPostCourseMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.domain.query.PostCourseMapQuery;
import com.ruoyi.sztb.fill.domain.update.PostCourseMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.CapabilityPointOptionVo;
import com.ruoyi.sztb.fill.domain.vo.CourseOptionVo;
import com.ruoyi.sztb.fill.domain.vo.PostCourseMapVo;
import com.ruoyi.sztb.fill.mapper.FillPostCourseMapMapper;
import com.ruoyi.sztb.fill.mapper.FillPostMapMapper;
import com.ruoyi.sztb.fill.mapping.PostCourseMapMapping;
import com.ruoyi.sztb.fill.service.IPostCourseMapService;
import com.ruoyi.sztb.fill.service.ISubmissionService;
import com.ruoyi.sztb.org.domain.entity.DimCapabilityPoint;
import com.ruoyi.sztb.org.domain.entity.DimCourse;
import com.ruoyi.sztb.org.mapper.DimCapabilityPointMapper;
import com.ruoyi.sztb.org.mapper.DimCourseMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 岗位→能力点→课程三级映射服务实现（模块 04 / T04-5）
 *
 * <p>「知识模块 / 技能模块 / 核心课程」三列的落点是本服务：能力点用
 * {@code dim_capability_point.cap_type} 区分知识/技能，课程是第三级。
 *
 * <p><b>course_id 用 0 而不是 null 表示「暂无对应课程」</b>：库里是 NOT NULL DEFAULT 0，
 * 原设计可空会让唯一键 {@code (post_id, cap_id, course_id)} 对 NULL 行失效
 * （MySQL 唯一索引不约束 NULL，同一组合能插无限多行）。故入参的 null 一律按 0 处理，
 * 下拉选项的第一项也固定是 0。
 *
 * <p><b>is_gap_flag 不接受前端传入</b>，由本类按 {@code support_level == 'gap'} 回填：
 * 这个标记会汇入能力表的课程维度，让前端能改等于让填报结果可被伪造。
 * 库中若出现与 support_level 不一致的旧值，以 support_level 为准并回写修正。
 *
 * <p><b>读方法也有可见性守卫</b>（{@code submissionService.visibleError}）：本表自带
 * {@code submission_id}，但明细接口是按 {@code mapId} 直取的，改一下 URL 就能读到
 * 别专业的映射行，故 detail 取到行后由它反查所属册子，再判当前用户看不看得见。
 * 下拉选项（能力点 / 课程）查的是专业主数据、不含册子私有内容，不加守卫。
 *
 * <p>阈值口径：本表没有数量阈值（不涉及参数表），故本类不注入参数服务。
 *
 * @author ocy
 */
@Service
public class PostCourseMapServiceImpl implements IPostCourseMapService
{
    private static final Logger log = LoggerFactory.getLogger(PostCourseMapServiceImpl.class);

    /** 标志位 */
    private static final String FLAG_YES = "1";
    private static final String FLAG_NO = "0";

    /** 主数据状态值 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 「暂无对应课程」的哨兵课程ID（course_id NOT NULL DEFAULT 0） */
    private static final long COURSE_NONE = 0L;

    /** 「暂未归属专业」的哨兵专业ID（dim_capability_point.major_id / dim_course.major_id） */
    private static final long MAJOR_UNASSIGNED = 0L;

    /** 支撑程度：缺（填缺口动作） */
    private static final String SUPPORT_GAP = "gap";

    /** 课程下拉的哨兵项文案 */
    private static final String COURSE_NONE_LABEL = "暂无对应课程";

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE_COURSE_MAP = "fill_post_course_map";

    /** 动作名（拼「xx成功 / xx失败」） */
    private static final String ACTION_ADD = "新增";
    private static final String ACTION_EDIT = "编辑";
    private static final String ACTION_DELETE = "删除";

    /** 列表接口定位不到唯一一份册子时的统一提示 */
    private static final String DENIED_NO_SUBMISSION = "查询失败，请指定册子";

    @Autowired
    private FillPostCourseMapMapper postCourseMapMapper;

    @Autowired
    private FillPostMapMapper postMapMapper;

    @Autowired
    private DimCapabilityPointMapper capabilityPointMapper;

    @Autowired
    private DimCourseMapper courseMapper;

    @Autowired
    private ISubmissionService submissionService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    // ==================================================================
    // 台账与详情
    // ==================================================================

    @Override
    public TableDataInfo<PostCourseMapVo> pageQuery(PostCourseMapQuery query)
    {
        // 可见性校验排在查数据之前：submission_id 只保证「按这一份册子过滤」，
        // 不保证「这一份册子动得了」——别专业的册子ID 一样能查出人家的三级映射
        Page<?> pendingPage = PageSupport.detachPendingPage();
        Long submissionId = query.getSubmissionId();
        String denied = submissionId == null ? DENIED_NO_SUBMISSION
                : submissionService.visibleError(submissionId);
        if (denied != null)
        {
            return PageSupport.deniedPage(denied);
        }
        PageSupport.rearm(pendingPage);

        LambdaQueryWrapper<FillPostCourseMap> lqw = new LambdaQueryWrapper<>();
        // 册子ID 是隔离键，无条件带上：传空时生成 = NULL，一行都查不出来（fail-closed）
        lqw.eq(FillPostCourseMap::getSubmissionId, submissionId);
        lqw.eq(query.getPostId() != null, FillPostCourseMap::getPostId, query.getPostId());
        lqw.eq(StringUtils.isNotEmpty(query.getSupportLevel()),
                FillPostCourseMap::getSupportLevel, query.getSupportLevel());
        lqw.eq(StringUtils.isNotEmpty(query.getIsGapFlag()),
                FillPostCourseMap::getIsGapFlag, query.getIsGapFlag());
        lqw.orderByAsc(FillPostCourseMap::getPostId);
        lqw.orderByAsc(FillPostCourseMap::getSeqNo);
        lqw.orderByAsc(FillPostCourseMap::getMapId);

        List<FillPostCourseMap> list = postCourseMapMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();

        List<PostCourseMapVo> vos = PostCourseMapMapping.INSTANCE.toVoList(list);
        fillNames(vos);
        return new TableDataInfo<>(vos, total);
    }

    @Override
    public R<PostCourseMapVo> detail(Long mapId)
    {
        // 按主键直取的行，取到后反查所属册子再判可见性：不判的话改一下 URL 里的 mapId
        // 就能读到别专业册子里的知识/技能模块与核心课程对应关系
        FillPostCourseMap map = mapId == null ? null : postCourseMapMapper.selectById(mapId);
        if (map == null)
        {
            return R.fail("查询失败，没有此三级映射行");
        }
        String denied = submissionService.visibleError(map.getSubmissionId());
        if (denied != null)
        {
            return R.fail(denied);
        }
        PostCourseMapVo vo = PostCourseMapMapping.INSTANCE.toVo(map);
        fillNames(Collections.singletonList(vo));
        return R.ok(vo);
    }

    // ==================================================================
    // 写操作
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(PostCourseMapCreate create)
    {
        Long submissionId = create.getSubmissionId();
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }

        FillPostMap post = create.getPostId() == null ? null : postMapMapper.selectById(create.getPostId());
        if (post == null)
        {
            return R.fail(ACTION_ADD + "失败，没有此岗位");
        }
        // 岗位必须属于入参声明的这份册子：否则可以把 A 册子的岗位挂到 B 册子的映射上
        if (!Objects.equals(submissionId, post.getSubmissionId()))
        {
            return R.fail(ACTION_ADD + "失败，岗位不属于该册子，请刷新后重试");
        }
        EvalSubmission submission = submissionService.selectExisting(post.getSubmissionId());
        if (submission == null)
        {
            return R.fail(ACTION_ADD + "失败，没有此册子");
        }

        // courseId 为 null 按 0 处理（列的 NOT NULL DEFAULT 0 哨兵），统一在这里归一化，
        // 后面所有校验与落库都只看归一化后的值
        Long courseId = create.getCourseId() == null ? COURSE_NONE : create.getCourseId();

        String invalid = validate(create.getPostId(), create.getCapId(), courseId, create.getSupportLevel(),
                create.getGapAction(), submission.getMajorId(), null);
        if (invalid != null)
        {
            return R.fail(ACTION_ADD + "失败，" + invalid);
        }

        FillPostCourseMap map = new FillPostCourseMap();
        // submission_id 是冗余列，从岗位反查而来，不信前端传的值（切库注释里的明确要求）
        map.setSubmissionId(post.getSubmissionId());
        map.setPostId(create.getPostId());
        map.setCapId(create.getCapId());
        map.setCourseId(courseId);
        map.setSupportLevel(create.getSupportLevel());
        map.setGapAction(create.getGapAction());
        // 派生列只认 support_level，不接受前端传入
        map.setIsGapFlag(isGapFlag(create.getSupportLevel()));
        map.setSeqNo(create.getSeqNo() == null ? nextSeqNo(create.getPostId()) : create.getSeqNo());
        // 名称快照：入参没给就从主数据抄一份，能力点/课程日后改名或被删时，
        // 历史册子还能显示当时的名字
        map.setCapNameSnap(StringUtils.isNotEmpty(create.getCapNameSnap())
                ? create.getCapNameSnap() : capabilityPointMapper.selectById(create.getCapId()).getCapName());
        map.setCourseNameSnap(courseNameSnap(courseId, create.getCourseNameSnap()));

        if (postCourseMapMapper.insert(map) <= 0)
        {
            throw new ServiceException(StringUtils.format("新增三级映射失败：postId={}, capId={}, courseId={}",
                    create.getPostId(), create.getCapId(), courseId));
        }

        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_COURSE_MAP_ADD,
                BIZ_TYPE_COURSE_MAP, map.getMapId(), mapBizCode(post.getPostName(), map), null, map, false);
        log.info("三级映射已新增：mapId={}, submissionId={}, postId={}, capId={}, courseId={}, supportLevel={}",
                map.getMapId(), map.getSubmissionId(), map.getPostId(), map.getCapId(), courseId,
                map.getSupportLevel());
        return R.to(true, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateMap(PostCourseMapUpdate update)
    {
        // 主键由 @NotNull 前置拦截，这里仍判一次空：MP 的 selectById 收到 null 主键会直接抛
        FillPostCourseMap existing = update.getMapId() == null ? null
                : postCourseMapMapper.selectById(update.getMapId());
        String err = submissionService.editableError(existing == null ? null : existing.getSubmissionId());
        if (err != null)
        {
            return R.fail(existing == null ? ACTION_EDIT + "失败，没有此三级映射行" : err);
        }

        FillPostMap post = postMapMapper.selectById(existing.getPostId());
        EvalSubmission submission = submissionService.selectExisting(existing.getSubmissionId());
        if (post == null || submission == null)
        {
            return R.fail(ACTION_EDIT + "失败，该映射行所属的岗位或册子已不存在");
        }

        // 部分更新：未传的字段沿用原值，但校验与派生列一律按「改完之后的样子」算，
        // 否则只改 support_level 时会漏掉「缺口动作必填」这条关系校验
        Long capId = update.getCapId() == null ? existing.getCapId() : update.getCapId();
        Long courseId = update.getCourseId() == null ? existing.getCourseId() : update.getCourseId();
        String supportLevel = StringUtils.isEmpty(update.getSupportLevel())
                ? existing.getSupportLevel() : update.getSupportLevel();
        String gapAction = StringUtils.isEmpty(update.getGapAction())
                ? existing.getGapAction() : update.getGapAction();

        String invalid = validate(existing.getPostId(), capId, courseId, supportLevel, gapAction,
                submission.getMajorId(), existing.getMapId());
        if (invalid != null)
        {
            return R.fail(ACTION_EDIT + "失败，" + invalid);
        }

        FillPostCourseMap patch = new FillPostCourseMap();
        patch.setMapId(update.getMapId());
        patch.setCapId(update.getCapId());
        patch.setCourseId(update.getCourseId());
        patch.setSupportLevel(update.getSupportLevel());
        patch.setGapAction(update.getGapAction());
        patch.setSeqNo(update.getSeqNo());
        // 派生列始终按改完后的支撑程度回写：库里若与 support_level 不一致，以 support_level 为准修正
        patch.setIsGapFlag(isGapFlag(supportLevel));
        // 换了能力点就补一份新快照；没换则不动（传 null，updateById 忽略）
        if (update.getCapId() != null && !Objects.equals(update.getCapId(), existing.getCapId()))
        {
            patch.setCapNameSnap(StringUtils.isNotEmpty(update.getCapNameSnap())
                    ? update.getCapNameSnap() : capabilityPointMapper.selectById(update.getCapId()).getCapName());
        }
        else if (StringUtils.isNotEmpty(update.getCapNameSnap()))
        {
            patch.setCapNameSnap(update.getCapNameSnap());
        }
        if (update.getCourseId() != null && !Objects.equals(update.getCourseId(), existing.getCourseId()))
        {
            patch.setCourseNameSnap(courseNameSnap(update.getCourseId(), update.getCourseNameSnap()));
        }
        else if (StringUtils.isNotEmpty(update.getCourseNameSnap()))
        {
            patch.setCourseNameSnap(update.getCourseNameSnap());
        }

        if (postCourseMapMapper.updateById(patch) <= 0)
        {
            throw new ServiceException(StringUtils.format("修改三级映射失败：mapId={}", update.getMapId()));
        }

        FillPostCourseMap updated = postCourseMapMapper.selectById(update.getMapId());
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_COURSE_MAP_EDIT,
                BIZ_TYPE_COURSE_MAP, update.getMapId(), mapBizCode(post.getPostName(), existing),
                existing, updated, false);
        log.info("三级映射已修改：mapId={}, postId={}", update.getMapId(), existing.getPostId());
        return R.to(true, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> remove(List<Long> mapIds)
    {
        if (mapIds == null || mapIds.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，映射行ID不能为空");
        }
        List<FillPostCourseMap> maps = postCourseMapMapper.selectBatchIds(mapIds);
        if (maps == null || maps.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，没有此三级映射行");
        }

        Long submissionId = maps.get(0).getSubmissionId();
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }
        for (FillPostCourseMap map : maps)
        {
            if (!Objects.equals(submissionId, map.getSubmissionId()))
            {
                return R.fail(ACTION_DELETE + "失败，所选映射行不属于同一份册子，请刷新后重试");
            }
        }

        // 删之前把岗位名一次性取回：行删掉后就反查不到 postId 了，审计会只剩一串数字
        Map<Long, String> postNames = postNames(maps.stream().map(FillPostCourseMap::getPostId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        postCourseMapMapper.deleteBatchIds(mapIds);
        for (FillPostCourseMap map : maps)
        {
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_COURSE_MAP_REMOVE,
                    BIZ_TYPE_COURSE_MAP, map.getMapId(), mapBizCode(postNames.get(map.getPostId()), map),
                    map, null, false);
        }
        log.info("三级映射已删除：submissionId={}, 条数={}", submissionId, maps.size());
        return R.to(true, null, ACTION_DELETE);
    }

    // ==================================================================
    // 下拉选项
    // ==================================================================

    @Override
    public R<List<CapabilityPointOptionVo>> capabilityPointOptions(Long majorId)
    {
        if (majorId == null)
        {
            return R.fail("查询失败，专业ID不能为空");
        }
        List<DimCapabilityPoint> points = capabilityPointMapper.selectList(
                new LambdaQueryWrapper<DimCapabilityPoint>()
                        .eq(DimCapabilityPoint::getMajorId, majorId)
                        .eq(DimCapabilityPoint::getDelFlag, "0")
                        .orderByAsc(DimCapabilityPoint::getCapId));
        List<CapabilityPointOptionVo> vos = points.stream()
                .map(p -> new CapabilityPointOptionVo(p.getCapId(), p.getCapName(), p.getCapType()))
                .collect(Collectors.toList());
        return R.ok(vos);
    }

    @Override
    public R<List<CourseOptionVo>> courseOptions(Long majorId)
    {
        if (majorId == null)
        {
            return R.fail("查询失败，专业ID不能为空");
        }
        List<CourseOptionVo> vos = new ArrayList<>();
        // 第一项固定是 0 哨兵：让前端能表达「支撑程度为缺、暂时没有对应课程」这种真实情况，
        // 不必在页面上再拼一个特殊选项（接口 javadoc 已把位置写死）
        vos.add(new CourseOptionVo(COURSE_NONE, COURSE_NONE_LABEL, null, null));

        List<DimCourse> courses = courseMapper.selectList(new LambdaQueryWrapper<DimCourse>()
                .eq(DimCourse::getMajorId, majorId)
                .eq(DimCourse::getDelFlag, "0")
                .orderByAsc(DimCourse::getCourseId));
        for (DimCourse course : courses)
        {
            vos.add(new CourseOptionVo(course.getCourseId(), course.getCourseName(), course.getCourseCode(),
                    course.getCourseType()));
        }
        return R.ok(vos);
    }

    // ==================================================================
    // 私有校验（返回中文原因，null = 通过）
    // ==================================================================

    /**
     * 三级映射的字段校验（新增与修改共用）
     *
     * @param excludeMapId 修改时排除自己（唯一性比对同一岗位下的其他行），新增传 null
     * @return 原因，null = 通过
     */
    private String validate(Long postId, Long capId, Long courseId, String supportLevel, String gapAction,
                            Long majorId, Long excludeMapId)
    {
        if (capId == null)
        {
            return "能力点不能为空";
        }
        DimCapabilityPoint cap = capabilityPointMapper.selectById(capId);
        if (cap == null || DEL_FLAG_DELETED.equals(cap.getDelFlag()))
        {
            return StringUtils.format("能力点不存在：{}", capId);
        }
        // 能力点按 major_id 归属（0=暂未归属，视为通用），不允许挂别的专业的能力点；
        // 能力点允许专业自填，所以「归属」是唯一能防串专业的依据
        if (cap.getMajorId() != null && cap.getMajorId() != MAJOR_UNASSIGNED
                && !Objects.equals(cap.getMajorId(), majorId))
        {
            return StringUtils.format("能力点不属于本专业：capId={}", capId);
        }

        if (courseId != null && courseId != COURSE_NONE)
        {
            DimCourse course = courseMapper.selectById(courseId);
            if (course == null || DEL_FLAG_DELETED.equals(course.getDelFlag()))
            {
                return StringUtils.format("课程不存在：{}", courseId);
            }
        }

        if (sztbDictMapper.existsDictValue(SztbDictTypes.SUPPORT_LEVEL, supportLevel) == null)
        {
            return StringUtils.format("支撑程度非法：{}", supportLevel);
        }
        // BR-FILL-03：支撑程度为「缺」时必须写清打算怎么补，否则这条缺口只是一句抱怨
        if (SUPPORT_GAP.equals(supportLevel) && StringUtils.isBlank(gapAction))
        {
            return "支撑程度为缺时，缺口动作必填";
        }

        // uk_fpcm_post_cap_course 也会拦住，但先查一次能给出能看懂的中文原因；
        // courseId 已归一化为 0，唯一键对「无课程」的行同样生效
        LambdaQueryWrapper<FillPostCourseMap> dup = new LambdaQueryWrapper<FillPostCourseMap>()
                .eq(FillPostCourseMap::getPostId, postId)
                .eq(FillPostCourseMap::getCapId, capId)
                .eq(FillPostCourseMap::getCourseId, courseId);
        if (excludeMapId != null)
        {
            dup.ne(FillPostCourseMap::getMapId, excludeMapId);
        }
        if (postCourseMapMapper.selectCount(dup) > 0)
        {
            return StringUtils.format("该岗位下已有相同的能力点-课程组合：capId={}, courseId={}", capId, courseId);
        }
        return null;
    }

    // ==================================================================
    // 私有工具
    // ==================================================================

    /** 是否缺口：由支撑程度派生，不接受前端传入 */
    private String isGapFlag(String supportLevel)
    {
        return SUPPORT_GAP.equals(supportLevel) ? FLAG_YES : FLAG_NO;
    }

    /** 课程名快照：入参优先，其次主数据，0 哨兵不补名（它本来就没有课程） */
    private String courseNameSnap(Long courseId, String provided)
    {
        if (StringUtils.isNotEmpty(provided))
        {
            return provided;
        }
        if (courseId == null || courseId == COURSE_NONE)
        {
            return null;
        }
        DimCourse course = courseMapper.selectById(courseId);
        return course == null ? null : course.getCourseName();
    }

    /** 同岗位下的下一个排序号（前端不传 seqNo 时用） */
    private int nextSeqNo(Long postId)
    {
        long existing = postCourseMapMapper.selectCount(new LambdaQueryWrapper<FillPostCourseMap>()
                .eq(FillPostCourseMap::getPostId, postId));
        return (int) existing + 1;
    }

    /**
     * 批量补三级映射的展示名
     *
     * <p>capName / courseName 取主数据的<b>当前</b>名，capNameSnap / courseNameSnap
     * 是落库当时的快照——主数据被删（取不到名）时展示要能回退到快照，
     * 否则历史册子里这行会变成空白（VO 注释里的明确要求）。
     */
    private void fillNames(List<PostCourseMapVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Set<Long> capIds = vos.stream().map(PostCourseMapVo::getCapId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> capNames = capIds.isEmpty() ? new HashMap<>()
                : capabilityPointMapper.selectBatchIds(capIds).stream()
                        .collect(Collectors.toMap(DimCapabilityPoint::getCapId, DimCapabilityPoint::getCapName,
                                (a, b) -> a));
        // 0 是「暂无对应课程」的哨兵，不是课程ID，不能拿去查课程库
        Set<Long> courseIds = vos.stream().map(PostCourseMapVo::getCourseId)
                .filter(id -> id != null && id != COURSE_NONE).collect(Collectors.toSet());
        Map<Long, String> courseNames = courseIds.isEmpty() ? new HashMap<>()
                : courseMapper.selectBatchIds(courseIds).stream()
                        .collect(Collectors.toMap(DimCourse::getCourseId, DimCourse::getCourseName, (a, b) -> a));

        for (PostCourseMapVo vo : vos)
        {
            String capName = capNames.get(vo.getCapId());
            vo.setCapName(StringUtils.isNotEmpty(capName) ? capName : vo.getCapNameSnap());
            String courseName = vo.getCourseId() == null ? null : courseNames.get(vo.getCourseId());
            vo.setCourseName(StringUtils.isNotEmpty(courseName) ? courseName : vo.getCourseNameSnap());
            vo.setSupportLevelLabel(sztbDictMapper.selectDictLabel(
                    SztbDictTypes.SUPPORT_LEVEL, vo.getSupportLevel()));
        }
    }

    private Map<Long, String> postNames(Set<Long> postIds)
    {
        if (postIds == null || postIds.isEmpty())
        {
            return new HashMap<>();
        }
        return postMapMapper.selectBatchIds(postIds).stream()
                .collect(Collectors.toMap(FillPostMap::getPostId, FillPostMap::getPostName, (a, b) -> a));
    }

    /** 审计业务码：岗位名 + 能力点/课程名 */
    private String mapBizCode(String postName, FillPostCourseMap map)
    {
        String tail = StringUtils.format("{}→{}", map.getCapNameSnap(),
                map.getCourseId() == null || map.getCourseId() == COURSE_NONE
                        ? COURSE_NONE_LABEL : map.getCourseNameSnap());
        return StringUtils.isEmpty(postName) ? tail : StringUtils.format("{}/{}", postName, tail);
    }
}
