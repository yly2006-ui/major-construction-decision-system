package com.ruoyi.sztb.fill.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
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
import com.ruoyi.sztb.fill.domain.create.PostEnterpriseBatchCreate;
import com.ruoyi.sztb.fill.domain.create.PostMapCreate;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.domain.query.PostEnterpriseQuery;
import com.ruoyi.sztb.fill.domain.query.PostMapQuery;
import com.ruoyi.sztb.fill.domain.update.PostMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.PostEnterpriseVo;
import com.ruoyi.sztb.fill.domain.vo.PostMapVo;
import com.ruoyi.sztb.fill.mapper.FillIndustryMapMapper;
import com.ruoyi.sztb.fill.mapper.FillPostCourseMapMapper;
import com.ruoyi.sztb.fill.mapper.FillPostEnterpriseMapper;
import com.ruoyi.sztb.fill.mapper.FillPostMapMapper;
import com.ruoyi.sztb.fill.mapping.PostMapMapping;
import com.ruoyi.sztb.fill.service.IFillDerivedColumnService;
import com.ruoyi.sztb.fill.service.IPostMapService;
import com.ruoyi.sztb.fill.service.ISubmissionService;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.mapper.DimChainLinkMapper;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.org.mapper.DimSampleEnterpriseMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;

/**
 * 岗位图服务实现（模块 04 / T04-3）
 *
 * <p>主资源是核心岗位清单，子资源是每岗的样本企业。样本企业<b>没有编辑接口</b>：
 * 一行只有「企业 + 佐证」两个可变内容，改就是删旧增新，整体替换（{@link #replaceSamples}）
 * 比逐个增删更贴合前端「多选后一次保存」，也天然处理了取消勾选。
 *
 * <p><b>写方法第一行都是编辑守卫</b>，且所有 {@code R.fail} 都排在第一次写库之前——
 * {@code R.fail} 是 return 不是抛异常，中途返回不会回滚已写入的行。
 * 样本企业的整体替换因此写成「先把整批校验完，再清空、再插入」。
 *
 * <p><b>读方法同样有守卫</b>（{@code submissionService.visibleError}）：本表的隔离键是
 * {@code submission_id}，但明细接口是按 {@code postId} 直取的，光有隔离键挡不住
 * 「拿别人的 ID 改一下 URL」。故 detail 由 ID 反查所属册子后校验，列表要么校验入参里的
 * 册子、要么按 postId 反查——定位不到唯一一份册子时直接拒绝，不查数据。
 *
 * <p><b>派生列回填分两处</b>：{@code sample_count / sample_ok_flag / edu_warn_flag /
 * bias_warn_flag} 走 {@link IFillDerivedColumnService}（它的判定要看整份册子，
 * 比如「全部岗位学历都偏低」是册子级结论，单看一行算不出来）；
 * {@code source_enough_flag} 只有本岗位一个入参（来源类别数）就能算，
 * 由派生列服务之外的这一步直接走 Mapper 回填，阈值取参数
 * {@code evidenceFloor.postSourceKinds}（默认 2），与参数定义里的默认值一致。
 *
 * @author ocy
 */
@Service
public class PostMapServiceImpl implements IPostMapService
{
    private static final Logger log = LoggerFactory.getLogger(PostMapServiceImpl.class);

    /** 标志位 */
    private static final String FLAG_NO = "0";

    /** 主数据状态值 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 岗位数据来源「证据充分」所需类别数的兜底值，与 eval_param_def 的默认值一致 */
    private static final int DEFAULT_POST_SOURCE_KINDS = 2;

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE_POST = "fill_post_map";
    private static final String BIZ_TYPE_SAMPLE = "fill_post_enterprise";

    /** 动作名（拼「xx成功 / xx失败」） */
    private static final String ACTION_ADD = "新增";
    private static final String ACTION_EDIT = "编辑";
    private static final String ACTION_DELETE = "删除";
    private static final String ACTION_SAVE = "保存";

    /** 列表接口定位不到唯一一份册子时的统一提示 */
    private static final String DENIED_NO_SUBMISSION = "查询失败，请指定册子";

    @Autowired
    private FillPostMapMapper postMapMapper;

