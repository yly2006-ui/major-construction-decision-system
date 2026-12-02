package com.ruoyi.sztb.fill.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import com.ruoyi.sztb.batch.domain.entity.EvalSchoolYear;
import com.ruoyi.sztb.batch.mapper.EvalBatchMapper;
import com.ruoyi.sztb.batch.mapper.EvalSchoolYearMapper;
import com.ruoyi.sztb.fill.constant.FillSubmissionStatus;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmissionLog;
import com.ruoyi.sztb.fill.domain.query.SubmissionQuery;
import com.ruoyi.sztb.fill.domain.update.SubmissionCollegeReject;
import com.ruoyi.sztb.fill.domain.update.SubmissionUnlock;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;
import com.ruoyi.sztb.fill.domain.vo.FillCheckItemVo;
import com.ruoyi.sztb.fill.domain.vo.FillCheckReportVo;
import com.ruoyi.sztb.fill.domain.vo.FillPackageVo;
import com.ruoyi.sztb.fill.domain.vo.FillRuntimeParamVo;
import com.ruoyi.sztb.fill.domain.vo.FillStepVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryEvidenceVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryMapVo;
import com.ruoyi.sztb.fill.domain.vo.PostCourseMapVo;
import com.ruoyi.sztb.fill.domain.vo.PostEnterpriseVo;
import com.ruoyi.sztb.fill.domain.vo.PostMapVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionBatchVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionDetailVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionGenerateVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionLogVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionProgressVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionStatsVo;
import com.ruoyi.sztb.fill.domain.vo.SubmissionVo;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionLogMapper;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.fill.mapping.AbilitySelfMapping;
import com.ruoyi.sztb.fill.mapping.IndustryMapMapping;
import com.ruoyi.sztb.fill.mapping.PostCourseMapMapping;
import com.ruoyi.sztb.fill.mapping.PostMapMapping;
import com.ruoyi.sztb.fill.mapping.SubmissionMapping;
import com.ruoyi.sztb.fill.service.IFillDerivedColumnService;
import com.ruoyi.sztb.fill.service.ISubmissionService;
import com.ruoyi.sztb.fill.service.ITimeCostService;
import com.ruoyi.sztb.fill.validate.CheckCodes;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckEngine;
import com.ruoyi.sztb.fill.validate.FillCheckItem;
import com.ruoyi.sztb.fill.validate.FillCheckLevel;
import com.ruoyi.sztb.fill.validate.FillCheckReport;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbBatchStages;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import com.ruoyi.sztb.support.util.SchoolPositionUtils;

/**
 * 专业年度提报册子服务实现（模块 04）
 *
 * <p>状态机的并发幂等统一抄模块 03 的 {@code DqTicketServiceImpl}：
 * 进事务后 {@code selectById} 复核状态，非法转移直接 {@code return R.fail}。
 * <b>注意 {@code R.fail} 是 return 不是抛异常，不会触发回滚</b>——
 * 所以本类所有 {@code R.fail} 都排在第一次写库之前，中途绝不写一半再返回失败。
 *
 * @author ocy
 */
@Service
public class SubmissionServiceImpl implements ISubmissionService
{
    private static final Logger log = LoggerFactory.getLogger(SubmissionServiceImpl.class);

    /** 册子状态 dict: eval_submission_status */
    private static final String STATUS_DRAFT = "draft";
    private static final String STATUS_SUBMITTED = "submitted";
    private static final String STATUS_COLLEGE_AUDIT = "college_audit";
    private static final String STATUS_REJECTED = "rejected";
    private static final String STATUS_LOCKED = "locked";
    private static final String STATUS_SNAPSHOT = "snapshot";

    /** 册子动作 dict: eval_submission_action */
    private static final String ACTION_SAVE = "save";
    private static final String ACTION_SUBMIT = "submit";
    private static final String ACTION_COLLEGE_PASS = "college_pass";
    private static final String ACTION_COLLEGE_REJECT = "college_reject";
    private static final String ACTION_UNLOCK = "unlock";

    // 「哪些状态可编辑 / 可提交」的判定统一放在 FillSubmissionStatus，
    // 那里同时被耗时上报等服务复用，抽出去也顺带打断了与耗时服务的循环依赖

    /** 参评范围标记：在范围内 */
    private static final String IN_SCOPE_YES = "1";

    /** 标志位 */
    private static final String FLAG_YES = "1";
    private static final String FLAG_NO = "0";

    // 进度步骤各看自己前缀下的硬校验（前缀取自 CheckCodes 的点分层级命名）。
    // 加一条新规则时，记得把它的前缀归入某一步，否则会重演 courseMap.gap 那种
    // 「哪一步都不亮、却卡死预检提交」的静默失效——buildProgress 里的兜底日志会提示
    private static final String CODE_PREFIX_INDUSTRY = "industry.";
    private static final String CODE_PREFIX_POST = "post.";
    private static final String CODE_PREFIX_ABILITY = "ability.";
    private static final String CODE_PREFIX_COURSE_MAP = "courseMap.";

    /** 能力表五维——提交时要求填齐 */
    private static final List<String> ABILITY_DIMS = Arrays.asList(
            "faculty", "course", "training", "enterprise", "cost");

    /** 学历档位：高中及以下 / 专科——全落在这两档才算「本科定位偏差」 */
    private static final Set<String> LOW_EDU = new HashSet<>(Arrays.asList("high_school", "college"));

    /** 产业图模块编码（耗时埋点用） */
    private static final String MODULE_INDUSTRY = "P05";
    private static final String MODULE_POST = "P06";
    private static final String MODULE_ABILITY = "P09";

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE_SUBMISSION = "eval_submission";

    /** 编码序号位数与上限 */
    private static final int CODE_SEQ_WIDTH = 3;
    private static final int CODE_SEQ_MAX = 999;

    /** 提交时的动作名 */
    private static final String ACTION_NAME_SUBMIT = "提交";
    private static final String ACTION_NAME_GENERATE = "生成";
    private static final String ACTION_NAME_PASS = "初审通过";
    private static final String ACTION_NAME_REJECT = "初审驳回";
    private static final String ACTION_NAME_UNLOCK = "解锁";

    @Autowired
    private EvalSubmissionMapper submissionMapper;

    @Autowired
    private EvalSubmissionLogMapper submissionLogMapper;

    @Autowired
    private FillCheckEngine checkEngine;

    @Autowired
    private IFillDerivedColumnService derivedColumnService;

    @Autowired
    private ITimeCostService timeCostService;

    @Autowired
    private FillPermissionSupport permissionSupport;

    @Autowired
    private EvalBatchMapper batchMapper;

    @Autowired
    private EvalSchoolYearMapper schoolYearMapper;

    @Autowired
    private OrgCollegeMapper collegeMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IOrgNameService orgNameService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private com.ruoyi.sztb.support.mapper.OrgNameMapper orgNameMapper;

    // ==================================================================
    // 台账与详情
    // ==================================================================

