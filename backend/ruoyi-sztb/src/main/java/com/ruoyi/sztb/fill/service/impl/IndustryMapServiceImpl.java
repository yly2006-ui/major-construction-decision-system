package com.ruoyi.sztb.fill.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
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
import com.ruoyi.sztb.fill.domain.create.IndustryEvidenceCreate;
import com.ruoyi.sztb.fill.domain.create.IndustryEvidenceItem;
import com.ruoyi.sztb.fill.domain.create.IndustryMapCreate;
import com.ruoyi.sztb.fill.domain.create.IndustryMapSyncSave;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.domain.query.IndustryEvidenceQuery;
import com.ruoyi.sztb.fill.domain.query.IndustryMapQuery;
import com.ruoyi.sztb.fill.domain.update.IndustryEvidenceUpdate;
import com.ruoyi.sztb.fill.domain.update.IndustryMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.ChainLinkOptionVo;
import com.ruoyi.sztb.fill.domain.vo.ChainOptionVo;
import com.ruoyi.sztb.fill.domain.vo.EnterpriseOptionVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryEvidenceVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryMapVo;
import com.ruoyi.sztb.fill.mapper.FillIndustryEvidenceMapper;
import com.ruoyi.sztb.fill.mapper.FillIndustryMapMapper;
import com.ruoyi.sztb.fill.mapper.FillOptionMapper;
import com.ruoyi.sztb.fill.mapper.FillPostMapMapper;
import com.ruoyi.sztb.fill.mapping.IndustryMapMapping;
import com.ruoyi.sztb.fill.service.IFillDerivedColumnService;
import com.ruoyi.sztb.fill.service.IIndustryMapService;
import com.ruoyi.sztb.fill.service.ISubmissionService;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.mapper.DimChainLinkMapper;
import com.ruoyi.sztb.org.mapper.DimEnterpriseChainMapper;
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
import com.ruoyi.sztb.support.util.SchoolPositionUtils;

/**
 * 产业图服务实现（模块 04 / T04-2）
 *
 * <p>主资源（挂接链）与子资源（链上证据企业）同处一个服务、共用一个事务边界：
 * 证据行的增删必然要回写父链的 {@code evidence_count / evidence_ok_flag}，
 * 拆成两个事务就会留下「证据已删、计数还是旧的」这种对外可见的不一致窗口。
 *
 * <p><b>写方法第一行都是编辑守卫</b>（{@code submissionService.editableError}），
 * 且所有 {@code R.fail} 都排在第一次写库之前——{@code R.fail} 是 return 不是抛异常，
 * 中途返回不会回滚已经写进去的行（同模块 {@code SubmissionServiceImpl} 的口径）。
 *
 * <p><b>读方法同样有守卫</b>（{@code submissionService.visibleError}）：本表的隔离键是
 * {@code submission_id}，但明细接口是按 {@code mapId} 直取的，光有隔离键挡不住
 * 「拿别人的 ID 改一下 URL」。故 detail 由 ID 反查所属册子后校验，列表要么校验入参里的
 * 册子、要么按 mapId 反查——定位不到唯一一份册子时直接拒绝，不查数据。
 *
 * <p><b>删除的口径与接口 javadoc 不同</b>：链下已挂岗位时<b>拒绝删除</b>，
 * 而不是把岗位一起级联删掉。岗位上挂着样本企业与三级映射（用户填了很久的东西），
 * 静默删除的代价远大于「先移除岗位」多点一次；级联只覆盖证据企业——
 * 证据表没有 {@code submission_id}，一旦漏删就是按册子再也找不回来的孤儿行。
 *
 * <p><b>级联范围是本次请求的那几条链</b>，不是整份册子的全部链：
 * 一份册子可以挂多条链，用户完全可能只想换掉其中一条。
 *
 * <p><b>挂接条数不设上限</b>（2026-10-12 口径变更）：原 BR-FILL-01 的「最多 2 条」红线已取消，
 * 新增时不再按条数拦截；下限「至少 2 条」是提交校验的事，见 {@code IndustryChainCountCheck}。
 * 一次挂一条，在下限这个时点上判它没有意义，故本类完全不参与条数判定。
 *
 * <p>阈值口径：证据企业数 / 龙头数两个下限由派生列服务按 {@code evidenceFloor.*} 参数判定，
 * 本类不重复实现，只在证据增删后触发回填。
 *
 * <p><b>证据企业必须挂在本链上</b>（{@code dim_enterprise_chain}）：与「切入环节必须属于所选链」
 * 同属归属类校验，是硬拦不是软提醒——链外企业挂进来会让 BR-FILL-02 的「≥N 家达标」
 * 判定失去意义（凑数凑到达标、评审却看不出跟这条链有什么关系）。
 * 但这条校验<b>带一个兜底门槛</b>：只有当本链企业池的企业数 ≥ {@code evidenceFloor.chainEvidence}
 * 时才判，否则放行。理由见 {@link #enforceableChainEnts}——主数据没维护的链一旦硬判，
 * 会把「≥N 家」变成永远不可满足的条件，册子直接死锁。前端下拉不传 chainId 时仍出全量，
 * 这条校验就是唯一的那道闸。
 *
 * @author ocy
 */
@Service
public class IndustryMapServiceImpl implements IIndustryMapService
{
    private static final Logger log = LoggerFactory.getLogger(IndustryMapServiceImpl.class);

    /** 标志位（本类只写「未达标」，达标由派生列服务按参数判定） */
    private static final String FLAG_NO = "0";

    /** 主数据状态值 */
    private static final String DEL_FLAG_NORMAL = "0";
    private static final String DEL_FLAG_DELETED = "2";
    private static final String CHAIN_STATUS_ACTIVE = "active";
    private static final String LINK_STATUS_NORMAL = "0";

    /** 三年趋势研判字数上限（BR-FILL-01「≤500 字」，与列长对齐） */
    private static final int TREND_TEXT_MAX = 500;

    /**
     * 链上证据企业数下限的兜底默认值（{@code evidenceFloor.chainEvidence} 取不到时用）
     *
     * <p>与 {@code FillCheckEngine.DEFAULT_CHAIN_EVIDENCE_MIN} 同值。本类只拿它当
     * 「企业池够不够大、敢不敢做归属校验」的尺子，不参与达标判定——达标判定在派生列服务。
     */
    private static final int DEFAULT_CHAIN_EVIDENCE_MIN = 3;

    /** 增长环节「未选」的哨兵值（growth_link_id NOT NULL DEFAULT 0） */
    private static final long GROWTH_LINK_NONE = 0L;

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE_MAP = "fill_industry_map";
    private static final String BIZ_TYPE_EVIDENCE = "fill_industry_evidence";

    /** 动作名（拼「xx成功 / xx失败」） */
    private static final String ACTION_ADD = "新增";
    private static final String ACTION_EDIT = "编辑";
    private static final String ACTION_DELETE = "删除";
    /** 同步保存（挂接行 + 证据企业一次落库）的动作名 */
    private static final String ACTION_SAVE = "保存";

    /** 列表接口定位不到唯一一份册子时的统一提示 */
    private static final String DENIED_NO_SUBMISSION = "查询失败，请指定册子";

    @Autowired
    private FillIndustryMapMapper industryMapMapper;

    @Autowired
    private FillIndustryEvidenceMapper industryEvidenceMapper;

    @Autowired
    private FillPostMapMapper postMapMapper;

    @Autowired
    private FillOptionMapper fillOptionMapper;

    @Autowired
    private DimIndustryChainMapper chainMapper;

    @Autowired
    private DimChainLinkMapper chainLinkMapper;

    @Autowired
    private DimSampleEnterpriseMapper enterpriseMapper;