    @Autowired
    private FillPostEnterpriseMapper postEnterpriseMapper;

    @Autowired
    private FillPostCourseMapMapper postCourseMapMapper;

    @Autowired
    private FillIndustryMapMapper industryMapMapper;

    @Autowired
    private DimIndustryChainMapper chainMapper;

    @Autowired
    private DimChainLinkMapper chainLinkMapper;

    @Autowired
    private DimSampleEnterpriseMapper enterpriseMapper;

    @Autowired
    private ISubmissionService submissionService;

    @Autowired
    private IFillDerivedColumnService derivedColumnService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IOrgNameService orgNameService;

    @Autowired
    private IBizAuditService bizAuditService;

    // ==================================================================
    // 台账与详情
    // ==================================================================

    @Override
    public TableDataInfo<PostMapVo> pageQuery(PostMapQuery query)
    {
        // 可见性校验排在查数据之前：submission_id 只保证「按这一份册子过滤」，
        // 不保证「这一份册子动得了」——别专业的册子ID 一样能查出人家的岗位清单
        Page<?> pendingPage = PageSupport.detachPendingPage();
        Long submissionId = query.getSubmissionId();
        String denied = submissionId == null ? DENIED_NO_SUBMISSION
                : submissionService.visibleError(submissionId);
        if (denied != null)
        {
            return PageSupport.deniedPage(denied);
        }
        PageSupport.rearm(pendingPage);

        LambdaQueryWrapper<FillPostMap> lqw = new LambdaQueryWrapper<>();
        // 册子ID 是隔离键，无条件带上：传空时生成 = NULL，一行都查不出来（fail-closed）
        lqw.eq(FillPostMap::getSubmissionId, submissionId);
        lqw.eq(query.getChainId() != null, FillPostMap::getChainId, query.getChainId());
        lqw.eq(query.getLinkId() != null, FillPostMap::getLinkId, query.getLinkId());
        lqw.eq(StringUtils.isNotEmpty(query.getEduReq()), FillPostMap::getEduReq, query.getEduReq());
        lqw.orderByAsc(FillPostMap::getPostId);

        List<FillPostMap> list = postMapMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();

        List<PostMapVo> vos = PostMapMapping.INSTANCE.toVoList(list);
        fillPostNames(vos);
        // 列表也带样本企业：前端要就地展示「这家岗位挂了几家、够不够 3 家」，
        // 用一次 in 查询批量取回再按 postId 分组，不逐行查（N+1）
        fillEnterprises(vos);
        return new TableDataInfo<>(vos, total);
    }

    @Override
    public R<PostMapVo> detail(Long postId)
    {
        // 按主键直取的行，取到后反查所属册子再判可见性：不判的话改一下 URL 里的 postId
        // 就能读到别专业册子里的岗位、样本企业与三级映射
        FillPostMap post = postId == null ? null : postMapMapper.selectById(postId);
        if (post == null)
        {
            return R.fail("查询失败，没有此岗位");
        }
        String denied = submissionService.visibleError(post.getSubmissionId());
        if (denied != null)
        {
            return R.fail(denied);
        }
        PostMapVo vo = PostMapMapping.INSTANCE.toVo(post);
        fillPostNames(Collections.singletonList(vo));
        vo.setEnterprises(enterprisesOfPost(
                postEnterpriseMapper.selectList(new LambdaQueryWrapper<FillPostEnterprise>()
                        .eq(FillPostEnterprise::getPostId, postId)
                        .orderByAsc(FillPostEnterprise::getSeqNo)
                        .orderByAsc(FillPostEnterprise::getId))));
        return R.ok(vo);
    }

    // ==================================================================
    // 岗位的写操作
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(PostMapCreate create)
    {
        Long submissionId = create.getSubmissionId();
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }

        // 岗位名入库前归一化：uk_fpm_sub_post 采的是岗位名文本，
        // 「大数据工程师」与「大数据工程师 」会被当成两个岗位，库里不做 trim，只能在这一层做
        String postName = StringUtils.trim(create.getPostName());
        String invalid = validatePost(submissionId, postName, create.getChainId(), create.getLinkId(),
                create.getEduReq(), create.getSourceFlags(), create.getPostTaskDesc(), null);
        if (invalid != null)
        {
            return R.fail(ACTION_ADD + "失败，" + invalid);
        }