    @Override
    public TableDataInfo<SubmissionVo> pageQuery(SubmissionQuery query)
    {
        // 分页参数先摘下来：下面的 applyScope 要查 sys_user_ext 判可见范围（两次 SELECT），
        // 它会顶替列表查询把 controller 里 startPage 的参数吃掉，分页就此静默失效——
        // 症状是所有页都返回全量数据，页面上看不出错，只是 pageSize 形同虚设。
        // 详见 PageSupport（本模块 7 个分页方法共用同一套搬运口径）。
        Page<?> pendingPage = PageSupport.detachPendingPage();

        LambdaQueryWrapper<EvalSubmission> lqw = new LambdaQueryWrapper<>();
        lqw.eq(query.getYearId() != null, EvalSubmission::getYearId, query.getYearId());
        lqw.eq(query.getBatchId() != null, EvalSubmission::getBatchId, query.getBatchId());
        lqw.eq(query.getCollegeId() != null, EvalSubmission::getCollegeId, query.getCollegeId());
        lqw.eq(query.getMajorId() != null, EvalSubmission::getMajorId, query.getMajorId());
        lqw.eq(StringUtils.isNotEmpty(query.getStatus()), EvalSubmission::getStatus, query.getStatus());
        lqw.eq(StringUtils.isNotEmpty(query.getHelpFlag()), EvalSubmission::getHelpFlag, query.getHelpFlag());
        lqw.like(StringUtils.isNotEmpty(query.getSubmissionCode()),
                EvalSubmission::getSubmissionCode, query.getSubmissionCode());

        // 行级权限：专业负责人只看自己专业、学院用户只看本院、教务处看全部
        permissionSupport.applyScope(lqw);
        lqw.orderByDesc(EvalSubmission::getSubmissionId);

        // 守卫跑完了才把分页装回去，且必须紧挨着列表查询——PageHelper 只认紧接着的那一条 SQL
        PageSupport.rearm(pendingPage);
        List<EvalSubmission> list = submissionMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();

        List<SubmissionVo> vos = toVoList(list);
        markCurrent(vos);
        return new TableDataInfo<>(vos, total);
    }