    @Autowired
    private DimEnterpriseChainMapper enterpriseChainMapper;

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
    public TableDataInfo<IndustryMapVo> pageQuery(IndustryMapQuery query)
    {
        // 可见性校验排在查数据之前：光靠 submission_id 过滤只防「传错册子」，
        // 不防「故意传别人的册子」——别专业的册子ID 一样能查到人家的挂接链
        Page<?> pendingPage = PageSupport.detachPendingPage();
        Long submissionId = query.getSubmissionId();
        String denied = submissionId == null ? DENIED_NO_SUBMISSION
                : submissionService.visibleError(submissionId);
        if (denied != null)
        {
            return PageSupport.deniedPage(denied);
        }
        PageSupport.rearm(pendingPage);

        LambdaQueryWrapper<FillIndustryMap> lqw = new LambdaQueryWrapper<>();
        // 册子ID 是隔离键，无条件带上：传空时生成的是 = NULL，一行都查不出来（fail-closed），
        // 而不是「没条件就当全查」把别专业的册子串出来
        lqw.eq(FillIndustryMap::getSubmissionId, submissionId);
        lqw.eq(query.getChainId() != null, FillIndustryMap::getChainId, query.getChainId());
        lqw.orderByAsc(FillIndustryMap::getSeqNo);
        lqw.orderByAsc(FillIndustryMap::getMapId);

        List<FillIndustryMap> list = industryMapMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();

        List<IndustryMapVo> vos = IndustryMapMapping.INSTANCE.toVoList(list);
        fillMapNames(vos);
        // 列表不带证据明细（VO 约定）：逐行装配会变成 N+1，且台账页也不展示
        return new TableDataInfo<>(vos, total);
    }

    @Override
    public R<IndustryMapVo> detail(Long mapId)
    {
        // 按主键直取的行，取到后反查所属册子再判可见性：不判的话改一下 URL 里的 mapId
        // 就能读到别专业册子里的挂接链与证据企业（本类写方法早已这么判，读方法此前漏了）
        FillIndustryMap map = mapId == null ? null : industryMapMapper.selectById(mapId);
        if (map == null)
        {
            return R.fail("查询失败，没有此产业图挂接行");
        }
        String denied = submissionService.visibleError(map.getSubmissionId());
        if (denied != null)
        {
            return R.fail(denied);
        }
        IndustryMapVo vo = IndustryMapMapping.INSTANCE.toVo(map);
        fillMapNames(Collections.singletonList(vo));

        List<IndustryEvidenceVo> evidences = evidencesOfMap(mapId);
        vo.setEvidences(evidences);
        return R.ok(vo);
    }

    // ==================================================================
    // 挂接链的写操作
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(IndustryMapCreate create)
    {
        Long submissionId = create.getSubmissionId();
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }

        String invalid = validateMap(create);
        if (invalid != null)
        {
            return R.fail(ACTION_ADD + "失败，" + invalid);
        }