        FillPostMap post = new FillPostMap();
        post.setSubmissionId(submissionId);
        post.setPostName(postName);
        post.setChainId(create.getChainId());
        post.setLinkId(create.getLinkId());
        post.setEduReq(create.getEduReq());
        post.setPostTaskDesc(create.getPostTaskDesc());
        post.setTrendText(create.getTrendText());
        post.setSourceFlags(create.getSourceFlags());
        // 派生列初值：新岗位还没有样本企业，显式写 0/0 免得列表页在首次回填前显示空白
        post.setSampleCount(0);
        post.setSampleOkFlag(FLAG_NO);
        post.setSourceEnoughFlag(FLAG_NO);
        post.setEduWarnFlag(FLAG_NO);
        post.setBiasWarnFlag(FLAG_NO);

        if (postMapMapper.insert(post) <= 0)
        {
            throw new ServiceException(StringUtils.format("新增岗位失败：submissionId={}, postName={}",
                    submissionId, postName));
        }

        refreshDerived(post);
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_MAP_ADD, BIZ_TYPE_POST,
                post.getPostId(), postName, null, post, false);
        log.info("岗位已新增：postId={}, submissionId={}, postName={}",
                post.getPostId(), submissionId, postName);
        return R.to(true, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updatePost(PostMapUpdate update)
    {
        // 主键由 @NotNull 前置拦截，这里仍判一次空：MP 的 selectById 收到 null 主键会直接抛
        FillPostMap existing = update.getPostId() == null ? null : postMapMapper.selectById(update.getPostId());
        String err = submissionService.editableError(existing == null ? null : existing.getSubmissionId());
        if (err != null)
        {
            return R.fail(existing == null ? ACTION_EDIT + "失败，没有此岗位" : err);
        }

        // 岗位名不在入参里（改走删旧增新），故唯一性不用再查；校验的是本次要改的归属与字典
        String invalid = validatePost(existing.getSubmissionId(), existing.getPostName(), update.getChainId(),
                update.getLinkId(), update.getEduReq(), update.getSourceFlags(), update.getPostTaskDesc(),
                existing);
        if (invalid != null)
        {
            return R.fail(ACTION_EDIT + "失败，" + invalid);
        }

        // 部分更新：只组装入参里带了的字段，updateById 忽略 null，未传字段保持原值
        FillPostMap patch = new FillPostMap();
        patch.setPostId(update.getPostId());
        patch.setChainId(update.getChainId());
        patch.setLinkId(update.getLinkId());
        patch.setEduReq(update.getEduReq());
        patch.setPostTaskDesc(update.getPostTaskDesc());
        patch.setTrendText(update.getTrendText());
        patch.setSourceFlags(update.getSourceFlags());
        if (postMapMapper.updateById(patch) <= 0)
        {
            throw new ServiceException(StringUtils.format("修改岗位失败：postId={}", update.getPostId()));
        }

        FillPostMap updated = postMapMapper.selectById(update.getPostId());
        refreshDerived(updated);
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_MAP_EDIT, BIZ_TYPE_POST,
                update.getPostId(), existing.getPostName(), existing, updated, false);
        log.info("岗位已修改：postId={}, submissionId={}", update.getPostId(), existing.getSubmissionId());
        return R.to(true, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> remove(List<Long> postIds)
    {
        if (postIds == null || postIds.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，岗位ID不能为空");
        }
        List<FillPostMap> posts = postMapMapper.selectBatchIds(postIds);
        if (posts == null || posts.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，没有此岗位");
        }

        Long submissionId = posts.get(0).getSubmissionId();
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }
        for (FillPostMap post : posts)
        {
            if (!Objects.equals(submissionId, post.getSubmissionId()))
            {
                return R.fail(ACTION_DELETE + "失败，所选岗位不属于同一份册子，请刷新后重试");
            }
        }

        List<Long> ids = posts.stream().map(FillPostMap::getPostId).collect(Collectors.toList());
        // 级联三张表：样本企业与三级映射都只挂 post_id（没有 submission_id），
        // 漏删就是按册子再也找不回来的孤儿行
        postEnterpriseMapper.deleteByPostIds(ids);
        postCourseMapMapper.deleteByPostIds(ids);
        postMapMapper.deleteBatchIds(ids);

        // 「全部岗位学历都偏低」是册子级结论，删了岗位要整体重算
        derivedColumnService.refreshPosts(submissionId);

        for (FillPostMap post : posts)
        {
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_MAP_REMOVE, BIZ_TYPE_POST,
                    post.getPostId(), post.getPostName(), post, null, false);
        }
        log.info("岗位已删除（连带样本企业与三级映射）：submissionId={}, 岗位数={}, postIds={}",
                submissionId, posts.size(), ids);
        return R.to(true, null, ACTION_DELETE);
    }

    // ==================================================================
    // 样本企业
    // ==================================================================

    @Override
    public TableDataInfo<PostEnterpriseVo> pageSample(PostEnterpriseQuery query)
    {
        // 样本表没有 submission_id，隔离靠 postId，故只能先按 postId 反查所属册子再判可见性；
        // 入参定位不到唯一一份册子时直接拒绝——宁可让调用方补齐参数，也不把别的册子的样本吐出去
        Page<?> pendingPage = PageSupport.detachPendingPage();
        FillPostMap post = query.getPostId() == null ? null : postMapMapper.selectById(query.getPostId());
        String denied = post == null ? DENIED_NO_SUBMISSION
                : submissionService.visibleError(post.getSubmissionId());
        if (denied != null)
        {
            return PageSupport.deniedPage(denied);
        }
        PageSupport.rearm(pendingPage);

        LambdaQueryWrapper<FillPostEnterprise> lqw = new LambdaQueryWrapper<>();
        // 样本表没有 submission_id，隔离靠 postId；传空时 = NULL 查不出行（fail-closed）
        lqw.eq(FillPostEnterprise::getPostId, query.getPostId());
        lqw.eq(query.getEntId() != null, FillPostEnterprise::getEntId, query.getEntId());
        lqw.orderByAsc(FillPostEnterprise::getSeqNo);
        lqw.orderByAsc(FillPostEnterprise::getId);

        List<FillPostEnterprise> list = postEnterpriseMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();
        return new TableDataInfo<>(enterprisesOfPost(list), total);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> replaceSamples(PostEnterpriseBatchCreate batch)
    {
        FillPostMap post = batch.getPostId() == null ? null : postMapMapper.selectById(batch.getPostId());
        String err = submissionService.editableError(post == null ? null : post.getSubmissionId());
        if (err != null)
        {
            return R.fail(post == null ? ACTION_SAVE + "失败，没有此岗位" : err);
        }

        // 空列表 = 清空该岗位的样本企业（允许）：用户把勾选全部取消就是「一家都不挂」，
        // 这个状态本身是合法的（样本不足只是黄标，不阻断提交）
        List<Long> entIds = batch.getEntIds() == null ? new ArrayList<>() : batch.getEntIds();
        // 入参顺序就是展示顺序，故用 LinkedHashSet 去重但保留首次出现的次序；
        // 重复值若原样入库会撞 uk_fpe_post_ent，让数据库抛 500 给调用方看不懂
        Set<Long> distinctEntIds = new LinkedHashSet<>();
        for (Long entId : entIds)
        {
            if (entId == null)
            {
                return R.fail(ACTION_SAVE + "失败，样本企业ID不能为空");
            }
            distinctEntIds.add(entId);
        }
        // 企业必须存在（BR-ENT-04：只能从共享企业库选，不允许手输企业名）。
        // 一次取回比对数量，避免逐条 selectById
        if (!distinctEntIds.isEmpty())
        {
            List<DimSampleEnterprise> enterprises = enterpriseMapper.selectBatchIds(distinctEntIds);
            if (enterprises == null || enterprises.size() != distinctEntIds.size())
            {
                Set<Long> found = enterprises == null ? new HashSet<>()
                        : enterprises.stream().map(DimSampleEnterprise::getEntId).collect(Collectors.toSet());
                Set<Long> missing = new LinkedHashSet<>(distinctEntIds);
                missing.removeAll(found);
                return R.fail(StringUtils.format(ACTION_SAVE + "失败，样本企业不存在：{}", missing));
            }
        }

        // 先整体校验完再清空重挂：中途 return 不会回滚，先删后校会留下「旧的没了、新的没进」的岗位
        List<FillPostEnterprise> before = postEnterpriseMapper.selectList(
                new LambdaQueryWrapper<FillPostEnterprise>().eq(FillPostEnterprise::getPostId, post.getPostId()));
        postEnterpriseMapper.deleteByPostId(post.getPostId());

        int seqNo = 1;
        List<FillPostEnterprise> inserted = new ArrayList<>(distinctEntIds.size());
        for (Long entId : distinctEntIds)
        {
            FillPostEnterprise sample = new FillPostEnterprise();
            sample.setPostId(post.getPostId());
            sample.setEntId(entId);
            // 序号按入参顺序从 1 递增：前端多选框的顺序就是用户想要的展示顺序
            sample.setSeqNo(seqNo++);
            if (postEnterpriseMapper.insert(sample) <= 0)
            {
                throw new ServiceException(StringUtils.format("重挂样本企业失败：postId={}, entId={}",
                        post.getPostId(), entId));
            }
            inserted.add(sample);
        }

        refreshDerived(post);
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_ENTERPRISE_ADD, BIZ_TYPE_SAMPLE,
                post.getPostId(), post.getPostName(), before, inserted, false);
        log.info("岗位样本企业已整体替换：postId={}, 原 {} 家 → 现 {} 家",
                post.getPostId(), before.size(), inserted.size());
        return R.to(true, null, ACTION_SAVE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> removeSample(List<Long> ids)
    {
        if (ids == null || ids.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，样本企业行ID不能为空");
        }
        List<FillPostEnterprise> samples = postEnterpriseMapper.selectBatchIds(ids);
        if (samples == null || samples.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，没有此样本企业");
        }

        FillPostMap first = postMapMapper.selectById(samples.get(0).getPostId());
        String err = submissionService.editableError(first == null ? null : first.getSubmissionId());
        if (err != null)
        {
            return R.fail(first == null ? ACTION_DELETE + "失败，没有此岗位" : err);
        }

        // 删之前记下受影响的岗位：行删掉之后 postId 就反查不到了，
        // sample_count 会永远停在旧值上；一次请求可能跨多个岗位，故用集合
        Set<Long> affectedPostIds = new LinkedHashSet<>();
        for (FillPostEnterprise sample : samples)
        {
            affectedPostIds.add(sample.getPostId());
        }

        postEnterpriseMapper.deleteBatchIds(ids);

        Map<Long, FillPostMap> postById = postMapMapper.selectBatchIds(affectedPostIds).stream()
                .collect(Collectors.toMap(FillPostMap::getPostId, p -> p, (a, b) -> a));
        Map<Long, String> entNames = orgNameService.enterpriseNames(samples.stream()
                .map(FillPostEnterprise::getEntId).filter(Objects::nonNull).collect(Collectors.toSet()));
        for (Long postId : affectedPostIds)
        {
            FillPostMap post = postById.get(postId);
            if (post != null)
            {
                refreshDerived(post);
            }
        }
        for (FillPostEnterprise sample : samples)
        {
            FillPostMap post = postById.get(sample.getPostId());
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.POST_ENTERPRISE_REMOVE,
                    BIZ_TYPE_SAMPLE, sample.getId(),
                    post == null ? null : sampleBizCode(post.getPostName(), entNames.get(sample.getEntId())),
                    sample, null, false);
        }
        log.info("岗位样本企业已删除：条数={}, 受影响岗位={}", samples.size(), affectedPostIds);
        return R.to(true, null, ACTION_DELETE);
    }

    // ==================================================================
    // 私有校验（返回中文原因，null = 通过）
    // ==================================================================

    /**
     * 岗位的字段校验（新增与修改共用）
     *
     * <p>chainId / linkId / eduReq / postTaskDesc 在库中可空，但 BR-FILL-03 要求岗位归属与任务描述。
     * 这里的必填口径只拦「传了空值」与「传了非法值」，没传的（null）一律放过——
     * 允许先建一个只有岗位名的草稿边填边看红标，硬必填由提交校验 BLOCK。
     *
     * @param excludePost 修改时排除自己的岗位行ID，新增传 null
     * @return 原因，null = 通过
     */
    private String validatePost(Long submissionId, String postName, Long chainId, Long linkId, String eduReq,
                                String sourceFlags, String postTaskDesc, FillPostMap excludePost)
    {
        if (StringUtils.isEmpty(postName))
        {
            return "岗位名称不能为空";
        }
        // uk_fpm_sub_post 也会拦住重名，但先查一次能给出能看懂的中文原因而不是 500
        LambdaQueryWrapper<FillPostMap> dup = new LambdaQueryWrapper<FillPostMap>()
                .eq(FillPostMap::getSubmissionId, submissionId)
                .eq(FillPostMap::getPostName, postName);
        if (excludePost != null)
        {
            dup.ne(FillPostMap::getPostId, excludePost.getPostId());
        }
        if (postMapMapper.selectCount(dup) > 0)
        {
            return StringUtils.format("本册子已有同名岗位：{}", postName);
        }

        if (chainId != null)
        {
            // 岗位必须挂在「本册子已申报的链」上：否则岗位挂在一个没申报过的产业上，
            // 产业图与岗位图对不上，评审时无法解释
            long hooked = industryMapMapper.selectCount(new LambdaQueryWrapper<FillIndustryMap>()
                    .eq(FillIndustryMap::getSubmissionId, submissionId)
                    .eq(FillIndustryMap::getChainId, chainId));
            if (hooked <= 0)
            {
                return StringUtils.format("所属产业链必须是本册子已挂接的链：chainId={}", chainId);
            }
        }
        if (linkId != null)
        {
            DimChainLink link = chainLinkMapper.selectById(linkId);
            if (link == null || DEL_FLAG_DELETED.equals(link.getDelFlag()))
            {
                return StringUtils.format("所属环节不存在：{}", linkId);
            }
            if (chainId != null && !Objects.equals(chainId, link.getChainId()))
            {
                return StringUtils.format("所属环节不属于所选产业链：linkId={}", linkId);
            }
        }

        if (StringUtils.isNotEmpty(eduReq)
                && sztbDictMapper.existsDictValue(SztbDictTypes.POST_EDU_REQ, eduReq) == null)
        {
            return StringUtils.format("学历需求非法：{}", eduReq);
        }

        String flagErr = checkSourceFlags(sourceFlags);
        if (flagErr != null)
        {
            return flagErr;
        }

        if (postTaskDesc != null && StringUtils.isBlank(postTaskDesc))
        {
            return "典型工作任务不能为空";
        }
        return null;
    }

    /**
     * 数据来源多选的逐段字典校验
     *
     * <p>字典值一次取回整个字典再在内存里比对，不在循环里逐段 existsDictValue（N+1）。
     */
    private String checkSourceFlags(String sourceFlags)
    {
        if (StringUtils.isEmpty(sourceFlags))
        {
            return null;
        }
        Set<String> allowed = new HashSet<>(sztbDictMapper.selectDictValues(SztbDictTypes.POST_SOURCE));
        for (String flag : splitFlags(sourceFlags))
        {
            if (!allowed.contains(flag))
            {
                return StringUtils.format("数据来源非法：{}", flag);
            }
        }
        return null;
    }

    // ==================================================================
    // 私有工具
    // ==================================================================

    /**
     * 回填该岗位的派生列
     *
     * <p>{@code refreshPost} 负责整册级别的四个标记（样本数/达标/学历偏差/环节偏离），
     * {@code refreshSourceEnoughFlag} 负责来源充分性——后者要的参数只有本行用得到，
     * 且它的判定完全在 SQL 里（按逗号数），交给 Mapper 一步算完比在内存里重算一遍更省。
     */
    private void refreshDerived(FillPostMap post)
    {
        derivedColumnService.refreshPost(post.getPostId());
        int sourceKinds = intParam(SztbParamKeys.FILL_POST_SOURCE_KINDS, DEFAULT_POST_SOURCE_KINDS);
        postMapMapper.refreshSourceEnoughFlag(post.getPostId(), sourceKinds);
    }

    /** 批量补岗位的展示名（链名 + 环节名 + 学历标签） */
    private void fillPostNames(List<PostMapVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Set<Long> chainIds = vos.stream().map(PostMapVo::getChainId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> chainNames = chainIds.isEmpty() ? new HashMap<>()
                : chainMapper.selectBatchIds(chainIds).stream()
                        .collect(Collectors.toMap(DimIndustryChain::getChainId, DimIndustryChain::getChainName,
                                (a, b) -> a));
        Set<Long> linkIds = vos.stream().map(PostMapVo::getLinkId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> linkNames = linkIds.isEmpty() ? new HashMap<>()
                : chainLinkMapper.selectBatchIds(linkIds).stream()
                        .collect(Collectors.toMap(DimChainLink::getLinkId, DimChainLink::getLinkName,
                                (a, b) -> a));
        for (PostMapVo vo : vos)
        {
            vo.setChainName(vo.getChainId() == null ? null : chainNames.get(vo.getChainId()));
            vo.setLinkName(vo.getLinkId() == null ? null : linkNames.get(vo.getLinkId()));
            vo.setEduReqLabel(sztbDictMapper.selectDictLabel(SztbDictTypes.POST_EDU_REQ, vo.getEduReq()));
            vo.setSourceFlagList(splitFlags(vo.getSourceFlags()));
        }
    }

    /** 一次取回本页全部岗位的样本企业再分组，避免逐行查库 */
    private void fillEnterprises(List<PostMapVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        List<Long> postIds = vos.stream().map(PostMapVo::getPostId).filter(Objects::nonNull)
                .collect(Collectors.toList());
        List<FillPostEnterprise> samples = postIds.isEmpty() ? new ArrayList<>()
                : postEnterpriseMapper.selectList(new LambdaQueryWrapper<FillPostEnterprise>()
                        .in(FillPostEnterprise::getPostId, postIds)
                        .orderByAsc(FillPostEnterprise::getSeqNo)
                        .orderByAsc(FillPostEnterprise::getId));
        Map<Long, List<PostEnterpriseVo>> byPost = enterprisesOfPost(samples).stream()
                .collect(Collectors.groupingBy(PostEnterpriseVo::getPostId));
        for (PostMapVo vo : vos)
        {
            // 没挂样本企业时给空数组而不是 null，前端不必再判空
            vo.setEnterprises(byPost.getOrDefault(vo.getPostId(), new ArrayList<>()));
        }
    }

    /** 证据行转 VO 并补企业名（一次取回企业名，不逐行查） */
    private List<PostEnterpriseVo> enterprisesOfPost(List<FillPostEnterprise> samples)
    {
        List<PostEnterpriseVo> vos = PostMapMapping.INSTANCE.toEnterpriseVoList(samples);
        if (vos == null || vos.isEmpty())
        {
            return new ArrayList<>();
        }
        Set<Long> entIds = vos.stream().map(PostEnterpriseVo::getEntId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> names = entIds.isEmpty() ? new HashMap<>() : orgNameService.enterpriseNames(entIds);
        for (PostEnterpriseVo vo : vos)
        {
            vo.setEntName(vo.getEntId() == null ? null : names.get(vo.getEntId()));
        }
        return vos;
    }

    /**
     * 把逗号分隔的多选值拆成列表
     *
     * <p>与 {@code SubmissionServiceImpl#splitFlags} 同一口径（去空白、去空项、去重），
     * 因为前端拿到的这个数组要回填到多选框上，多一个空串就会多出一个选不中的幽灵项。
     */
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

    /** 审计业务码：岗位名 + 企业名 */
    private String sampleBizCode(String postName, String entName)
    {
        if (StringUtils.isEmpty(entName))
        {
            return postName;
        }
        return StringUtils.isEmpty(postName) ? entName : StringUtils.format("{}/{}", postName, entName);
    }

    /** 取整数型参数，取不到回退兜底值（阈值一律走参数表，不在代码里写死） */
    private int intParam(String key, int defaultValue)
    {
        BigDecimal value = evalParamService.getDecimal(key, BigDecimal.valueOf(defaultValue));
        return value == null ? defaultValue : value.intValue();
    }
}