    @Override
    public R<SubmissionStatsVo> stats(SubmissionQuery query)
    {
        LambdaQueryWrapper<EvalSubmission> lqw = new LambdaQueryWrapper<>();
        lqw.eq(query.getYearId() != null, EvalSubmission::getYearId, query.getYearId());
        lqw.eq(query.getBatchId() != null, EvalSubmission::getBatchId, query.getBatchId());
        lqw.eq(query.getCollegeId() != null, EvalSubmission::getCollegeId, query.getCollegeId());
        permissionSupport.applyScope(lqw);

        List<EvalSubmission> all = submissionMapper.selectList(lqw.select(EvalSubmission::getStatus));
        SubmissionStatsVo vo = new SubmissionStatsVo();
        Map<String, Long> byStatus = all.stream()
                .collect(Collectors.groupingBy(EvalSubmission::getStatus, Collectors.counting()));
        vo.setTotal((long) all.size());
        vo.setDraftCount(byStatus.getOrDefault(STATUS_DRAFT, 0L));
        vo.setSubmittedCount(byStatus.getOrDefault(STATUS_SUBMITTED, 0L));
        vo.setCollegeAuditCount(byStatus.getOrDefault(STATUS_COLLEGE_AUDIT, 0L));
        vo.setRejectedCount(byStatus.getOrDefault(STATUS_REJECTED, 0L));
        vo.setLockedCount(byStatus.getOrDefault(STATUS_LOCKED, 0L));
        vo.setSnapshotCount(byStatus.getOrDefault(STATUS_SNAPSHOT, 0L));

        // 完成率 = 已过学院初审及之后的比例；总数为 0 时返回 null 而不是 0，
        // 让前端能区分「一个专业都没参评」和「参评了但一个都没交」
        if (vo.getTotal() == 0)
        {
            vo.setCompleteRate(null);
        }
        else
        {
            long done = vo.getLockedCount() + vo.getSnapshotCount();
            vo.setCompleteRate(BigDecimal.valueOf(done)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(vo.getTotal()), 2, RoundingMode.HALF_UP));
        }
        return R.ok(vo);
    }

    @Override
    public R<SubmissionVo> detail(Long submissionId)
    {
        EvalSubmission submission = selectExisting(submissionId);
        if (submission == null)
        {
            return R.fail("查询失败，没有此册子");
        }
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return R.fail(denied);
        }
        SubmissionVo vo = toVo(submission);
        return R.ok(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<SubmissionDetailVo> openDetail(Long submissionId)
    {
        EvalSubmission submission = selectExisting(submissionId);
        if (submission == null)
        {
            return R.fail("打开失败，没有此册子");
        }
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return R.fail(denied);
        }

        // 懒认领：册子生成时 owner_user_id 为空，由该专业负责人首次打开时认领
        claimOwner(submission);

        FillCheckContext ctx = checkEngine.assemble(submissionId);
        FillCheckReport report = checkEngine.inspect(ctx);

        SubmissionDetailVo vo = new SubmissionDetailVo();
        vo.setSubmission(toVo(submission));
        vo.setIndustryMaps(toIndustryMapVos(ctx));
        vo.setPosts(toPostMapVos(ctx));
        vo.setCourseMaps(PostCourseMappingOf(ctx));
        vo.setAbilities(AbilitySelfMapping.INSTANCE.toVoList(ctx.getAbilitySelves()));
        vo.setCheckReport(toReportVo(report));
        vo.setParams(runtimeParams());
        // 可编辑判定复用写路径那同一个守卫，保证「详情显示能改」与「真能存下去」永远同源：
        // 详情只读态由前端据此渲染，但即便前端漏判，写方法第一行仍会拦第二次
        String editableDenied = editableError(submission);
        vo.setEditable(editableDenied == null);
        vo.setEditableError(editableDenied);
        return R.ok(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<SubmissionVo> mySubmission(Long batchId)
    {
        if (batchId == null)
        {
            return R.fail("查询失败，批次ID不能为空");
        }
        Long userId = permissionSupport.currentUserId();
        Long majorId = userId == null ? null : orgNameService.majorIdOfUser(userId);
        if (majorId == null)
        {
            return R.fail("查询失败，当前账号未绑定专业，无法定位册子；请由教务处通过册子台账查看");
        }
        EvalSubmission existing = submissionMapper.selectOne(new LambdaQueryWrapper<EvalSubmission>()
                .eq(EvalSubmission::getBatchId, batchId)
                .eq(EvalSubmission::getMajorId, majorId)
                .last("limit 1"));
        if (existing != null)
        {
            claimOwner(existing);
            return R.ok(toVo(existing));
        }

        // 懒生成：专业负责人打开工作台时若还没有册子，就地建一条草稿，
        // 不依赖教务处记得先点批量生成
        EvalBatch batch = batchMapper.selectById(batchId);
        if (batch == null)
        {
            return R.fail(StringUtils.format("查询失败，批次不存在：{}", batchId));
        }
        R<EvalSubmission> created = createDraft(batch, majorId);
        if (created.getCode() != R.SUCCESS)
        {
            return R.fail(created.getMsg());
        }
        EvalSubmission submission = created.getData();
        writeLog(submission.getSubmissionId(), ACTION_SAVE, null, STATUS_DRAFT,
                "专业负责人打开填报工作台，系统按需生成册子");
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.SUBMISSION_GENERATE,
                BIZ_TYPE_SUBMISSION, submission.getSubmissionId(), submission.getSubmissionCode(),
                null, submission, false);
        return R.ok(toVo(submission));
    }

    @Override
    public R<List<SubmissionBatchVo>> myBatches()
    {
        Long userId = permissionSupport.currentUserId();
        Long majorId = userId == null ? null : orgNameService.majorIdOfUser(userId);
        if (majorId == null)
        {
            return R.fail("查询失败，当前账号未绑定专业，无法列出可填报批次；请由教务处通过册子台账查看");
        }

        // 进行中批次 = 未归档。归档批次没有再填的意义，列出来只会干扰工作台
        List<EvalBatch> batches = batchMapper.selectList(new LambdaQueryWrapper<EvalBatch>()
                .ne(EvalBatch::getStage, SztbBatchStages.ARCHIVED)
                .orderByDesc(EvalBatch::getBatchId));
        if (batches.isEmpty())
        {
            return R.ok(Collections.emptyList());
        }

        // 参评范围过滤的落点：这里该补一句「该专业在 eval_batch_major 中 in_scope_flag='1'」的存在性判断，
        // 不在范围内就不列入、也就拿不到册子。当前**刻意不加**——存量范围数据为空（0 行），
        // 加了这个接口恒定返回空列表，反而把填报链路堵死。等参评范围口径定了再按范围收窄 batchIds。

        // 一次取回该专业在这批批次的册子再按 batchId 归位，避免逐行查库
        Set<Long> batchIds = batches.stream().map(EvalBatch::getBatchId).collect(Collectors.toSet());
        List<EvalSubmission> mine = submissionMapper.selectList(new LambdaQueryWrapper<EvalSubmission>()
                .eq(EvalSubmission::getMajorId, majorId)
                .in(EvalSubmission::getBatchId, batchIds));
        Map<Long, EvalSubmission> byBatch = new HashMap<>();
        for (EvalSubmission submission : mine)
        {
            // uk_sub_batch_major 保证 (批次,专业) 唯一；putIfAbsent 只是防脏数据把整个列表带崩
            byBatch.putIfAbsent(submission.getBatchId(), submission);
        }

        List<SubmissionBatchVo> vos = new ArrayList<>(batches.size());
        for (EvalBatch batch : batches)
        {
            SubmissionBatchVo vo = new SubmissionBatchVo();
            vo.setBatchId(batch.getBatchId());
            vo.setBatchCode(batch.getBatchCode());
            vo.setBatchName(batch.getBatchName());
            vo.setBatchType(batch.getBatchType());
            vo.setStage(batch.getStage());
            vo.setFillDeadline(batch.getFillDeadline());
            vo.setSnapshotDate(batch.getSnapshotDate());

            // 册子为空是正常态而非异常：懒生成意味着「没打开过就没有」，前端据此引导进入填报
            EvalSubmission submission = byBatch.get(batch.getBatchId());
            if (submission != null)
            {
                vo.setSubmissionId(submission.getSubmissionId());
                vo.setSubmissionStatus(submission.getStatus());
                vo.setSubmissionStatusLabel(statusLabel(submission.getStatus()));
            }
            vos.add(vo);
        }
        return R.ok(vos);
    }

    @Override
    public R<FillCheckReportVo> check(Long submissionId)
    {
        EvalSubmission submission = selectExisting(submissionId);
        if (submission == null)
        {
            return R.fail("校验失败，没有此册子");
        }
        // 可见性守卫（2026-09-29 补）：预检报告会逐条列出册子正文的缺口与提醒
        // （如「师资：自评 2 档，低于提醒线 3 档」），内容本身即册子私有信息。
        // 此前这里没有守卫，Controller 上的注释却写着「按 ID 直取必须复核可见性」——
        // 注释是意图，代码没跟上；任何持 sztb:submission:query 的角色换个 ID 就能读到
        // 别专业的预检报告。补上与 detail/openDetail/pack 同一套 visibleError。
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return R.fail(denied);
        }
        FillCheckReport report = checkEngine.inspect(submissionId);
        return R.ok(toReportVo(report));
    }

    // ==================================================================
    // T04-1 册子生成
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<SubmissionGenerateVo> generate(Long batchId)
    {
        EvalBatch batch = batchMapper.selectById(batchId);
        if (batch == null)
        {
            return R.fail(StringUtils.format("生成失败，批次不存在：{}", batchId));
        }

        List<Map<String, Object>> scopeRows = submissionMapper.selectScopeMajors(batchId);
        if (scopeRows == null || scopeRows.isEmpty())
        {
            return R.fail("生成失败，该批次没有参评专业（eval_batch_major 中 in_scope_flag = 1 的记录为空）；"
                    + "请先在批次管理里确定参评专业范围");
        }

        int generated = 0;
        int skipped = 0;
        for (Map<String, Object> row : scopeRows)
        {
            Long majorId = toLong(row.get("majorId"));
            if (majorId == null)
            {
                continue;
            }
            // 幂等判重：uk_sub_batch_major 保证每专业每批次一份
            if (submissionMapper.countByBatchMajor(batchId, majorId) > 0)
            {
                skipped++;
                continue;
            }
            R<EvalSubmission> created = createDraft(batch, majorId);
            if (created.getCode() != R.SUCCESS)
            {
                throw new ServiceException(StringUtils.format("生成册子失败：majorId={}，{}",
                        majorId, created.getMsg()));
            }
            generated++;
        }

        long total = submissionMapper.selectCount(new LambdaQueryWrapper<EvalSubmission>()
                .eq(EvalSubmission::getBatchId, batchId));
        SubmissionGenerateVo vo = new SubmissionGenerateVo(batchId, generated, skipped, total);
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.SUBMISSION_GENERATE,
                BIZ_TYPE_SUBMISSION, batchId, batch.getBatchCode(), null, vo, false);
        log.info("填报册子已生成：batchId={}, 本次新增={}, 跳过={}, 总数={}", batchId, generated, skipped, total);
        return R.ok(vo, ACTION_NAME_GENERATE + "成功");
    }

    /**
     * 为「批次 + 专业」建一条草稿册子
     *
     * <p>学院与学年都从批次/专业档案冗余下来，不让调用方传——
     * 传参就有传错的可能，而这两个值是台账过滤与行级权限的依据，错一个就是越权或漏看。
     */
    private R<EvalSubmission> createDraft(EvalBatch batch, Long majorId)
    {
        EvalSubmission submission = new EvalSubmission();
        submission.setBatchId(batch.getBatchId());
        submission.setYearId(batch.getYearId());
        submission.setMajorId(majorId);
        submission.setStatus(STATUS_DRAFT);
        submission.setRejectCount(0);
        submission.setElapsedMinutes(0);
        submission.setHelpFlag(FLAG_NO);
        submission.setContentVersion(1);

        Long collegeId = orgNameService.collegeIdOfMajor(majorId);
        if (collegeId == null)
        {
            return R.fail(StringUtils.format("专业不存在或已删除：majorId={}", majorId));
        }
        submission.setCollegeId(collegeId);

        // 编码：FILL-{学院码}-{序号}-{学年起始年}
        String code = buildSubmissionCode(collegeId, batch.getYearId(), majorId);
        if (code == null)
        {
            return R.fail(StringUtils.format("册子编码生成失败：majorId={}，编号已用满", majorId));
        }
        submission.setSubmissionCode(code);

        // owner_user_id 生成时留空，由该专业负责人首次打开时认领（见 claimOwner）
        if (submissionMapper.insert(submission) <= 0)
        {
            throw new ServiceException(StringUtils.format("新增册子失败：majorId={}", majorId));
        }
        return R.ok(submission);
    }

    /**
     * 生成册子业务编码
     *
     * <p>形如 {@code FILL-CS-001-2026}：学院码去掉 {@code C-} 前缀、3 位序号、学年起始年。
     *
     * <p><b>序号逐号试探而不是 max+1</b>：submission_code 上有唯一键，
     * 而历史册子被清理后序号会断档（1、2、4），max+1 会算出 5 却撞不上，
     * 但若断的是中间位（1、3），max+1 得 4 看似正确、下次再建就与已存在的 3 冲突。
     * 一次取回同前缀的全部编码、在内存里找最小可用号，是唯一稳妥的做法。
     */
    private String buildSubmissionCode(Long collegeId, Long yearId, Long majorId)
    {
        OrgCollege college = collegeId == null ? null : collegeMapper.selectById(collegeId);
        String collegeCode = college == null ? null : college.getCollegeCode();
        if (StringUtils.isEmpty(collegeCode))
        {
            log.warn("学院编码缺失，册子编码回退为 XX：collegeId={}, majorId={}", collegeId, majorId);
            collegeCode = "XX";
        }
        // 学院码在 org_college 里形如 C-CS，册子编码里只用 CS 段
        String shortCode = collegeCode.replaceFirst("^C-", "");

        EvalSchoolYear year = yearId == null ? null : schoolYearMapper.selectById(yearId);
        String yearCode = year == null ? null : year.getYearCode();
        String yearPart = StringUtils.isEmpty(yearCode)
                ? String.valueOf(DateUtils.getNowDate().getYear() + 1900)
                : yearCode.substring(0, Math.min(4, yearCode.length()));

        String prefix = StringUtils.format("FILL-{}-", shortCode);
        String suffix = StringUtils.format("-{}", yearPart);
        List<String> used = submissionMapper.selectCodesByPrefix(prefix + "%" + suffix);

        Set<Integer> usedSeqs = new HashSet<>();
        for (String code : used)
        {
            if (code == null || !code.startsWith(prefix) || !code.endsWith(suffix))
            {
                continue;
            }
            String middle = code.substring(prefix.length(), code.length() - suffix.length());
            try
            {
                usedSeqs.add(Integer.parseInt(middle));
            }
            catch (NumberFormatException ignored)
            {
                // 非本格式的历史编码（如 SUB-M06TEST 之类测试数据），跳过不参与占号
            }
        }
        for (int seq = 1; seq <= CODE_SEQ_MAX; seq++)
        {
            if (!usedSeqs.contains(seq))
            {
                return prefix + String.format("%0" + CODE_SEQ_WIDTH + "d", seq) + suffix;
            }
        }
        return null;
    }

    /**
     * 首次打开时把册子认领给当前用户
     *
     * <p>认领条件是该用户确实绑定了这份册子的专业——不能因为「谁先打开就算谁的」，
     * 教务处的账号打开一下就把册子认领走了，专业负责人之后反而看不到自己的填报责任人。
     */
    private void claimOwner(EvalSubmission submission)
    {
        if (submission.getOwnerUserId() != null)
        {
            return;
        }
        Long userId = permissionSupport.currentUserId();
        if (userId == null)
        {
            return;
        }
        Long myMajorId = orgNameService.majorIdOfUser(userId);
        if (myMajorId == null || !myMajorId.equals(submission.getMajorId()))
        {
            return;
        }
        EvalSubmission update = new EvalSubmission();
        update.setSubmissionId(submission.getSubmissionId());
        update.setOwnerUserId(userId);
        if (submissionMapper.updateById(update) > 0)
        {
            submission.setOwnerUserId(userId);
        }
    }

    // ==================================================================
    // 状态机
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<FillCheckReportVo> submit(Long submissionId)
    {
        EvalSubmission existing = selectExisting(submissionId);
        if (existing == null)
        {
            return R.fail("提交失败，没有此册子");
        }
        // 行级：按 ID 直取必须复核归属，否则换个 ID 就能替别人提交并锁死内容。
        // 顺序刻意在状态校验之前——反过来的话，两种状态会给出不同报错文案，
        // 等于让人靠试探摸出别人册子处于 draft 还是 locked。
        String denied = permissionSupport.visibleError(existing);
        if (denied != null)
        {
            return R.fail("提交失败，" + denied);
        }
        // 批次阶段守卫：与 editableError 同一口径与同一顺序（归属 → 阶段 → 状态）。
        // 提交是「把草稿送进冻结链」的开关，评审期后再提交会凭空造出一份没被任何专家
        // 评过、却带着新 contentVersion 的册子；只靠状态判定拦不住它
        // （草稿状态在评审期依然「可提交」），必须补这一道。
        String stageDenied = stageEditableError(existing.getBatchId());
        if (stageDenied != null)
        {
            return R.fail("提交失败，" + stageDenied);
        }
        // 事务内复核状态：重复点击的第二次会走到这里被拦下
        if (!FillSubmissionStatus.submittable(existing.getStatus()))
        {
            return R.fail(StringUtils.format("提交失败，册子当前状态为「{}」，只有草稿或已驳回的册子可以提交",
                    statusLabel(existing.getStatus())));
        }

        // 先跑校验再落库：硬校验不过必须拒在写库之前（R.fail 不回滚）
        FillCheckReport report = checkEngine.inspect(submissionId);
        if (!report.passed())
        {
            return R.fail(report.firstBlockMessage());
        }

        Date now = DateUtils.getNowDate();
        EvalSubmission update = new EvalSubmission();
        update.setSubmissionId(submissionId);
        update.setStatus(STATUS_COLLEGE_AUDIT);
        update.setSubmitTime(existing.getSubmitTime() == null ? now : existing.getSubmitTime());
        update.setLastSubmitTime(now);
        update.setLockTime(now);
        update.setContentVersion((existing.getContentVersion() == null ? 1 : existing.getContentVersion()) + 1);
        if (submissionMapper.updateById(update) <= 0)
        {
            throw new ServiceException("提交册子失败");
        }

        // 软提醒落库（黄标要能持久化，不能只在提交那一次返回）
        derivedColumnService.refreshAll(submissionId);

        // 耗时结算：把三模块净时长汇总回册子，并按基准线置帮扶标记（BR-FILL-08）
        timeCostService.settleOnSubmit(submissionId);

        writeLog(submissionId, ACTION_SUBMIT, existing.getStatus(), STATUS_COLLEGE_AUDIT, null);
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.SUBMISSION_SUBMIT,
                BIZ_TYPE_SUBMISSION, submissionId, existing.getSubmissionCode(), existing, update, false);
        log.info("册子已提交：submissionId={}, code={}, 软提醒 {} 条",
                submissionId, existing.getSubmissionCode(), report.getWarns().size());
        return R.ok(toReportVo(report), ACTION_NAME_SUBMIT + "成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> collegePass(Long submissionId)
    {
        EvalSubmission existing = selectExisting(submissionId);
        if (existing == null)
        {
            return R.fail("初审失败，没有此册子");
        }
        String denied = permissionSupport.visibleError(existing);
        if (denied != null)
        {
            return R.fail("初审失败，" + denied);
        }
        if (!STATUS_COLLEGE_AUDIT.equals(existing.getStatus()))
        {
            return R.fail(StringUtils.format("初审失败，册子当前状态为「{}」，只有学院审核中的册子可以初审通过",
                    statusLabel(existing.getStatus())));
        }

        EvalSubmission update = new EvalSubmission();
        update.setSubmissionId(submissionId);
        update.setStatus(STATUS_LOCKED);
        if (submissionMapper.updateById(update) <= 0)
        {
            throw new ServiceException("学院初审通过失败");
        }

        writeLog(submissionId, ACTION_COLLEGE_PASS, STATUS_COLLEGE_AUDIT, STATUS_LOCKED, null);
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.SUBMISSION_COLLEGE_PASS,
                BIZ_TYPE_SUBMISSION, submissionId, existing.getSubmissionCode(), existing, update, false);
        log.info("册子已通过学院初审：submissionId={}, code={}", submissionId, existing.getSubmissionCode());
        return R.ok(null, ACTION_NAME_PASS + "成功");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> collegeReject(SubmissionCollegeReject reject)
    {
        EvalSubmission existing = selectExisting(reject.getSubmissionId());
        if (existing == null)
        {
            return R.fail("驳回失败，没有此册子");
        }
        String denied = permissionSupport.visibleError(existing);
        if (denied != null)
        {
            return R.fail("驳回失败，" + denied);
        }
        if (!STATUS_COLLEGE_AUDIT.equals(existing.getStatus()))
        {
            return R.fail(StringUtils.format("驳回失败，册子当前状态为「{}」，只有学院审核中的册子可以驳回",
                    statusLabel(existing.getStatus())));
        }
        // 理由必填由 @NotBlank 前置拦截，这里再兜一次，防止绕过 controller 直接调服务
        if (StringUtils.isEmpty(reject.getReason()) || StringUtils.isBlank(reject.getReason().trim()))
        {
            return R.fail("驳回失败，驳回理由不能为空");
        }

        EvalSubmission update = new EvalSubmission();
        update.setSubmissionId(reject.getSubmissionId());
        update.setStatus(STATUS_REJECTED);
        update.setRejectCount((existing.getRejectCount() == null ? 0 : existing.getRejectCount()) + 1);
        if (submissionMapper.updateById(update) <= 0)
        {
            throw new ServiceException("学院初审驳回失败");
        }

        writeLog(reject.getSubmissionId(), ACTION_COLLEGE_REJECT, STATUS_COLLEGE_AUDIT, STATUS_REJECTED,
                reject.getReason(), reject.getFieldPath());
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.SUBMISSION_COLLEGE_REJECT,
                BIZ_TYPE_SUBMISSION, reject.getSubmissionId(), existing.getSubmissionCode(),
                existing, update, false);
        log.info("册子已被学院驳回：submissionId={}, reason={}", reject.getSubmissionId(), reject.getReason());
        return R.ok(null, ACTION_NAME_REJECT + "成功，已退回专业修改");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> unlock(SubmissionUnlock unlock)
    {
        EvalSubmission existing = selectExisting(unlock.getSubmissionId());
        if (existing == null)
        {
            return R.fail("解锁失败，没有此册子");
        }
        // 解锁是教务处的兜底动作：把已锁定或已驳回的册子放回可编辑
        if (!STATUS_LOCKED.equals(existing.getStatus()) && !STATUS_REJECTED.equals(existing.getStatus()))
        {
            return R.fail(StringUtils.format("解锁失败，册子当前状态为「{}」，只有已锁定或已驳回的册子可以解锁",
                    statusLabel(existing.getStatus())));
        }
        if (StringUtils.isEmpty(unlock.getReason()) || StringUtils.isBlank(unlock.getReason().trim()))
        {
            return R.fail("解锁失败，解锁理由不能为空");
        }

        EvalSubmission update = new EvalSubmission();
        update.setSubmissionId(unlock.getSubmissionId());
        update.setStatus(STATUS_DRAFT);
        // lock_time 置空必须用 UpdateWrapper：updateById 会忽略 null 字段
        boolean ok = submissionMapper.update(update, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<EvalSubmission>()
                .eq(EvalSubmission::getSubmissionId, unlock.getSubmissionId())
                .set(EvalSubmission::getLockTime, null)) > 0;
        if (!ok)
        {
            throw new ServiceException("解锁册子失败");
        }

        writeLog(unlock.getSubmissionId(), ACTION_UNLOCK, existing.getStatus(), STATUS_DRAFT, unlock.getReason());
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.SUBMISSION_UNLOCK,
                BIZ_TYPE_SUBMISSION, unlock.getSubmissionId(), existing.getSubmissionCode(),
                existing, update, true);
        log.warn("册子已解锁（敏感操作）：submissionId={}, 原状态={}, 理由={}",
                unlock.getSubmissionId(), existing.getStatus(), unlock.getReason());
        return R.ok(null, ACTION_NAME_UNLOCK + "成功");
    }

    @Override
    public R<List<SubmissionLogVo>> logs(Long submissionId)
    {
        EvalSubmission submission = selectExisting(submissionId);
        if (submission == null)
        {
            return R.fail("查询失败，没有此册子");
        }
        // 可见性守卫（2026-09-29 补）：留痕含驳回理由、字段路径与操作人姓名/角色，
        // 属册子私有内容。此前缺守卫，持 sztb:submission:query 的角色换个 ID 即可读到
        // 别专业的完整流转记录（Controller 注释同样已声称有守卫，代码没跟上）。
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return R.fail(denied);
        }
        List<EvalSubmissionLog> logs = submissionLogMapper.selectList(
                new LambdaQueryWrapper<EvalSubmissionLog>()
                        .eq(EvalSubmissionLog::getSubmissionId, submissionId)
                        .orderByAsc(EvalSubmissionLog::getOperateTime)
                        .orderByAsc(EvalSubmissionLog::getLogId));
        List<SubmissionLogVo> vos = SubmissionMapping.INSTANCE.toLogs(logs);
        fillLogLabels(vos);
        return R.ok(vos);
    }

    // ==================================================================
    // 打包（四图一表整包对外出口，前端按需拉取）
    // 订正（2026-09-28）：原先记作「供 B 线取用」，实际 B 线冻结快照走自己的
    // EvalSubmissionMapper 取数，从不调用本方法
    // ==================================================================

    @Override
    public R<FillPackageVo> pack(Long submissionId)
    {
        EvalSubmission submission = selectExisting(submissionId);
        if (submission == null)
        {
            return R.fail("打包失败，没有此册子");
        }
        // 行级：整包含 6 张表的正文，按 ID 直取必须复核归属，否则拿到任意 submissionId 就能拉走整包。
        // 教务处在 visibleError 里是 unrestricted（sys_user_ext 无绑定），不受影响。
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return R.fail("打包失败，" + denied);
        }
        FillCheckContext ctx = checkEngine.assemble(submissionId);
        FillPackageVo vo = new FillPackageVo();
        vo.setSubmissionId(submissionId);
        vo.setSubmission(toVo(submission));
        vo.setIndustryMaps(toIndustryMapVos(ctx));
        vo.setEvidences(toEvidenceVos(ctx));
        vo.setPosts(toPostMapVos(ctx));
        vo.setPostEnterprises(toPostEnterpriseVos(ctx));
        vo.setCourseMaps(PostCourseMappingOf(ctx));
        vo.setAbilities(AbilitySelfMapping.INSTANCE.toVoList(ctx.getAbilitySelves()));
        vo.setPackagedAt(DateUtils.getNowDate());
        return R.ok(vo);
    }

    // ==================================================================
    // 编辑守卫
    // ==================================================================

    @Override
    public String visibleError(Long submissionId)
    {
        EvalSubmission submission = selectExisting(submissionId);
        if (submission == null)
        {
            return "没有此册子";
        }
        return permissionSupport.visibleError(submission);
    }

    @Override
    public String editableError(Long submissionId)
    {
        EvalSubmission submission = selectExisting(submissionId);
        if (submission == null)
        {
            return "没有此册子";
        }
        return editableError(submission);
    }

    /**
     * 编辑守卫（按已取到的册子实体走，省掉调用方重复一次 selectById）
     *
     * <p>判定顺序：<b>归属 → 批次阶段 → 册子状态</b>。
     * <ul>
     *   <li>归属必须最先，否则会把「这不是你的册子」泄露成「你的册子已锁定」，
     *       让人误以为是自己的册子被锁了；</li>
     *   <li>阶段排在状态之前，是因为阶段比状态更「上游」：册子处于 locked 但批次已进
     *       评审期时，旧文案「请联系学院退回或教务处解锁」是**误导**——这两条路在评审期
     *       都已经走不通了，真正的出路是教务处回退批次。</li>
     * </ul>
     *
     * @param submission 册子实体（非空）
     * @return 不允许编辑时返回可直接展示的中文原因，允许返回 null
     */
    private String editableError(EvalSubmission submission)
    {
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return denied;
        }
        String stageDenied = stageEditableError(submission.getBatchId());
        if (stageDenied != null)
        {
            return stageDenied;
        }
        // 状态判定只有一份，见 FillSubmissionStatus——那里同时被耗时上报等服务复用，
        // 抽出去也顺带打断了「册子服务 ↔ 耗时服务」的循环依赖
        return FillSubmissionStatus.editableError(submission.getStatus());
    }

    /**
     * 批次阶段维度的编辑守卫 —— 填报的硬边界画在<b>评审期</b>，不是快照定格
     *
     * <p><b>为什么边界线不是 snapshot</b>：定格是**按册子**发生的，
     * {@code eval_snapshot} 的唯一键 {@code (batch_id, major_id, snapshot_version)}
     * 本就允许多版本；批次阶段只管「定格窗口」的开闭。而「任何未定格册子都进不了评审期」
     * 这件事由 {@code EvalBatchServiceImpl#changeStage} 的快照守卫
     * （snapshot → reviewing 前点名未定格专业）硬保证。两者叠加后的不变式是：
     * <b>只要评审还没开始，改的都是还没被任何人评分的数据</b>。
     *
     * <p>若把边界提前到 snapshot，漏填的专业会陷入死结：册子不可编辑 → 提交不了 →
     * 学院初审不了 → 永远定格不了 → 批次被快照守卫**永久**卡在 snapshot 门口，
     * 只能靠教务处逆向回退救场（实锤：2026-10-08 批次 10 因此被回退两次，
     * 阶段留痕理由「部分专业未填写」）。
     *
     * <p><b>fail-open 说明</b>：批次取不到或阶段值非法时不拦，退回「只看册子状态」的原行为。
     * 阶段列在库中是 {@code NOT NULL DEFAULT 'prepare'}，且写入侧有
     * {@code SztbBatchStages.isValid} 校验，取不到阶段属于数据异常；此时宁可少拦，
     * 也不要让一个脏阶段值把所有专业的填报入口一次堵死。
     *
     * @param batchId 批次ID
     * @return 不允许编辑时返回中文原因，允许（含无法判定）返回 null
     */
    private String stageEditableError(Long batchId)
    {
        EvalBatch batch = batchId == null ? null : batchMapper.selectById(batchId);
        if (batch == null || !SztbBatchStages.isValid(batch.getStage()))
        {
            return null;
        }
        if (!SztbBatchStages.isAtOrAfter(batch.getStage(), SztbBatchStages.REVIEWING))
        {
            return null;
        }
        return StringUtils.format(
                "批次已进入评审及之后阶段（当前阶段：{}），填报内容不再接受修改；如需补充，请联系教务处将批次回退到填报期",
                batch.getStage());
    }

    @Override
    public EvalSubmission selectExisting(Long submissionId)
    {
        return submissionId == null ? null : submissionMapper.selectById(submissionId);
    }

    // ==================================================================
    // 私有工具
    // ==================================================================


    /** 写一条流转留痕（operate_time NOT NULL 且无自动填充，必须显式赋值） */
    private void writeLog(Long submissionId, String action, String fromStatus, String toStatus, String reason)
    {
        writeLog(submissionId, action, fromStatus, toStatus, reason, null);
    }

    private void writeLog(Long submissionId, String action, String fromStatus, String toStatus,
                          String reason, String fieldPath)
    {
        EvalSubmissionLog entity = new EvalSubmissionLog();
        entity.setSubmissionId(submissionId);
        entity.setAction(action);
        entity.setFromStatus(fromStatus);
        entity.setToStatus(toStatus);
        entity.setOperatorUserId(permissionSupport.currentUserId());
        entity.setOperatorRole(currentUserType());
        entity.setReason(reason);
        entity.setFieldPath(fieldPath);
        entity.setOperateTime(DateUtils.getNowDate());
        submissionLogMapper.insert(entity);
    }

    /** 取当前用户的业务身份（sys_user_ext.user_type），取不到返回 null */
    private String currentUserType()
    {
        Long userId = permissionSupport.currentUserId();
        return userId == null ? null : orgNameMapper.selectUserTypeByUserId(userId);
    }

    // ---- VO 组装 ----

    private List<SubmissionVo> toVoList(List<EvalSubmission> list)
    {
        List<SubmissionVo> vos = SubmissionMapping.INSTANCE.to(list);
        fillSubmissionNames(vos);
        for (SubmissionVo vo : vos)
        {
            vo.setStatusLabel(statusLabel(vo.getStatus()));
        }
        return vos;
    }

    private SubmissionVo toVo(EvalSubmission submission)
    {
        SubmissionVo vo = SubmissionMapping.INSTANCE.to(submission);
        fillSubmissionNames(Collections.singletonList(vo));
        vo.setStatusLabel(statusLabel(vo.getStatus()));
        vo.setProgress(buildProgress(submission.getSubmissionId()));
        return vo;
    }

    /** 批量补展示名——先收集 ID 再一次性取回，避免逐行查库 */
    private void fillSubmissionNames(List<SubmissionVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Map<Long, String> majorNames = orgNameService.majorNames(ids(vos, SubmissionVo::getMajorId));
        Map<Long, String> collegeNames = orgNameService.collegeNames(ids(vos, SubmissionVo::getCollegeId));
        Set<Long> batchIds = ids(vos, SubmissionVo::getBatchId);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> batchStages = batchStages(batchIds);
        Map<Long, String> yearNames = orgNameService.yearNames(ids(vos, SubmissionVo::getYearId));
        Map<Long, String> userNames = orgNameService.userNames(ids(vos, SubmissionVo::getOwnerUserId));
        for (SubmissionVo vo : vos)
        {
            vo.setMajorName(majorNames.get(vo.getMajorId()));
            vo.setCollegeName(collegeNames.get(vo.getCollegeId()));
            vo.setBatchName(batchNames.get(vo.getBatchId()));
            // 阶段随名字一起回填：两者都来自 eval_batch，单独再查一次纯属浪费
            vo.setBatchStage(vo.getBatchId() == null ? null : batchStages.get(vo.getBatchId()));
            vo.setYearName(yearNames.get(vo.getYearId()));
            vo.setOwnerName(vo.getOwnerUserId() == null ? null : userNames.get(vo.getOwnerUserId()));
        }
    }

    /**
     * 批量取批次阶段（batchId → stage）
     *
     * <p>不从 {@code orgNameService} 走：那儿只有 batchNames，为拿一个 stage 再单独加一个
     * 「名字接口」会把那个类的语义撑歪（它管的是展示名）。本类已经注入了 batchMapper，
     * 直接按主键批量取，一次查询解决问题。
     */
    private Map<Long, String> batchStages(Set<Long> batchIds)
    {
        if (batchIds == null || batchIds.isEmpty())
        {
            return Collections.emptyMap();
        }
        return batchMapper.selectBatchIds(batchIds).stream()
                .filter(b -> b.getBatchId() != null)
                .collect(Collectors.toMap(EvalBatch::getBatchId, b -> StringUtils.isEmpty(b.getStage()) ? "" : b.getStage(),
                        (a, b) -> a));
    }

    /**
     * 标记「该专业当前在办的那一份册子」（{@link SubmissionVo#getCurrent()}）
     *
     * <p>一个专业可以同时挂着十几份册子（跨批次、跨学年）。前端进填报页时带的是 majorId，
     * 整份列表捞回去由前端自己挑——而「进填报」的入口只带 majorId、不带批次，挑出来的
     * 就可能不是用户刚在填的那一份（实测：挑到过被驳回的往届批次，页面上冒出别的批次的
     * 产业链数据）。所以**判定规则只留服务端一份**，前端不必再猜。
     *
     * <p>规则：候选 = 阶段在 filling ~ list_lock 之间的批次（排除 archived 与 prepare：
     * 归档批次是历史，筹备期批次还没派活、里面的册子只可能是手动生成的）；
     * 取阶段序位最小的（填报期优先于已快照/已审定的批次），同阶段取批次号最大的。
     * 一个专业没有候选册子时一份都不标——**不拿 archived 的册子充数**：
     * 标错比不标更糟，前端宁可走它自己的兜底。
     *
     * <p>按 majorId 分组，故台账页一次列多个专业时每个专业各标中一份。
     */
    private void markCurrent(List<SubmissionVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Map<Long, SubmissionVo> bestByMajor = new HashMap<>();
        for (SubmissionVo vo : vos)
        {
            vo.setCurrent(false);
            if (vo.getMajorId() == null)
            {
                continue;
            }
            int order = SztbBatchStages.ordinal(vo.getBatchStage());
            // 只有 filling ~ list_lock 段是「在办」；-1（阶段未知）与 prepare/archived 都不是
            if (order < SztbBatchStages.ordinal(SztbBatchStages.FILLING)
                    || order > SztbBatchStages.ordinal(SztbBatchStages.LIST_LOCK))
            {
                continue;
            }
            SubmissionVo best = bestByMajor.get(vo.getMajorId());
            if (best == null || isBetter(vo, best, order))
            {
                bestByMajor.put(vo.getMajorId(), vo);
            }
        }
        for (SubmissionVo best : bestByMajor.values())
        {
            best.setCurrent(true);
        }
    }

    /** 阶段序位更小者优先；同阶段比批次号，大者优先（与前端「批次号最大」的老口径同向） */
    private boolean isBetter(SubmissionVo candidate, SubmissionVo best, int candidateOrder)
    {
        int bestOrder = SztbBatchStages.ordinal(best.getBatchStage());
        if (candidateOrder != bestOrder)
        {
            return candidateOrder < bestOrder;
        }
        return nullToZero(candidate.getBatchId()) > nullToZero(best.getBatchId());
    }

    private long nullToZero(Long value)
    {
        return value == null ? 0L : value;
    }

    private <T> Set<Long> ids(List<T> list, java.util.function.Function<T, Long> getter)
    {
        return list.stream().map(getter).filter(java.util.Objects::nonNull).collect(Collectors.toSet());
    }

    /** 组装填报进度：四步（产业图 / 岗位图 / 能力表 / 预检提交），percent 用于提交按钮置灰 */
    private SubmissionProgressVo buildProgress(Long submissionId)
    {
        FillCheckContext ctx = checkEngine.assemble(submissionId);
        FillCheckReport report = checkEngine.inspect(ctx);

        boolean industryDone = noBlock(report, CODE_PREFIX_INDUSTRY);
        // 三级映射（courseMap.gap）并入「岗位图」这一步，不是能力表：菜单 2299「岗位图」
        // 页签下挂的正是 sztb:postCourseMap:* 那 5 个按钮（sql/sztb-seed-a-line-m04.sql），
        // 缺口动作漏填是 BLOCK，必须让用户实际要去的那一步变红，
        // 否则进度条上三步全绿却提交不了，看不出该补哪里
        boolean postDone = noBlock(report, CODE_PREFIX_POST) && noBlock(report, CODE_PREFIX_COURSE_MAP);
        boolean capabilityDone = noBlock(report, CODE_PREFIX_ABILITY);
        boolean reviewDone = report.passed();

        warnUnknownPrefix(report, submissionId);

        SubmissionProgressVo vo = new SubmissionProgressVo();
        vo.setIndustryDone(industryDone);
        vo.setPostDone(postDone);
        vo.setCapabilityDone(capabilityDone);
        List<FillStepVo> steps = new ArrayList<>();
        steps.add(new FillStepVo("industry", "产业图", industryDone));
        steps.add(new FillStepVo("post", "岗位图", postDone));
        steps.add(new FillStepVo("capability", "能力表", capabilityDone));
        steps.add(new FillStepVo("review", "预检提交", reviewDone));
        vo.setSteps(steps);
        long done = steps.stream().filter(s -> Boolean.TRUE.equals(s.getDone())).count();
        vo.setPercent((int) (done * 100 / steps.size()));
        return vo;
    }

    /** 该前缀下是否没有硬校验失败项 */
    private boolean noBlock(FillCheckReport report, String codePrefix)
    {
        return report.getBlocks().stream().noneMatch(b -> b.getCode() != null && b.getCode().startsWith(codePrefix));
    }

    /**
     * 兜底：硬校验码若不落在任何进度步骤的前缀里，它会「不影响任何一步、却卡死预检提交」
     *
     * <p>courseMap.gap 就是这么漏掉的——它没被算进能力表那一步，于是能力表亮着绿、
     * 用户却怎么也提交不了，界面上还看不出该去补哪里。这里只报警不改口径：
     * 正确的修法是把该码归入 {@link #buildProgress} 里对应的步骤。
     */
    private void warnUnknownPrefix(FillCheckReport report, Long submissionId)
    {
        for (FillCheckItem block : report.getBlocks())
        {
            String code = block.getCode();
            if (code == null || code.startsWith(CODE_PREFIX_INDUSTRY) || code.startsWith(CODE_PREFIX_POST)
                    || code.startsWith(CODE_PREFIX_ABILITY) || code.startsWith(CODE_PREFIX_COURSE_MAP))
            {
                continue;
            }
            log.warn("硬校验码 {} 不属于任何进度步骤：它会卡死「预检提交」却不点亮任何一步，"
                    + "请在 buildProgress 中归入对应步骤。submissionId={}", code, submissionId);
        }
    }

    private FillCheckReportVo toReportVo(FillCheckReport report)
    {
        FillCheckReportVo vo = new FillCheckReportVo();
        vo.setPassed(report.passed());
        vo.setBlocks(report.getBlocks().stream().map(this::toItemVo).collect(Collectors.toList()));
        vo.setWarns(report.getWarns().stream().map(this::toItemVo).collect(Collectors.toList()));
        return vo;
    }

    private FillCheckItemVo toItemVo(FillCheckItem item)
    {
        FillCheckItemVo vo = new FillCheckItemVo();
        vo.setCode(item.getCode());
        vo.setLevel(item.getLevel() == null ? null : item.getLevel().name());
        vo.setMessage(item.getMessage());
        vo.setTarget(item.getTarget());
        return vo;
    }

    private FillRuntimeParamVo runtimeParams()
    {
        FillRuntimeParamVo vo = new FillRuntimeParamVo();
        vo.setIdleMinutes(intParam(SztbParamKeys.FILL_IDLE_MINUTES, 10));
        vo.setTipBelowStar(intParam(SztbParamKeys.FILL_TIP_BELOW_STAR, 3));
        vo.setChainEvidenceMin(intParam(SztbParamKeys.FILL_CHAIN_EVIDENCE_MIN, 3));
        vo.setChainDragonMin(intParam(SztbParamKeys.FILL_CHAIN_DRAGON_MIN, 1));
        vo.setPostSampleMin(intParam(SztbParamKeys.FILL_POST_SAMPLE_MIN, 3));
        vo.setPostSourceKinds(intParam(SztbParamKeys.FILL_POST_SOURCE_KINDS, 2));
        vo.setElapsedBaseline(intParam(SztbParamKeys.FILL_ELAPSED_BASELINE, 480));
        return vo;
    }

    private List<IndustryMapVo> toIndustryMapVos(FillCheckContext ctx)
    {
        List<IndustryMapVo> vos = IndustryMapMapping.INSTANCE.toVoList(ctx.getIndustryMaps());
        fillChainLabels(vos, ctx);
        // 证据行已在上下文里按 mapId 分好组，这里逐链转换后直接挂上，不必再分组一次
        for (IndustryMapVo vo : vos)
        {
            List<IndustryEvidenceVo> evidences = IndustryMapMapping.INSTANCE.toEvidenceVoList(
                    ctx.getEvidencesByMap().getOrDefault(vo.getMapId(), new ArrayList<>()));
            fillIndustryEvidenceNames(evidences);
            vo.setEvidences(evidences);
            // 切入位置是多选串：聚合接口同样要给拆好的列表，否则前端只能自己拆
            // （label 本接口历来不回填，前端有 voDictLabel 兜底，此处不扩大改动面）
            vo.setSchoolPositionList(SchoolPositionUtils.split(vo.getSchoolPosition()));
        }
        return vos;
    }

    private List<IndustryEvidenceVo> toEvidenceVos(FillCheckContext ctx)
    {
        List<IndustryEvidenceVo> vos = IndustryMapMapping.INSTANCE.toEvidenceVoList(
                ctx.getEvidencesByMap().values().stream().flatMap(List::stream).collect(Collectors.toList()));
        fillIndustryEvidenceNames(vos);
        return vos;
    }

    private List<PostMapVo> toPostMapVos(FillCheckContext ctx)
    {
        List<PostMapVo> vos = PostMapMapping.INSTANCE.toVoList(ctx.getPosts());
        Map<Long, List<PostEnterpriseVo>> entVos = PostMapMapping.INSTANCE.toEnterpriseVoList(
                        ctx.getPostEntsByPost().values().stream().flatMap(List::stream).collect(Collectors.toList()))
                .stream().collect(Collectors.groupingBy(PostEnterpriseVo::getPostId));
        fillPostEnterpriseNames(entVos.values().stream().flatMap(List::stream).collect(Collectors.toList()));
        for (PostMapVo vo : vos)
        {
            vo.setEnterprises(entVos.getOrDefault(vo.getPostId(), new ArrayList<>()));
            vo.setSourceFlagList(splitFlags(vo.getSourceFlags()));
        }
        return vos;
    }

    private List<PostEnterpriseVo> toPostEnterpriseVos(FillCheckContext ctx)
    {
        List<PostEnterpriseVo> vos = PostMapMapping.INSTANCE.toEnterpriseVoList(
                ctx.getPostEntsByPost().values().stream().flatMap(List::stream).collect(Collectors.toList()));
        fillPostEnterpriseNames(vos);
        return vos;
    }

    private List<PostCourseMapVo> PostCourseMappingOf(FillCheckContext ctx)
    {
        return PostCourseMapMapping.INSTANCE.toVoList(
                ctx.getCourseMapsByPost().values().stream().flatMap(List::stream).collect(Collectors.toList()));
    }

    /** 批量补链上证据企业的展示名（页面上只显示企业名，不显示 entId） */
    private void fillIndustryEvidenceNames(List<IndustryEvidenceVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Map<Long, String> names = orgNameService.enterpriseNames(
                vos.stream().map(IndustryEvidenceVo::getEntId)
                        .filter(java.util.Objects::nonNull).collect(Collectors.toSet()));
        for (IndustryEvidenceVo vo : vos)
        {
            vo.setEntName(vo.getEntId() == null ? null : names.get(vo.getEntId()));
        }
    }

    /** 批量补岗位样本企业的展示名 */
    private void fillPostEnterpriseNames(List<PostEnterpriseVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Map<Long, String> names = orgNameService.enterpriseNames(
                vos.stream().map(PostEnterpriseVo::getEntId)
                        .filter(java.util.Objects::nonNull).collect(Collectors.toSet()));
        for (PostEnterpriseVo vo : vos)
        {
            vo.setEntName(vo.getEntId() == null ? null : names.get(vo.getEntId()));
        }
    }

    private void fillChainLabels(List<IndustryMapVo> vos, FillCheckContext ctx)
    {
        for (IndustryMapVo vo : vos)
        {
            vo.setChainName(ctx.getChainNames().get(vo.getChainId()));
            if (vo.getGrowthLinkId() != null && vo.getGrowthLinkId() == 0L)
            {
                vo.setGrowthLinkId(null);
            }
        }
    }

    private List<String> splitFlags(String flags)
    {
        if (StringUtils.isEmpty(flags))
        {
            return new ArrayList<>();
        }
        return Arrays.stream(flags.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotEmpty)
                .distinct()
                .collect(Collectors.toList());
    }

    private void fillLogLabels(List<SubmissionLogVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        for (SubmissionLogVo vo : vos)
        {
            vo.setActionLabel(sztbDictMapper.selectDictLabel(SztbDictTypes.SUBMISSION_ACTION, vo.getAction()));
        }
        Map<Long, String> userNames = orgNameService.userNames(
                vos.stream().map(SubmissionLogVo::getOperatorUserId)
                        .filter(java.util.Objects::nonNull).collect(Collectors.toSet()));
        for (SubmissionLogVo vo : vos)
        {
            vo.setOperatorName(vo.getOperatorUserId() == null ? null : userNames.get(vo.getOperatorUserId()));
        }
    }

    /** 状态中文标签，取不到字典时回退为原值（不要让台账显示空白） */
    private String statusLabel(String status)
    {
        if (StringUtils.isEmpty(status))
        {
            return status;
        }
        String label = sztbDictMapper.selectDictLabel(SztbDictTypes.SUBMISSION_STATUS, status);
        return StringUtils.isEmpty(label) ? status : label;
    }

    private int intParam(String key, int defaultValue)
    {
        BigDecimal value = evalParamService.getDecimal(key, BigDecimal.valueOf(defaultValue));
        return value == null ? defaultValue : value.intValue();
    }

    private Long toLong(Object value)
    {
        if (value == null)
        {
            return null;
        }
        if (value instanceof Number)
        {
            return ((Number) value).longValue();
        }
        try
        {
            return Long.parseLong(value.toString());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }
}