        FillIndustryMap map = insertMapRow(create);

        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_MAP_ADD, BIZ_TYPE_MAP,
                map.getMapId(), map.getChainCode(), null, map, false);
        log.info("产业图挂接已新增：mapId={}, submissionId={}, chainId={}, seqNo={}",
                map.getMapId(), submissionId, map.getChainId(), map.getSeqNo());
        return R.to(true, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateMap(IndustryMapUpdate update)
    {
        // 主键由 @NotNull 前置拦截，这里仍判一次空：MP 的 selectById 收到 null 主键会直接抛，
        // 绕过 controller 直接调服务时不希望看到的是一个 500
        FillIndustryMap existing = update.getMapId() == null ? null : industryMapMapper.selectById(update.getMapId());
        String err = submissionService.editableError(existing == null ? null : existing.getSubmissionId());
        if (err != null)
        {
            // 挂接行不存在时守卫给的是「没有此册子」，对调用方没有指向性，换成更准的提示
            return R.fail(existing == null ? ACTION_EDIT + "失败，没有此产业图挂接行" : err);
        }

        String invalid = validateMapUpdate(update, existing);
        if (invalid != null)
        {
            return R.fail(ACTION_EDIT + "失败，" + invalid);
        }

        // 部分更新：只把入参里非空的字段组装进补丁对象，updateById 会忽略 null，
        // 未传的字段保持原值。chain_id / seq_no 不在入参里（换链等于删旧增新）
        FillIndustryMap updated = patchMapRow(update, existing);

        // 切入/增长环节是本册子岗位 bias_warn_flag（软提醒）的比对基准，
        // 锚点变了就得把整册子的岗位重算一遍，否则黄标会挂着不掉
        derivedColumnService.refreshPosts(existing.getSubmissionId());

        log.info("产业图挂接已修改：mapId={}, chainId={}", updated.getMapId(), existing.getChainId());
        return R.to(true, null, ACTION_EDIT);
    }

    /**
     * 同步保存：挂接行 + 链上证据企业一次落库（甲方 2026-10-29 反馈的「先存后选」）
     *
     * <p><b>为什么必须是新接口而不是给 create 加个字段</b>：修改走的是
     * {@link IndustryMapUpdate}，两个 DTO 各带一份 evidences 会分叉；
     * 而「证据表 map_id NOT NULL、新增挂接行又不返回主键」这个结构性缺口，
     * 只有让服务端自己先插行、拿 ID、再插证据，才能在不改表的前提下补上。
     *
     * <p><b>顺序铁律：两张表的校验全部跑完才允许写第一行</b>。本方法在一个事务里写
     * {@code fill_industry_map} 与 {@code fill_industry_evidence}，而本类的
     * {@code R.fail} 是 return 不是抛异常——先写挂接行再撞上证据校验失败，
     * 那条「只存了半截」的挂接行就会留在库里（同 {@code createEvidenceBatch} 的教训）。
     *
     * <p>证据用<b>整体声明 + 差集</b>，不做整表删重：证据行上挂着佐证附件，
     * 删了重插会让用户已上传的材料全丢，而这次可能只是加了一家企业。
     *
     * <p>失败了由 {@code @Transactional(rollbackFor = Exception.class)} 兜底整笔回滚：
     * 任何一条企业不存在 / 不属本链 / 角色非法，都不会留下半条数据。
     *
     * @param save 同步保存入参（mapId 为空=新增，有值=修改）
     * @return 保存后的挂接行（含证据企业明细与回填后的达标标记），前端据此原地更新、无需整表重拉
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<IndustryMapVo> syncSave(IndustryMapSyncSave save)
    {
        if (save == null)
        {
            return R.fail(ACTION_SAVE + "失败，参数不能为空");
        }
        FillIndustryMap existing = save.getMapId() == null ? null : industryMapMapper.selectById(save.getMapId());
        if (save.getMapId() != null && existing == null)
        {
            return R.fail(ACTION_SAVE + "失败，没有此产业图挂接行（可能已被他人删除，请刷新后重试）");
        }

        // 修改时一律以库里的册子为准；前端另传了 submissionId 则必须一致，防「拿别人的 mapId 写自家数据」
        Long submissionId = existing == null ? save.getSubmissionId() : existing.getSubmissionId();
        if (existing != null && save.getSubmissionId() != null
                && !Objects.equals(submissionId, save.getSubmissionId()))
        {
            return R.fail(ACTION_SAVE + "失败，该挂接行不属于所选册子，请刷新后重试");
        }
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }

        // ---------- 第一段：只校验，不写库 ----------
        IndustryMapCreate create = null;
        IndustryMapUpdate update = null;
        if (existing == null)
        {
            // 这些是 IndustryMapCreate 上的 @NotBlank/@NotNull；同步保存的 DTO 允许它们为空
            // （修改场景本来就不用传），故在此按「新增」口径补一遍，给出与单条新增一致的中文原因
            String required = checkSyncSaveRequired(save);
            if (required != null)
            {
                return R.fail(ACTION_ADD + "失败，" + required);
            }
            create = toCreate(save);
            String invalid = validateMap(create);
            if (invalid != null)
            {
                return R.fail(ACTION_ADD + "失败，" + invalid);
            }
        }
        else
        {
            if (save.getChainId() != null && !Objects.equals(save.getChainId(), existing.getChainId()))
            {
                return R.fail(ACTION_EDIT + "失败，不允许换链——换链等于删一条再建一条，"
                        + "会连带使已挂的证据企业与岗位失效，请删除该挂接行后重建");
            }
            update = toUpdate(save, existing);
            String invalid = validateMapUpdate(update, existing);
            if (invalid != null)
            {
                return R.fail(ACTION_EDIT + "失败，" + invalid);
            }
        }

        Long chainId = existing == null ? create.getChainId() : existing.getChainId();

        // 证据企业：整体声明。null = 本次不动证据（例如只改趋势文字）
        List<IndustryEvidenceItem> declared = null;
        if (save.getEvidences() != null)
        {
            declared = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            for (IndustryEvidenceItem item : save.getEvidences())
            {
                if (item == null || item.getEntId() == null)
                {
                    return R.fail(ACTION_SAVE + "失败，证据企业不能为空");
                }
                if (!seen.add(item.getEntId()))
                {
                    return R.fail(StringUtils.format(ACTION_SAVE + "失败，同一批里重复挂接同一家企业：entId={}",
                            item.getEntId()));
                }
                declared.add(item);
            }
            // inChain 传 null：同步语义下「声明里有的企业」本来就允许已在库中，重复由上面的 seen 拦；
            // 归属（链外企业）与角色字典仍按单条新增的口径判。企业池只查一次，避免逐条 count 的 N+1
            Set<Long> chainEntIds = enforceableChainEnts(chainId);
            for (IndustryEvidenceItem item : declared)
            {
                String invalid = validateEvidence(item.getEntId(), item.getEntRole(), null, chainEntIds, null);
                if (invalid != null)
                {
                    return R.fail(ACTION_SAVE + "失败，" + invalid);
                }
            }
        }

        // ---------- 第二段：落库 ----------
        Long mapId;
        if (existing == null)
        {
            FillIndustryMap inserted = insertMapRow(create);
            mapId = inserted.getMapId();
        }
        else
        {
            FillIndustryMap updated = patchMapRow(update, existing);
            mapId = updated.getMapId();
        }

        if (declared != null)
        {
            syncEvidences(industryMapMapper.selectById(mapId), declared);
        }

        // 证据增删改后回填父链的 evidence_count / evidence_ok_flag；
        // 新建的挂接行派生列初值是 0，也要刷新一次，故无条件调用
        derivedColumnService.refreshIndustryMap(mapId);
        // 切入/增长环节是本册子岗位偏离提示（bias_warn_flag）的比对基准：
        // 新增一条链、或改了环节，整册的岗位都得重算，否则黄标会挂上去就掉不下来
        derivedColumnService.refreshPosts(submissionId);

        FillIndustryMap savedRow = industryMapMapper.selectById(mapId);
        IndustryMapVo vo = IndustryMapMapping.INSTANCE.toVo(savedRow);
        fillMapNames(Collections.singletonList(vo));
        List<IndustryEvidenceVo> evidences = evidencesOfMap(mapId);
        vo.setEvidences(evidences);
        log.info("产业图挂接已同步保存：mapId={}, submissionId={}, chainId={}, 证据企业={}",
                mapId, submissionId, chainId, evidences.size());
        return R.ok(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> remove(List<Long> mapIds)
    {
        if (mapIds == null || mapIds.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，挂接行ID不能为空");
        }
        List<FillIndustryMap> maps = industryMapMapper.selectBatchIds(mapIds);
        if (maps == null || maps.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，没有此产业图挂接行");
        }

        Long submissionId = maps.get(0).getSubmissionId();
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }
        // 一次删多条时必须同属一份册子：否则编辑守卫只管住了第一条，
        // 后面的行是绕过守卫删掉的（前端传错一个 ID 就是越权删除）
        for (FillIndustryMap map : maps)
        {
            if (!Objects.equals(submissionId, map.getSubmissionId()))
            {
                return R.fail(ACTION_DELETE + "失败，所选挂接行不属于同一份册子，请刷新后重试");
            }
        }

        // 链下已挂岗位则拒绝：岗位挂在 fill_post_map.chain_id 上，
        // 「连带删岗位」会让用户丢掉样本企业与三级映射，且删掉后无从恢复
        //
        // 匹配粒度随开关变：默认（一链一行）按链整条匹配，最保守——链下任何岗位都挡住删除；
        // 开关打开后同链可挂多个环节，此时必须精确到环节，否则「删环节A」会被挂在
        // 环节B上的岗位永远挡住，那一行再也删不掉。
        boolean multiLink = evalParamService.getBool(SztbParamKeys.FILL_CHAIN_MULTI_LINK_ENABLED, false);
        Map<Long, String> chainNames = chainNames(maps.stream()
                .map(FillIndustryMap::getChainId).collect(Collectors.toSet()));
        for (FillIndustryMap map : maps)
        {
            LambdaQueryWrapper<FillPostMap> postQuery = new LambdaQueryWrapper<FillPostMap>()
                    .eq(FillPostMap::getSubmissionId, submissionId)
                    .eq(FillPostMap::getChainId, map.getChainId());
            Long mapLinkId = map.getLinkId();
            if (multiLink && mapLinkId != null && mapLinkId != GROWTH_LINK_NONE)
            {
                postQuery.eq(FillPostMap::getLinkId, mapLinkId);
            }
            long postCount = postMapMapper.selectCount(postQuery);
            if (postCount > 0)
            {
                return R.fail(StringUtils.format("删除失败，产业链「{}」下已挂 {} 个岗位，请先移除岗位",
                        chainNames.getOrDefault(map.getChainId(), String.valueOf(map.getChainId())), postCount));
            }
        }

        List<Long> ids = maps.stream().map(FillIndustryMap::getMapId).collect(Collectors.toList());
        // 证据表没有 submission_id，漏删就是按册子再也找不回来的孤儿行，
        // 所以先按挂接行把证据清干净；deleteByMapIds 拼的是 in (...)，入参必须非空（ids 恒非空）
        industryEvidenceMapper.deleteByMapIds(ids);
        industryMapMapper.deleteBatchIds(ids);

        // 锚点环节少了，剩余岗位的偏离提示要跟着重算
        derivedColumnService.refreshPosts(submissionId);

        for (FillIndustryMap map : maps)
        {
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_MAP_REMOVE, BIZ_TYPE_MAP,
                    map.getMapId(), map.getChainCode(), map, null, false);
        }
        log.info("产业图挂接已删除（连带证据企业）：submissionId={}, 挂接行数={}, mapIds={}",
                submissionId, maps.size(), ids);
        return R.to(true, null, ACTION_DELETE);
    }

    // ==================================================================
    // 链上证据企业
    // ==================================================================

    @Override
    public TableDataInfo<IndustryEvidenceVo> pageEvidence(IndustryEvidenceQuery query)
    {
        // 证据表没有 submission_id，隔离靠 mapId，故只能先按 mapId 反查所属册子再判可见性；
        // 入参定位不到唯一一份册子时直接拒绝——宁可让调用方补齐参数，也不按 mapId 把别人的证据吐出去
        Page<?> pendingPage = PageSupport.detachPendingPage();
        FillIndustryMap map = query.getMapId() == null ? null : industryMapMapper.selectById(query.getMapId());
        String denied = map == null ? DENIED_NO_SUBMISSION
                : submissionService.visibleError(map.getSubmissionId());
        if (denied != null)
        {
            return PageSupport.deniedPage(denied);
        }
        PageSupport.rearm(pendingPage);

        LambdaQueryWrapper<FillIndustryEvidence> lqw = new LambdaQueryWrapper<>();
        // 证据表没有 submission_id，隔离靠 mapId；传空时 = NULL 查不出行（fail-closed）
        lqw.eq(FillIndustryEvidence::getMapId, query.getMapId());
        lqw.eq(query.getEntId() != null, FillIndustryEvidence::getEntId, query.getEntId());
        lqw.orderByAsc(FillIndustryEvidence::getEvidenceId);

        List<FillIndustryEvidence> list = industryEvidenceMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();

        List<IndustryEvidenceVo> vos = IndustryMapMapping.INSTANCE.toEvidenceVoList(list);
        fillEvidenceNames(vos);
        return new TableDataInfo<>(vos, total);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> createEvidence(IndustryEvidenceCreate create)
    {
        FillIndustryMap map = create.getMapId() == null ? null : industryMapMapper.selectById(create.getMapId());
        String err = submissionService.editableError(map == null ? null : map.getSubmissionId());
        if (err != null)
        {
            return R.fail(map == null ? ACTION_ADD + "失败，没有此产业图挂接行" : err);
        }

        Set<Long> inChain = entIdsOfMap(map.getMapId());
        String invalid = validateEvidence(create.getEntId(), create.getEntRole(), inChain,
                enforceableChainEnts(map.getChainId()), null);
        if (invalid != null)
        {
            return R.fail(ACTION_ADD + "失败，" + invalid);
        }

        FillIndustryEvidence evidence = new FillIndustryEvidence();
        evidence.setMapId(map.getMapId());
        evidence.setEntId(create.getEntId());
        evidence.setEntRole(create.getEntRole());
        evidence.setFileId(create.getFileId());
        evidence.setFileUrl(create.getFileUrl());
        if (industryEvidenceMapper.insert(evidence) <= 0)
        {
            throw new ServiceException(StringUtils.format("新增链上证据企业失败：mapId={}, entId={}",
                    map.getMapId(), create.getEntId()));
        }

        // 证据一落库就得回填父链的 evidence_count / evidence_ok_flag，
        // 否则列表页会出现「明明挂了 3 家、计数还是 2」的不一致
        derivedColumnService.refreshIndustryMap(map.getMapId());

        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_EVIDENCE_ADD,
                BIZ_TYPE_EVIDENCE, evidence.getEvidenceId(),
                evidenceBizCode(map.getChainCode(), enterpriseName(create.getEntId())),
                null, evidence, false);
        log.info("链上证据企业已新增：evidenceId={}, mapId={}, entId={}",
                evidence.getEvidenceId(), map.getMapId(), create.getEntId());
        return R.to(true, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateEvidence(IndustryEvidenceUpdate update)
    {
        FillIndustryEvidence existing = update.getEvidenceId() == null ? null
                : industryEvidenceMapper.selectById(update.getEvidenceId());
        FillIndustryMap map = existing == null ? null : industryMapMapper.selectById(existing.getMapId());
        String err = submissionService.editableError(map == null ? null : map.getSubmissionId());
        if (err != null)
        {
            return R.fail(existing == null ? ACTION_EDIT + "失败，没有此证据企业" : err);
        }

        if (StringUtils.isNotEmpty(update.getEntRole())
                && sztbDictMapper.existsDictValue(SztbDictTypes.ENT_ATTR, update.getEntRole()) == null)
        {
            return R.fail(StringUtils.format(ACTION_EDIT + "失败，企业角色非法：{}", update.getEntRole()));
        }

        // 企业与所属链不可换（不在入参里），本行只有「角色 + 佐证」两个可变项
        FillIndustryEvidence patch = new FillIndustryEvidence();
        patch.setEvidenceId(update.getEvidenceId());
        patch.setEntRole(update.getEntRole());
        patch.setFileId(update.getFileId());
        patch.setFileUrl(update.getFileUrl());
        if (industryEvidenceMapper.updateById(patch) <= 0)
        {
            throw new ServiceException(StringUtils.format("修改链上证据企业失败：evidenceId={}",
                    update.getEvidenceId()));
        }

        // 角色决定「是否含龙头/配套」，改完必须重算父链的达标标记
        derivedColumnService.refreshIndustryMap(existing.getMapId());

        FillIndustryEvidence updated = industryEvidenceMapper.selectById(update.getEvidenceId());
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_EVIDENCE_EDIT,
                BIZ_TYPE_EVIDENCE, update.getEvidenceId(),
                evidenceBizCode(map.getChainCode(), enterpriseName(existing.getEntId())),
                existing, updated, false);
        log.info("链上证据企业已修改：evidenceId={}, mapId={}", update.getEvidenceId(), existing.getMapId());
        return R.to(true, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> createEvidenceBatch(List<IndustryEvidenceCreate> creates)
    {
        if (creates == null || creates.isEmpty())
        {
            return R.fail(ACTION_ADD + "失败，证据企业不能为空");
        }

        // 一次批量只允许挂在同一条链下：跨链的批量没有一致的父行可回填，
        // 而且「这一批属于哪条链」在审计上也无从表达
        Long firstMapId = creates.get(0).getMapId();
        FillIndustryMap map = firstMapId == null ? null : industryMapMapper.selectById(firstMapId);
        String err = submissionService.editableError(map == null ? null : map.getSubmissionId());
        if (err != null)
        {
            return R.fail(map == null ? ACTION_ADD + "失败，没有此产业图挂接行" : err);
        }
        Long mapId = map.getMapId();
        for (IndustryEvidenceCreate create : creates)
        {
            if (!Objects.equals(mapId, create.getMapId()))
            {
                return R.fail(ACTION_ADD + "失败，批量新增的企业必须挂在同一条产业链下");
            }
        }

        // 先整体校验、再统一落库：@Transactional 只对异常回滚，
        // 中途 return R.fail 会把前面几条已写入的行连同审计一起提交掉，
        // 调用方收到「失败」却发现库里已经多了几行（同 EvalBatchMajorServiceImpl.updatePrevCategory 的注释）
        Set<Long> inChain = entIdsOfMap(mapId);
        // 链企业池整批只查一次：既避免逐条查库的 N+1，也保证同批各条判的是同一个池子
        Set<Long> chainEntIds = enforceableChainEnts(map.getChainId());
        Set<Long> seenInBatch = new HashSet<>();
        for (IndustryEvidenceCreate create : creates)
        {
            String invalid = validateEvidence(create.getEntId(), create.getEntRole(), inChain, chainEntIds, seenInBatch);
            if (invalid != null)
            {
                return R.fail(ACTION_ADD + "失败，" + invalid);
            }
        }

        List<FillIndustryEvidence> inserted = new ArrayList<>(creates.size());
        for (IndustryEvidenceCreate create : creates)
        {
            FillIndustryEvidence evidence = new FillIndustryEvidence();
            evidence.setMapId(mapId);
            evidence.setEntId(create.getEntId());
            evidence.setEntRole(create.getEntRole());
            evidence.setFileId(create.getFileId());
            evidence.setFileUrl(create.getFileUrl());
            if (industryEvidenceMapper.insert(evidence) <= 0)
            {
                throw new ServiceException(StringUtils.format("新增链上证据企业失败：mapId={}, entId={}",
                        mapId, create.getEntId()));
            }
            inserted.add(evidence);
        }

        // 批量插完只回填一次：中途每插一条就回填会让同一条父行被反复更新
        derivedColumnService.refreshIndustryMap(mapId);

        Map<Long, String> entNames = orgNameService.enterpriseNames(inserted.stream()
                .map(FillIndustryEvidence::getEntId).filter(Objects::nonNull).collect(Collectors.toSet()));
        for (FillIndustryEvidence evidence : inserted)
        {
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_EVIDENCE_ADD,
                    BIZ_TYPE_EVIDENCE, evidence.getEvidenceId(),
                    evidenceBizCode(map.getChainCode(), entNames.get(evidence.getEntId())),
                    null, evidence, false);
        }
        log.info("链上证据企业已批量新增：mapId={}, 条数={}", mapId, inserted.size());
        return R.to(true, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> removeEvidence(List<Long> evidenceIds)
    {
        if (evidenceIds == null || evidenceIds.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，证据行ID不能为空");
        }
        List<FillIndustryEvidence> evidences = industryEvidenceMapper.selectBatchIds(evidenceIds);
        if (evidences == null || evidences.isEmpty())
        {
            return R.fail(ACTION_DELETE + "失败，没有此证据企业");
        }

        FillIndustryMap first = industryMapMapper.selectById(evidences.get(0).getMapId());
        String err = submissionService.editableError(first == null ? null : first.getSubmissionId());
        if (err != null)
        {
            return R.fail(first == null ? ACTION_DELETE + "失败，没有此产业图挂接行" : err);
        }

        // 删之前先记下受影响的挂接行与它们的链编码：行一旦删掉，mapId 就无从反查，
        // 父链的计数会永远停在旧值上，审计也写不出可读的业务码
        Set<Long> affectedMapIds = new LinkedHashSet<>();
        for (FillIndustryEvidence evidence : evidences)
        {
            affectedMapIds.add(evidence.getMapId());
        }
        Map<Long, String> chainCodeByMap = industryMapMapper.selectBatchIds(affectedMapIds).stream()
                .collect(Collectors.toMap(FillIndustryMap::getMapId,
                        m -> m.getChainCode() == null ? "" : m.getChainCode(), (a, b) -> a));
        Map<Long, String> entNames = orgNameService.enterpriseNames(evidences.stream()
                .map(FillIndustryEvidence::getEntId).filter(Objects::nonNull).collect(Collectors.toSet()));

        industryEvidenceMapper.deleteBatchIds(evidenceIds);
        for (Long mapId : affectedMapIds)
        {
            derivedColumnService.refreshIndustryMap(mapId);
        }

        for (FillIndustryEvidence evidence : evidences)
        {
            String bizCode = evidenceBizCode(chainCodeByMap.get(evidence.getMapId()),
                    entNames.get(evidence.getEntId()));
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_EVIDENCE_REMOVE,
                    BIZ_TYPE_EVIDENCE, evidence.getEvidenceId(), bizCode, evidence, null, false);
        }
        log.info("链上证据企业已删除：条数={}, 受影响挂接行={}", evidences.size(), affectedMapIds);
        return R.to(true, null, ACTION_DELETE);
    }

    // ==================================================================
    // 下拉选项
    // ==================================================================

    @Override
    public R<List<ChainOptionVo>> chainOptions()
    {
        List<DimIndustryChain> chains = chainMapper.selectList(new LambdaQueryWrapper<DimIndustryChain>()
                .eq(DimIndustryChain::getChainStatus, CHAIN_STATUS_ACTIVE)
                .eq(DimIndustryChain::getDelFlag, DEL_FLAG_NORMAL)
                .orderByAsc(DimIndustryChain::getChainId));
        List<ChainOptionVo> vos = chains.stream()
                .map(c -> new ChainOptionVo(c.getChainId(), c.getChainName(), c.getChainCode(),
                        c.getChainAttr(), c.getLinkCount()))
                .collect(Collectors.toList());
        return R.ok(vos);
    }

    @Override
    public R<List<ChainLinkOptionVo>> linkOptions(Long chainId)
    {
        if (chainId == null)
        {
            return R.fail("查询失败，产业链ID不能为空");
        }
        List<DimChainLink> links = chainLinkMapper.selectList(new LambdaQueryWrapper<DimChainLink>()
                .eq(DimChainLink::getChainId, chainId)
                .eq(DimChainLink::getStatus, LINK_STATUS_NORMAL)
                .eq(DimChainLink::getDelFlag, DEL_FLAG_NORMAL)
                // 链路条的展示顺序由 link_order 决定，主键顺序与业务顺序无关
                .orderByAsc(DimChainLink::getLinkOrder)
                .orderByAsc(DimChainLink::getLinkId));
        List<ChainLinkOptionVo> vos = links.stream()
                .map(l -> new ChainLinkOptionVo(l.getLinkId(), l.getChainId(), l.getLinkName(),
                        l.getLinkCode(), l.getLinkOrder()))
                .collect(Collectors.toList());
        return R.ok(vos);
    }

    @Override
    public R<List<EnterpriseOptionVo>> enterpriseOptions(Long chainId)
    {
        // chainId 为空 = 不按链收窄（链上还没挂企业时用这个兜底口径）；
        // 按链过滤走 dim_enterprise_chain，且用 exists 去重，同一家企业挂多个环节只出一条
        return R.ok(fillOptionMapper.selectEnterpriseOptions(chainId));
    }

    // ==================================================================
    // 私有校验（返回中文原因，null = 通过）
    // ==================================================================

    /**
     * 新增挂接的校验
     *
     * <p>全部在写库之前跑完，返回的是「原因」而不是整句提示，由调用方拼上动作前缀——
     * 新增与修改共用同一批规则时，前缀不同（新增失败 / 编辑失败），原因文案只有一份。
     */
    private String validateMap(IndustryMapCreate create)
    {
        DimIndustryChain chain = create.getChainId() == null ? null : chainMapper.selectById(create.getChainId());
        if (chain == null || DEL_FLAG_DELETED.equals(chain.getDelFlag()))
        {
            return StringUtils.format("产业链不存在：{}", create.getChainId());
        }
        if (!CHAIN_STATUS_ACTIVE.equals(chain.getChainStatus()))
        {
            return StringUtils.format("产业链已停用，不能挂接：{}", chain.getChainName());
        }

        Long submissionId = create.getSubmissionId();
        // 条数上限已取消（2026-10-12），原先这里有一道「已满 2 条即拒绝」的闸，随之移除。
        // 下限「至少 2 条」在提交校验里判（IndustryChainCountCheck）：挂接是一次挂一条，
        // 在新增这一刻用户必然还没挂够，此时判下限只会让第二条都加不进来。
        //
        // uk_fim_sub_chain 也会拦住，但让数据库抛唯一键冲突给调用方看到的是 500，
        // 这里先查一次，返回能看懂的中文原因
        //
        // 唯一性口径（2026-10-25 甲方反馈变更）：默认仍按「同一册子同一条链只能挂一次」；
        // 参数 fill.chainMultiLinkEnabled 打开后放宽到「同链 + 同切入环节」才判重，
        // 允许一个专业在同一条链的不同环节各自切入、各自举证（证据企业挂在 map_id 上）。
        boolean multiLink = evalParamService.getBool(SztbParamKeys.FILL_CHAIN_MULTI_LINK_ENABLED, false);
        LambdaQueryWrapper<FillIndustryMap> dupQuery = new LambdaQueryWrapper<FillIndustryMap>()
                .eq(FillIndustryMap::getSubmissionId, submissionId)
                .eq(FillIndustryMap::getChainId, create.getChainId());
        if (multiLink)
        {
            // link_id 在库中可空（未选环节）：「空」与哨兵 0 一律按同一档判重，
            // 否则 MySQL 里 NULL 不参与等值比较，同一环节能被重复插进来
            Long linkId = create.getLinkId();
            if (linkId == null || linkId == GROWTH_LINK_NONE)
            {
                dupQuery.and(w -> w.isNull(FillIndustryMap::getLinkId)
                        .or().eq(FillIndustryMap::getLinkId, GROWTH_LINK_NONE));
            }
            else
            {
                dupQuery.eq(FillIndustryMap::getLinkId, linkId);
            }
        }
        long sameChain = industryMapMapper.selectCount(dupQuery);
        if (sameChain > 0)
        {
            return multiLink
                    ? StringUtils.format("该产业链的同一环节已挂接，不能重复挂：{}", chain.getChainName())
                    : StringUtils.format("该产业链已挂接，不能重复挂：{}", chain.getChainName());
        }

        String linkErr = checkLinkBelongsToChain(create.getChainId(), create.getLinkId(), "切入环节");
        if (linkErr != null)
        {
            return linkErr;
        }
        String growthErr = checkLinkBelongsToChain(create.getChainId(), create.getGrowthLinkId(), "增长环节");
        if (growthErr != null)
        {
            return growthErr;
        }

        List<String> illegalPositions = illegalSchoolPositions(create.getSchoolPosition());
        if (!illegalPositions.isEmpty())
        {
            return StringUtils.format("学校切入位置非法：{}", SchoolPositionUtils.join(illegalPositions));
        }
        return checkCommonFields(create.getTrendSource(), create.getTrendText());
    }

    /** 修改挂接的校验（链与序号不可改，故只校验入参里带了的字段） */
    private String validateMapUpdate(IndustryMapUpdate update, FillIndustryMap existing)
    {
        String linkErr = checkLinkBelongsToChain(existing.getChainId(), update.getLinkId(), "切入环节");
        if (linkErr != null)
        {
            return linkErr;
        }
        // 多环节模式下「切入环节」是判重键的一部分：改环节可能撞上另一行，
        // 若不拦，改完库里就出现两行「同链同环节」，与新增时的校验自相矛盾
        if (evalParamService.getBool(SztbParamKeys.FILL_CHAIN_MULTI_LINK_ENABLED, false)
                && update.getLinkId() != null && update.getLinkId() != GROWTH_LINK_NONE)
        {
            long dup = industryMapMapper.selectCount(new LambdaQueryWrapper<FillIndustryMap>()
                    .eq(FillIndustryMap::getSubmissionId, existing.getSubmissionId())
                    .eq(FillIndustryMap::getChainId, existing.getChainId())
                    .eq(FillIndustryMap::getLinkId, update.getLinkId())
                    .ne(FillIndustryMap::getMapId, existing.getMapId()));
            if (dup > 0)
            {
                return "该产业链的这个切入环节已被另一行挂接，不能改成本环节";
            }
        }
        String growthErr = checkLinkBelongsToChain(existing.getChainId(), update.getGrowthLinkId(), "增长环节");
        if (growthErr != null)
        {
            return growthErr;
        }
        if (StringUtils.isNotEmpty(update.getSchoolPosition()))
        {
            List<String> illegalPositions = illegalSchoolPositions(update.getSchoolPosition());
            if (!illegalPositions.isEmpty())
            {
                return StringUtils.format("学校切入位置非法：{}", SchoolPositionUtils.join(illegalPositions));
            }
        }
        return checkCommonFields(update.getTrendSource(), update.getTrendText());
    }

    /** 趋势来源字典 + 趋势研判字数（新增与修改共用） */
    private String checkCommonFields(String trendSource, String trendText)
    {
        if (StringUtils.isNotEmpty(trendSource)
                && sztbDictMapper.existsDictValue(SztbDictTypes.TREND_SOURCE, trendSource) == null)
        {
            return StringUtils.format("趋势研判信息来源非法：{}", trendSource);
        }
        if (trendText != null && trendText.length() > TREND_TEXT_MAX)
        {
            return StringUtils.format("三年产业趋势研判不能超过 {} 字，当前 {} 字",
                    TREND_TEXT_MAX, trendText.length());
        }
        return null;
    }

    /**
     * 挑出不在字典 {@code eval_school_position} 里的码值（多选时逐项校验）
     *
     * <p>空串 / 纯分隔符返回空列表（「没填」由必填校验负责，这里不重复报非法）；
     * 字典一次取全量码值，避免逐个 {@code existsDictValue} 造成 N+1。
     */
    private List<String> illegalSchoolPositions(String schoolPosition)
    {
        List<String> codes = SchoolPositionUtils.split(schoolPosition);
        if (codes.isEmpty())
        {
            return new ArrayList<>();
        }
        List<String> dictValues = sztbDictMapper.selectDictValues(SztbDictTypes.SCHOOL_POSITION);
        Set<String> allowed = dictValues == null ? new HashSet<>() : new HashSet<>(dictValues);
        return codes.stream().filter(code -> !allowed.contains(code)).collect(Collectors.toList());
    }

    /**
     * 码值 → 中文标签（先收齐全批 distinct 码值再查，最多 6 次，字典本身只有 6 项）
     *
     * <p>查不到标签时回落原码：宁可让用户看到 {@code intelligent_mfg}，
     * 也不要展示空白（与 {@code SubmissionServiceImpl#statusLabel} 同一口径）。
     */
    private Map<String, String> schoolPositionLabels(Set<String> codes)
    {
        Map<String, String> labels = new HashMap<>();
        if (codes == null || codes.isEmpty())
        {
            return labels;
        }
        for (String code : codes)
        {
            String label = sztbDictMapper.selectDictLabel(SztbDictTypes.SCHOOL_POSITION, code);
            labels.put(code, StringUtils.isEmpty(label) ? code : label);
        }
        return labels;
    }

    /**
     * 校验环节属于指定链
     *
     * <p>linkId 为空或 0 时直接通过：0 是「未选」的哨兵（增长环节用），
     * 而 link_id 的必填性由提交校验把关（库中该列可空，见 fill/package-info 待确认清单），
     * 本方法只判归属——「环节是不是这条链的」。
     */
    private String checkLinkBelongsToChain(Long chainId, Long linkId, String label)
    {
        if (linkId == null || linkId == GROWTH_LINK_NONE)
        {
            return null;
        }
        DimChainLink link = chainLinkMapper.selectById(linkId);
        if (link == null || DEL_FLAG_DELETED.equals(link.getDelFlag()))
        {
            return StringUtils.format("{}不存在：{}", label, linkId);
        }
        if (!Objects.equals(chainId, link.getChainId()))
        {
            return StringUtils.format("{}不属于所选产业链：linkId={}", label, linkId);
        }
        return null;
    }

    /**
     * 校验一条证据企业（单条新增与批量新增共用）
     *
     * @param entId 企业ID
     * @param entRole 企业角色，可空（库中该列可空，必填性由提交校验把关，此处只判字典）
     * @param inChain 该链下已挂的证据企业ID集合（调用方一次查回，避免逐条 count 的 N+1）
     * @param chainEntIds 本链的<b>可挂企业池</b>，来自 {@link #enforceableChainEnts}；
     *        传 null 表示该链主数据没维护够、这次不做归属校验
     * @param seenInBatch 本批次内已出现的企业ID，跨批次重复由此拦截；单条新增传 null
     * @return 原因，null = 通过
     */
    private String validateEvidence(Long entId, String entRole, Set<Long> inChain, Set<Long> chainEntIds,
            Set<Long> seenInBatch)
    {
        if (entId == null)
        {
            return "证据企业不能为空";
        }
        DimSampleEnterprise enterprise = enterpriseMapper.selectById(entId);
        if (enterprise == null)
        {
            return StringUtils.format("证据企业不存在：{}", entId);
        }
        // 归属校验排在字典/重复之前：链外企业是「选错了主体」，比「角色填错」更根本，
        // 先报它，用户改一家企业比改一个角色省事
        if (chainEntIds != null && !chainEntIds.contains(entId))
        {
            return StringUtils.format("证据企业不属于所选产业链，请先在产业库把该企业挂到本链：{}",
                    enterprise.getEntName());
        }
        if (StringUtils.isNotEmpty(entRole)
                && sztbDictMapper.existsDictValue(SztbDictTypes.ENT_ATTR, entRole) == null)
        {
            return StringUtils.format("企业角色非法：{}", entRole);
        }
        // 同一批里重复挂同一家：uk_fie_map_ent 会在第二条上抛唯一键冲突，
        // 先查出来给一句能看懂的原因
        if (seenInBatch != null && !seenInBatch.add(entId))
        {
            return StringUtils.format("同一批里重复挂接同一家企业：{}", enterprise.getEntName());
        }
        if (inChain != null && inChain.contains(entId))
        {
            return StringUtils.format("该企业已在本链下，不能重复挂接：{}", enterprise.getEntName());
        }
        return null;
    }

    // ==================================================================
    // 私有工具
    // ==================================================================

    // ==================================================================
    // 同步保存的私有工具
    // ==================================================================

    /**
     * 同步保存新增分支的必填校验
     *
     * <p>同步保存的 DTO 同时服务新增与修改，字段上没法用 {@code @NotNull}（修改时大多可省），
     * 故把 {@link IndustryMapCreate} 上的必填口径搬到这里，文案保持一致。
     */
    private String checkSyncSaveRequired(IndustryMapSyncSave save)
    {
        if (save.getSubmissionId() == null)
        {
            return "册子ID不能为空";
        }
        if (save.getChainId() == null)
        {
            return "产业链不能为空";
        }
        if (SchoolPositionUtils.split(save.getSchoolPosition()).isEmpty())
        {
            return "学校切入位置不能为空";
        }
        if (!StringUtils.isNotEmpty(save.getTrendText()))
        {
            return "三年产业趋势研判不能为空";
        }
        if (!StringUtils.isNotEmpty(save.getTrendSource()))
        {
            return "信息来源类型不能为空";
        }
        return null;
    }

    /** 同步保存入参 → 新增入参（新增分支复用 {@link #validateMap} 与 {@link #insertMapRow}） */
    private IndustryMapCreate toCreate(IndustryMapSyncSave save)
    {
        IndustryMapCreate create = new IndustryMapCreate();
        create.setSubmissionId(save.getSubmissionId());
        create.setChainId(save.getChainId());
        create.setLinkId(save.getLinkId());
        create.setSchoolPosition(save.getSchoolPosition());
        create.setGrowthLinkId(save.getGrowthLinkId());
        create.setTechScenario(save.getTechScenario());
        create.setTrendText(save.getTrendText());
        create.setTrendSource(save.getTrendSource());
        return create;
    }

    /** 同步保存入参 → 修改入参（修改分支复用 {@link #validateMapUpdate} 与 {@link #patchMapRow}） */
    private IndustryMapUpdate toUpdate(IndustryMapSyncSave save, FillIndustryMap existing)
    {
        IndustryMapUpdate update = new IndustryMapUpdate();
        update.setMapId(existing.getMapId());
        update.setLinkId(save.getLinkId());
        update.setSchoolPosition(save.getSchoolPosition());
        update.setGrowthLinkId(save.getGrowthLinkId());
        update.setTechScenario(save.getTechScenario());
        update.setTrendText(save.getTrendText());
        update.setTrendSource(save.getTrendSource());
        return update;
    }

    /**
     * 插入一条挂接行（{@code create} 与 {@code syncSave} 共用）
     *
     * <p>序号由服务端按「当前已挂几条」分配，不接受前端传值（传了就会串号）；
     * 链编码从产业库冗余进来，列表与导出都不必再 join 一次产业库。
     *
     * @return 已带上自增主键的行
     */
    private FillIndustryMap insertMapRow(IndustryMapCreate create)
    {
        DimIndustryChain chain = chainMapper.selectById(create.getChainId());
        FillIndustryMap map = new FillIndustryMap();
        map.setSubmissionId(create.getSubmissionId());
        map.setSeqNo((int) industryMapMapper.countBySubmission(create.getSubmissionId()) + 1);
        map.setChainId(create.getChainId());
        map.setChainCode(chain.getChainCode());
        map.setLinkId(create.getLinkId());
        // 多选位置在写入口归一：去空白、去空项、去重保序、中文逗号统一成英文逗号。
        // 归一后为空说明调用方绕过了必填校验，落空串让提交校验去报「未选择」，
        // 而不是让 NOT NULL 列在 insert 时抛 500
        String schoolPosition = SchoolPositionUtils.normalize(create.getSchoolPosition());
        map.setSchoolPosition(schoolPosition == null ? "" : schoolPosition);
        // growth_link_id 是 NOT NULL DEFAULT 0，0 表示未选；传 null 会被 MP 的
        // 非空策略跳过、由库里的默认值兜住，但显式落 0 更不容易被后续改动的策略带偏
        map.setGrowthLinkId(create.getGrowthLinkId() == null ? GROWTH_LINK_NONE : create.getGrowthLinkId());
        map.setTechScenario(create.getTechScenario());
        map.setTrendText(create.getTrendText());
        map.setTrendSource(create.getTrendSource());
        // 派生列初值：新链还没有证据企业，显式写 0 而不是留 null，
        // 免得列表页在首次回填前显示空白
        map.setEvidenceCount(0);
        map.setEvidenceOkFlag(FLAG_NO);

        if (industryMapMapper.insert(map) <= 0)
        {
            throw new ServiceException(StringUtils.format("新增产业图挂接失败：submissionId={}, chainId={}",
                    create.getSubmissionId(), create.getChainId()));
        }
        return map;
    }

    /**
     * 修改一条挂接行并写审计（{@code updateMap} 与 {@code syncSave} 共用）
     *
     * <p>部分更新：只把入参里非空的字段组装进补丁对象，{@code updateById} 会忽略 null，
     * 未传的字段保持原值。{@code chain_id / seq_no} 不在入参里（换链等于删旧增新）。
     *
     * @return 修改后的行（已重查，派生列与审计时间都是最新的）
     */
    private FillIndustryMap patchMapRow(IndustryMapUpdate update, FillIndustryMap existing)
    {
        FillIndustryMap patch = new FillIndustryMap();
        patch.setMapId(update.getMapId());
        patch.setLinkId(update.getLinkId());
        // 多选位置同新增口径归一；入参没带（null）时归一结果也是 null，
        // 被 MyBatis-Plus 的非空策略跳过，保持库里原值不动
        patch.setSchoolPosition(SchoolPositionUtils.normalize(update.getSchoolPosition()));
        patch.setGrowthLinkId(update.getGrowthLinkId());
        patch.setTechScenario(update.getTechScenario());
        patch.setTrendText(update.getTrendText());
        patch.setTrendSource(update.getTrendSource());

        if (industryMapMapper.updateById(patch) <= 0)
        {
            throw new ServiceException(StringUtils.format("修改产业图挂接失败：mapId={}", update.getMapId()));
        }

        FillIndustryMap updated = industryMapMapper.selectById(update.getMapId());
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_MAP_EDIT, BIZ_TYPE_MAP,
                update.getMapId(), existing.getChainCode(), existing, updated, false);
        return updated;
    }

    /**
     * 按「整体声明」同步一条挂接行下的证据企业（交集保留 / 新增插入 / 缺失删除）
     *
     * <p><b>为什么不做「整表删了重建」</b>：证据行上挂着佐证附件（file_id / file_url），
     * 删了重插会让用户已上传的佐证材料全部丢失，而这次可能只是加了一家企业。
     * 交集里的行只改角色（且仅在声明里给了角色且与库中不同时才改）。
     *
     * <p><b>删除证据行时不清理 biz_file</b>，与 {@code removeEvidence} 保持同一口径：
     * 本类只删证据行本身，附件清理由文件模块的孤儿回收负责。
     *
     * <p>调用前提：{@code declared} 已通过 {@link #validateEvidence} 的逐条校验，
     * 本方法只负责差集落库与审计，不再做业务校验。
     *
     * @param map 已落库的挂接行（用它的 mapId 与 chainCode）
     * @param declared 声明式证据清单（已去重、顺序保持入参顺序）
     */
    private void syncEvidences(FillIndustryMap map, List<IndustryEvidenceItem> declared)
    {
        Long mapId = map.getMapId();
        Map<Long, FillIndustryEvidence> current = new LinkedHashMap<>();
        for (FillIndustryEvidence row : industryEvidenceMapper.selectList(
                new LambdaQueryWrapper<FillIndustryEvidence>().eq(FillIndustryEvidence::getMapId, mapId)))
        {
            if (row.getEntId() != null)
            {
                current.putIfAbsent(row.getEntId(), row);
            }
        }
        Set<Long> declaredIds = declared.stream().map(IndustryEvidenceItem::getEntId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // 企业名一次查回：审计的 bizCode 里要带企业名，逐条查就是 N+1
        Set<Long> allEntIds = new LinkedHashSet<>(declaredIds);
        allEntIds.addAll(current.keySet());
        Map<Long, String> entNames = orgNameService.enterpriseNames(allEntIds);
        String chainCode = map.getChainCode();

        int removed = 0;
        for (FillIndustryEvidence row : current.values())
        {
            if (declaredIds.contains(row.getEntId()))
            {
                continue;
            }
            industryEvidenceMapper.deleteById(row.getEvidenceId());
            removed++;
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_EVIDENCE_REMOVE,
                    BIZ_TYPE_EVIDENCE, row.getEvidenceId(),
                    evidenceBizCode(chainCode, entNames.get(row.getEntId())), row, null, false);
        }

        int added = 0;
        int roleChanged = 0;
        for (IndustryEvidenceItem item : declared)
        {
            FillIndustryEvidence exists = current.get(item.getEntId());
            if (exists == null)
            {
                FillIndustryEvidence evidence = new FillIndustryEvidence();
                evidence.setMapId(mapId);
                evidence.setEntId(item.getEntId());
                evidence.setEntRole(item.getEntRole());
                evidence.setFileId(item.getFileId());
                evidence.setFileUrl(item.getFileUrl());
                if (industryEvidenceMapper.insert(evidence) <= 0)
                {
                    throw new ServiceException(StringUtils.format("同步链上证据企业失败：mapId={}, entId={}",
                            mapId, item.getEntId()));
                }
                added++;
                bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_EVIDENCE_ADD,
                        BIZ_TYPE_EVIDENCE, evidence.getEvidenceId(),
                        evidenceBizCode(chainCode, entNames.get(item.getEntId())), null, evidence, false);
                continue;
            }
            // 角色：声明里给了才改。留空表示沿用原值——前端表单没填角色时不该把已填的角色清掉
            if (StringUtils.isNotEmpty(item.getEntRole()) && !Objects.equals(item.getEntRole(), exists.getEntRole()))
            {
                FillIndustryEvidence patch = new FillIndustryEvidence();
                patch.setEvidenceId(exists.getEvidenceId());
                patch.setEntRole(item.getEntRole());
                industryEvidenceMapper.updateById(patch);
                roleChanged++;
                bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.INDUSTRY_EVIDENCE_EDIT,
                        BIZ_TYPE_EVIDENCE, exists.getEvidenceId(),
                        evidenceBizCode(chainCode, entNames.get(exists.getEntId())), exists,
                        industryEvidenceMapper.selectById(exists.getEvidenceId()), false);
            }
        }
        log.info("链上证据企业已同步：mapId={}, 新增={}, 删除={}, 改角色={}", mapId, added, removed, roleChanged);
    }

    /** 该挂接行下已挂的证据企业ID集合 */
    private Set<Long> entIdsOfMap(Long mapId)
    {
        List<FillIndustryEvidence> rows = industryEvidenceMapper.selectList(
                new LambdaQueryWrapper<FillIndustryEvidence>().eq(FillIndustryEvidence::getMapId, mapId));
        return rows.stream().map(FillIndustryEvidence::getEntId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    /**
     * 本链的「可挂企业池」——够大就返回池子用于归属校验，不够大返回 null 表示放行
     *
     * <p><b>为什么要这个门槛，而不是无脑按 {@code dim_enterprise_chain} 硬判</b>：
     * 归属校验与 BR-FILL-02 的「证据企业 ≥{@code evidenceFloor.chainEvidence} 家」是两条会打架的规则。
     * 若某条链在 {@code dim_enterprise_chain} 里只挂了 1 家企业，硬判的后果是这家企业最多挂 1 条，
     * 而 BR-FILL-02 要求 ≥3 家——两条规则同时成立即无解，册子永远提交不了，且用户无论怎么改都改不出来。
     * 所以只有当本链企业池 ≥ 证据企业下限时（即用户<b>有能力</b>选够数）才判归属；
     * 池子不够大说明该链的主数据还没维护，此时放行是唯一不会把用户锁死的选择。
     *
     * <p>门槛随主数据自愈：教务处把企业挂链补齐、池子涨到下限以上，这条校验就自动生效，不需要改代码。
     *
     * <p>代价是「主数据没维护的链仍能挂链外企业」——这个缺口由 V&V 与后续的主数据录入覆盖，
     * 不是代码能解的；刻意不选「宁可锁死也要拦住」。
     *
     * @param chainId 产业链ID
     * @return 企业ID集合；池子不足下限时返回 null（= 不校验）
     */
    private Set<Long> enforceableChainEnts(Long chainId)
    {
        if (chainId == null)
        {
            return null;
        }
        List<Long> entIds = enterpriseChainMapper.selectEntIdsByChain(chainId);
        Set<Long> pool = entIds == null ? Collections.emptySet()
                : entIds.stream().filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
        return pool.size() >= intParam(SztbParamKeys.FILL_CHAIN_EVIDENCE_MIN, DEFAULT_CHAIN_EVIDENCE_MIN)
                ? pool : null;
    }

    /** 取整数参数（同 SubmissionServiceImpl 的口径：取不到才回退默认值） */
    private int intParam(String key, int defaultValue)
    {
        BigDecimal value = evalParamService.getDecimal(key, BigDecimal.valueOf(defaultValue));
        return value == null ? defaultValue : value.intValue();
    }

    /** 某挂接行的证据明细（含企业名与角色标签） */
    private List<IndustryEvidenceVo> evidencesOfMap(Long mapId)
    {
        List<FillIndustryEvidence> rows = industryEvidenceMapper.selectList(
                new LambdaQueryWrapper<FillIndustryEvidence>()
                        .eq(FillIndustryEvidence::getMapId, mapId)
                        .orderByAsc(FillIndustryEvidence::getEvidenceId));
        List<IndustryEvidenceVo> vos = IndustryMapMapping.INSTANCE.toEvidenceVoList(rows);
        fillEvidenceNames(vos);
        return vos;
    }

    /** 批量补挂接行的展示名（链名 + 切入/增长环节名 + 切入位置中文标签），一次取回避免 N+1 */
    private void fillMapNames(List<IndustryMapVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Map<Long, String> chainNames = chainNames(vos.stream().map(IndustryMapVo::getChainId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        Set<Long> linkIds = new HashSet<>();
        for (IndustryMapVo vo : vos)
        {
            if (vo.getLinkId() != null)
            {
                linkIds.add(vo.getLinkId());
            }
            // growth_link_id=0 是「未选」，不是合法的环节ID，别拿它去查环节名
            if (vo.getGrowthLinkId() != null && vo.getGrowthLinkId() != GROWTH_LINK_NONE)
            {
                linkIds.add(vo.getGrowthLinkId());
            }
        }
        Map<Long, String> linkNames = linkNames(linkIds);
        // 切入位置是多选（逗号串）：先收齐全批 distinct 码值再查标签，最多 6 次
        Set<String> positionCodes = new HashSet<>();
        for (IndustryMapVo vo : vos)
        {
            positionCodes.addAll(SchoolPositionUtils.split(vo.getSchoolPosition()));
        }
        Map<String, String> positionLabels = schoolPositionLabels(positionCodes);
        for (IndustryMapVo vo : vos)
        {
            vo.setChainName(chainNames.get(vo.getChainId()));
            vo.setLinkName(linkNames.get(vo.getLinkId()));
            vo.setGrowthLinkName(vo.getGrowthLinkId() == null ? null : linkNames.get(vo.getGrowthLinkId()));
            List<String> positions = SchoolPositionUtils.split(vo.getSchoolPosition());
            vo.setSchoolPositionList(positions);
            vo.setSchoolPositionLabel(SchoolPositionUtils.labelJoin(positions, positionLabels));
        }
    }

    /** 批量补证据行的展示名（企业名 + 角色标签） */
    private void fillEvidenceNames(List<IndustryEvidenceVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        Set<Long> entIds = vos.stream().map(IndustryEvidenceVo::getEntId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = entIds.isEmpty() ? new HashMap<>() : orgNameService.enterpriseNames(entIds);
        for (IndustryEvidenceVo vo : vos)
        {
            vo.setEntName(vo.getEntId() == null ? null : names.get(vo.getEntId()));
            vo.setEntRoleLabel(sztbDictMapper.selectDictLabel(SztbDictTypes.ENT_ATTR, vo.getEntRole()));
        }
    }

    private Map<Long, String> chainNames(Set<Long> chainIds)
    {
        if (chainIds == null || chainIds.isEmpty())
        {
            return new HashMap<>();
        }
        return chainMapper.selectBatchIds(chainIds).stream()
                .collect(Collectors.toMap(DimIndustryChain::getChainId, DimIndustryChain::getChainName,
                        (a, b) -> a));
    }

    private Map<Long, String> linkNames(Set<Long> linkIds)
    {
        if (linkIds == null || linkIds.isEmpty())
        {
            return new HashMap<>();
        }
        return chainLinkMapper.selectBatchIds(linkIds).stream()
                .collect(Collectors.toMap(DimChainLink::getLinkId, DimChainLink::getLinkName, (a, b) -> a));
    }

    /**
     * 审计业务码：链编码 + 企业名
     *
     * <p>证据表本身没有可读编码（主键是自增的 evidence_id），翻审计日志时
     * 只有 ID 看不出这条记录是谁跟谁的，故拼一个「链/企业」的可读码。
     */
    private String evidenceBizCode(String chainCode, String entName)
    {
        if (StringUtils.isEmpty(entName))
        {
            return chainCode;
        }
        return StringUtils.isEmpty(chainCode) ? entName : StringUtils.format("{}/{}", chainCode, entName);
    }

    /** 批量取名之外的单条取名（单条新增/修改时用） */
    private String enterpriseName(Long entId)
    {
        if (entId == null)
        {
            return null;
        }
        return orgNameService.enterpriseNames(Collections.singleton(entId)).get(entId);
    }
}
