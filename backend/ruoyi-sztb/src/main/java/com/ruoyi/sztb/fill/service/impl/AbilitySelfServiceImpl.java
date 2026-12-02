package com.ruoyi.sztb.fill.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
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
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageInfo;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelfEvidence;
import com.ruoyi.sztb.fill.domain.query.AbilitySelfQuery;
import com.ruoyi.sztb.fill.domain.update.AbilitySelfBatchUpdate;
import com.ruoyi.sztb.fill.domain.update.AbilitySelfItem;
import com.ruoyi.sztb.fill.domain.vo.AbilityDiagnosisVo;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;
import com.ruoyi.sztb.fill.domain.vo.AnchorScaleOptionVo;
import com.ruoyi.sztb.fill.mapper.FillAbilitySelfEvidenceMapper;
import com.ruoyi.sztb.fill.mapper.FillAbilitySelfMapper;
import com.ruoyi.sztb.fill.mapping.AbilitySelfMapping;
import com.ruoyi.sztb.fill.service.IAbilitySelfService;
import com.ruoyi.sztb.fill.service.IFillDerivedColumnService;
import com.ruoyi.sztb.fill.service.ISubmissionService;
import com.ruoyi.sztb.org.domain.entity.DimAnchorScale;
import com.ruoyi.sztb.org.mapper.DimAnchorScaleMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;

/**
 * 能力表五维自评服务实现（模块 04 / T04-4）
 *
 * <p>「学校能力表」判断的是「能不能做成」：五维（师资 / 课程 / 实训 / 企业合作 / 成本）
 * 各选 1-5 档 + 说明 + 佐证。<b>五维一次保存</b>，不做单维接口——
 * 能力表是一个整体结论，用户在同一屏里对着五个维度互相比较着打分，
 * 单维保存会让「保存到一半」这种中间态暴露给后端。
 *
 * <p><b>五维必须一次填齐</b>：缺维时直接 {@code R.fail} 并把缺的维度用中文点出来
 * （「缺少：师资、成本」），比让用户自己数哪一维没填更快。
 *
 * <p><b>量表版本必须落库</b>（BR-DICT-05）：自评与校评共用量表但版本可以不同，
 * 不存版本事后换量表就无法复算当时的档位意味着什么。故保存时 {@code scale_version}
 * 必填，查询量表也必须带版本（不传则取当前最新版本，并把该版本写进查询条件）。
 *
 * <p>低星提醒与系统初拟诊断（{@code sys_tip_flag / sys_tip_text}）由派生列服务按参数
 * {@code ability.tipBelowStar}（默认 3）统一回填，本类不重复实现判定，
 * 只在保存后触发；本类里的诊断预览（{@link #diagnosis}）不落库，是同一套量表口径的只读组装。
 *
 * <p><b>读方法也有可见性守卫</b>（{@code submissionService.visibleError}）：自评与诊断
 * 都是册子私有内容，按 ID 直取时若不校验，改一下 URL 就能读到别专业的五维打分。
 * 锚点量表选项查的是全校公用的基础数据，不加守卫。
 *
 * @author ocy
 */
@Service
public class AbilitySelfServiceImpl implements IAbilitySelfService
{
    private static final Logger log = LoggerFactory.getLogger(AbilitySelfServiceImpl.class);

    /** 标志位 */
    private static final String FLAG_YES = "1";
    private static final String FLAG_NO = "0";

    /** 量表启用状态 */
    private static final String SCALE_STATUS_NORMAL = "0";

    /** 自评档位的上下限（锚点量表是 1-5 档） */
    private static final int LEVEL_MIN = 1;
    private static final int LEVEL_MAX = 5;

    /** 低星提醒档位线的兜底值，与 eval_param_def 的默认值（ability.tipBelowStar=3）一致 */
    private static final int DEFAULT_TIP_BELOW_STAR = 3;

    /**
     * 五维的中文名（报「缺哪几维」时用）
     *
     * <p>顺序就是页面上的展示顺序。字典 {@code eval_ability_dim} 是取标签的正式来源，
     * 这份常量只在字典取不到标签时兜底——报错信息不该因为字典缺一行就变成一堆英文码。
     */
    private static final Map<String, String> DIM_LABELS = new LinkedHashMap<>();

    static
    {
        DIM_LABELS.put("faculty", "师资");
        DIM_LABELS.put("course", "课程");
        DIM_LABELS.put("training", "实训");
        DIM_LABELS.put("enterprise", "企业合作");
        DIM_LABELS.put("cost", "成本");
    }

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE_ABILITY = "fill_ability_self";

    /** 动作名（拼「xx成功 / xx失败」） */
    private static final String ACTION_SAVE = "保存";
    private static final String ACTION_CONFIRM = "确认";

    /** 列表接口定位不到唯一一份册子时的统一提示 */
    private static final String DENIED_NO_SUBMISSION = "查询失败，请指定册子";

    @Autowired
    private FillAbilitySelfMapper abilitySelfMapper;

    @Autowired
    private FillAbilitySelfEvidenceMapper abilitySelfEvidenceMapper;

    @Autowired
    private DimAnchorScaleMapper anchorScaleMapper;

    @Autowired
    private ISubmissionService submissionService;

    @Autowired
    private IFillDerivedColumnService derivedColumnService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IBizAuditService bizAuditService;

    // ==================================================================
    // 查询
    // ==================================================================

    @Override
    public TableDataInfo<AbilitySelfVo> pageQuery(AbilitySelfQuery query)
    {
        // 可见性校验排在查数据之前：submission_id 只保证「按这一份册子过滤」，
        // 不保证「这一份册子动得了」——别专业的册子ID 一样能查出人家的五维自评
        Page<?> pendingPage = PageSupport.detachPendingPage();
        Long submissionId = query.getSubmissionId();
        String denied = submissionId == null ? DENIED_NO_SUBMISSION
                : submissionService.visibleError(submissionId);
        if (denied != null)
        {
            return PageSupport.deniedPage(denied);
        }
        PageSupport.rearm(pendingPage);

        LambdaQueryWrapper<FillAbilitySelf> lqw = new LambdaQueryWrapper<>();
        // 册子ID 是隔离键，无条件带上：传空时生成 = NULL，一行都查不出来（fail-closed）
        lqw.eq(FillAbilitySelf::getSubmissionId, submissionId);
        lqw.eq(StringUtils.isNotEmpty(query.getDimCode()), FillAbilitySelf::getDimCode, query.getDimCode());
        lqw.orderByAsc(FillAbilitySelf::getId);

        List<FillAbilitySelf> list = abilitySelfMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();
        return new TableDataInfo<>(toVos(list), total);
    }

    @Override
    public R<List<AbilitySelfVo>> listBySubmission(Long submissionId)
    {
        if (submissionId == null)
        {
            return R.fail(DENIED_NO_SUBMISSION);
        }
        // 参数里带着册子ID 不等于看得见这份册子：换个 ID 就能读别专业的自评
        String denied = submissionService.visibleError(submissionId);
        if (denied != null)
        {
            return R.fail(denied);
        }
        // 只回已填的维度（不补空行）：前端要的是「哪几维已评、评了几档」，
        // 补出来的空行没有 ID，反而会让页面以为已经保存过
        List<FillAbilitySelf> rows = sortByDimOrder(selectBySubmission(submissionId));
        return R.ok(toVos(rows));
    }

    // ==================================================================
    // 保存与确认
    // ==================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> saveBatch(AbilitySelfBatchUpdate batch)
    {
        Long submissionId = batch.getSubmissionId();
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }

        List<AbilitySelfItem> items = batch.getDims();
        if (items == null || items.isEmpty())
        {
            return R.fail(ACTION_SAVE + "失败，自评条目不能为空");
        }
        List<String> dictOrder = sztbDictMapper.selectDictValues(SztbDictTypes.ABILITY_DIM);
        Set<String> dictDims = new HashSet<>(dictOrder);

        // 先整体校验、再统一落库：@Transactional 只对异常回滚，
        // 中途 return R.fail 会把前面已写入的维度提交掉，用户收到「失败」却发现前两维已经存进去了
        Set<String> submittedDims = new HashSet<>();
        for (AbilitySelfItem item : items)
        {
            String dimCode = item.getDimCode();
            if (!dictDims.contains(dimCode))
            {
                return R.fail(StringUtils.format(ACTION_SAVE + "失败，自评维度非法：{}", dimCode));
            }
            // 同一维度在一次请求里出现两次时，后一条会覆盖前一条，用户看到的结果与填写顺序有关，
            // 与其猜他想表达什么，不如让前端把重复项去掉
            if (!submittedDims.add(dimCode))
            {
                return R.fail(StringUtils.format(ACTION_SAVE + "失败，同一维度重复提交：{}", dimLabel(dimCode)));
            }
            if (item.getAnchorLevel() == null || item.getAnchorLevel() < LEVEL_MIN
                    || item.getAnchorLevel() > LEVEL_MAX)
            {
                return R.fail(StringUtils.format(ACTION_SAVE + "失败，{}档位必须是 {}~{} 档：{}",
                        dimLabel(dimCode), LEVEL_MIN, LEVEL_MAX, item.getAnchorLevel()));
            }
            // BR-DICT-05：不存量表版本，事后换量表就无法复算当时的档位意味着什么
            if (StringUtils.isEmpty(item.getScaleVersion()))
            {
                return R.fail(StringUtils.format(ACTION_SAVE + "失败，{}的量表版本号不能为空",
                        dimLabel(dimCode)));
            }
            if (StringUtils.isBlank(item.getDescText()))
            {
                return R.fail(StringUtils.format(ACTION_SAVE + "失败，{}的结构化说明不能为空",
                        dimLabel(dimCode)));
            }
        }

        // 五维齐全：能力表是一个整体结论，缺一维的雷达图是画不出来的。
        // 期望集合取字典值（顺序也按字典），字典取不到时回退常量，保证这条校验不依赖字典是否配全
        List<String> expectedDims = dictOrder == null || dictOrder.isEmpty()
                ? new ArrayList<>(DIM_LABELS.keySet()) : dictOrder;
        List<String> missing = expectedDims.stream()
                .filter(dim -> !submittedDims.contains(dim))
                .map(this::dimLabel)
                .collect(Collectors.toList());
        if (!missing.isEmpty())
        {
            return R.fail(StringUtils.format(ACTION_SAVE + "失败，五维自评必须一次填齐，缺少：{}",
                    String.join("、", missing)));
        }

        EvalSubmission submission = submissionService.selectExisting(submissionId);
        String bizCode = submission == null ? null : submission.getSubmissionCode();
        for (AbilitySelfItem item : items)
        {
            List<Long> evidenceIds = resolveEvidenceIds(item);
            Long firstFileId = evidenceIds.isEmpty() ? null : evidenceIds.get(0);
            FillAbilitySelf existing = selectByDim(submissionId, item.getDimCode());
            Long id;
            if (existing == null)
            {
                FillAbilitySelf row = new FillAbilitySelf();
                // submission_id 由外层携带并回填：入参里每一维各带一份会让「同一请求两条指向不同册子」成为可能
                row.setSubmissionId(submissionId);
                row.setDimCode(item.getDimCode());
                row.setAnchorLevel(item.getAnchorLevel());
                row.setScaleVersion(item.getScaleVersion());
                row.setDescText(item.getDescText());
                row.setEvidenceFileId(firstFileId);
                // 两个软提醒位先置未提醒，紧接着由派生列服务按参数重算
                row.setSysTipFlag(FLAG_NO);
                row.setConfirmFlag(FLAG_NO);
                if (abilitySelfMapper.insert(row) <= 0)
                {
                    throw new ServiceException(StringUtils.format("保存五维自评失败：submissionId={}, dimCode={}",
                            submissionId, item.getDimCode()));
                }
                id = row.getId();
            }
            else
            {
                FillAbilitySelf patch = new FillAbilitySelf();
                patch.setId(existing.getId());
                patch.setAnchorLevel(item.getAnchorLevel());
                patch.setScaleVersion(item.getScaleVersion());
                patch.setDescText(item.getDescText());
                patch.setEvidenceFileId(firstFileId);
                if (abilitySelfMapper.updateById(patch) <= 0)
                {
                    throw new ServiceException(StringUtils.format("保存五维自评失败：id={}, dimCode={}",
                            existing.getId(), item.getDimCode()));
                }
                id = existing.getId();
            }

            // 佐证附件覆盖写：能力表是整表覆盖写语义，附件列表同样整体替换（先删后插）
            replaceEvidence(id, evidenceIds);

            // 档位变了，低星提醒与系统初拟诊断要跟着重算（阈值走参数 ability.tipBelowStar）
            derivedColumnService.refreshAbility(id);

            // 审计的 after 取回读结果：上面那个补丁对象只有四个字段，
            // 直接拿它当 after 会把 sys_tip_flag / confirm_flag 记成 null
            FillAbilitySelf updated = abilitySelfMapper.selectById(id);
            bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.ABILITY_SELF_SAVE,
                    BIZ_TYPE_ABILITY, id, abilityBizCode(bizCode, item.getDimCode()), existing, updated, false);
        }

        log.info("五维自评已保存：submissionId={}, 维度数={}, dims={}", submissionId, items.size(), submittedDims);
        return R.to(true, null, ACTION_SAVE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> confirm(Long submissionId)
    {
        String err = submissionService.editableError(submissionId);
        if (err != null)
        {
            return R.fail(err);
        }
        List<FillAbilitySelf> before = selectBySubmission(submissionId);
        if (before.isEmpty())
        {
            // 先查再写：没有自评行时下面那条 UPDATE 会匹配 0 行，
            // 但「确认了个空」不该是一条成功的日志
            return R.fail(ACTION_CONFIRM + "失败，该册子还没有五维自评，请先保存自评结果");
        }

        // 重复确认拒绝而不是幂等放过：确认是负责人对诊断文本的一次表态，
        // 让它可重复会把「谁在什么时候确认的」这条信息稀释掉
        if (before.stream().allMatch(row -> FLAG_YES.equals(row.getConfirmFlag())))
        {
            return R.fail(ACTION_CONFIRM + "失败，五维差距诊断已确认过，无需重复确认");
        }

        // BR-FILL-04「系统初拟差距诊断，负责人确认」：确认是整表动作，
        // 一次 UPDATE 把该册子的五维一起置 1，避免出现「确认了三维护、二维没确认」
        int updated = abilitySelfMapper.update(null, new LambdaUpdateWrapper<FillAbilitySelf>()
                .eq(FillAbilitySelf::getSubmissionId, submissionId)
                .set(FillAbilitySelf::getConfirmFlag, FLAG_YES));
        if (updated <= 0)
        {
            throw new ServiceException(StringUtils.format("确认五维自评失败：submissionId={}", submissionId));
        }

        EvalSubmission submission = submissionService.selectExisting(submissionId);
        String bizCode = submission == null ? null : submission.getSubmissionCode();
        bizAuditService.recordChange(SztbAuditModule.FILL, SztbAuditAction.ABILITY_SELF_CONFIRM,
                BIZ_TYPE_ABILITY, submissionId, bizCode, before, selectBySubmission(submissionId), false);
        log.info("五维自评已确认：submissionId={}, 确认行数={}", submissionId, updated);
        return R.to(true, null, ACTION_CONFIRM);
    }

    // ==================================================================
    // 量表与诊断
    // ==================================================================

    @Override
    public R<List<AnchorScaleOptionVo>> anchorScaleOptions(String dimCode, String scaleVersion)
    {
        // BR-DICT-05：不带版本会混用两套量表口径，故版本可空时必须取当前最新版本再查
        String version = StringUtils.isNotEmpty(scaleVersion) ? scaleVersion
                : abilitySelfMapper.selectLatestScaleVersion();
        if (StringUtils.isEmpty(version))
        {
            return R.fail("查询失败，锚点量表暂无生效版本，请联系教务处维护量表基础数据");
        }
        List<DimAnchorScale> rows = anchorScaleMapper.selectList(new LambdaQueryWrapper<DimAnchorScale>()
                .eq(DimAnchorScale::getScaleVersion, version)
                .eq(StringUtils.isNotEmpty(dimCode), DimAnchorScale::getDimCode, dimCode)
                .eq(DimAnchorScale::getStatus, SCALE_STATUS_NORMAL)
                .orderByAsc(DimAnchorScale::getAnchorLevel));
        List<AnchorScaleOptionVo> vos = rows.stream()
                .map(s -> new AnchorScaleOptionVo(s.getAnchorLevel(), s.getLevelLabel(), s.getDescriptor(),
                        s.getRangeHint()))
                .collect(Collectors.toList());
        return R.ok(vos);
    }

    @Override
    public R<List<AbilityDiagnosisVo>> diagnosis(Long submissionId)
    {
        // 诊断文本是从该册子的五维自评算出来的，与自评同属册子私有内容，守卫口径也一致
        String denied = submissionService.visibleError(submissionId);
        if (denied != null)
        {
            return R.fail(denied);
        }
        int tipBelowStar = intParam(SztbParamKeys.FILL_TIP_BELOW_STAR, DEFAULT_TIP_BELOW_STAR);
        List<AbilityDiagnosisVo> vos = new ArrayList<>();
        for (FillAbilitySelf row : sortByDimOrder(selectBySubmission(submissionId)))
        {
            String label = dimLabel(row.getDimCode());
            DimAnchorScale scale = anchorScale(row.getScaleVersion(), row.getDimCode(), row.getAnchorLevel());
            AbilityDiagnosisVo vo = new AbilityDiagnosisVo();
            vo.setDimCode(row.getDimCode());
            vo.setDimLabel(label);
            vo.setAnchorLevel(row.getAnchorLevel());
            // 量表缺档时两个字段留空而不是编造文案：量表缺档是基础数据问题，
            // 编一句「暂无」会让前端以为这维本来就没有描述
            vo.setLevelLabel(scale == null ? null : scale.getLevelLabel());
            vo.setDescriptor(scale == null ? null : scale.getDescriptor());
            vo.setTipText(buildTipText(label, row.getAnchorLevel(), scale, tipBelowStar));
            vos.add(vo);
        }
        return R.ok(vos);
    }

    // ==================================================================
    // 私有工具
    // ==================================================================

    /** 该册子的自评行（本模块最多 5 行） */
    private List<FillAbilitySelf> selectBySubmission(Long submissionId)
    {
        if (submissionId == null)
        {
            return new ArrayList<>();
        }
        return abilitySelfMapper.selectList(new LambdaQueryWrapper<FillAbilitySelf>()
                .eq(FillAbilitySelf::getSubmissionId, submissionId));
    }

    /** 按 (册子, 维度) 取行：uk_fas_sub_dim 保证至多一条，limit 1 只是防御历史脏数据 */
    private FillAbilitySelf selectByDim(Long submissionId, String dimCode)
    {
        return abilitySelfMapper.selectOne(new LambdaQueryWrapper<FillAbilitySelf>()
                .eq(FillAbilitySelf::getSubmissionId, submissionId)
                .eq(FillAbilitySelf::getDimCode, dimCode)
                .last("limit 1"));
    }

    /**
     * 取某版本某维度的某一个档位
     *
     * <p>三列都是业务键的一部分（uk_scale_ver_dim_level），缺一不可：
     * 版本不同则同一档位的含义不同，这正是 BR-DICT-05 要求存版本的原因。
     */
    private DimAnchorScale anchorScale(String scaleVersion, String dimCode, Integer anchorLevel)
    {
        if (StringUtils.isEmpty(scaleVersion) || StringUtils.isEmpty(dimCode) || anchorLevel == null)
        {
            return null;
        }
        return anchorScaleMapper.selectOne(new LambdaQueryWrapper<DimAnchorScale>()
                .eq(DimAnchorScale::getScaleVersion, scaleVersion)
                .eq(DimAnchorScale::getDimCode, dimCode)
                .eq(DimAnchorScale::getAnchorLevel, anchorLevel)
                .eq(DimAnchorScale::getStatus, SCALE_STATUS_NORMAL)
                .last("limit 1"));
    }

    /**
     * 组系统提示语（诊断预览用）
     *
     * <p>档位低于提醒线给差距提示、否则给达标说明；量表缺档时降级为固定模板
     * ——口径与 {@code FillDerivedColumnServiceImpl#buildTipText} 保持一致，
     * 因为预览与落库的 sys_tip_text 是同一条文案的两种展示形态，不该两套说法。
     */
    private String buildTipText(String dimLabel, Integer anchorLevel, DimAnchorScale scale, int tipBelowStar)
    {
        boolean low = anchorLevel != null && anchorLevel < tipBelowStar;
        if (scale == null)
        {
            return low
                    ? StringUtils.format("{}自评 {} 档，低于提醒线 {} 档，请补充说明或佐证材料",
                            dimLabel, anchorLevel, tipBelowStar)
                    : StringUtils.format("{}自评 {} 档，已达提醒线 {} 档", dimLabel, anchorLevel, tipBelowStar);
        }
        String descriptor = StringUtils.isEmpty(scale.getDescriptor()) ? "" : "：" + scale.getDescriptor();
        if (low)
        {
            return StringUtils.format("{}当前 {} 档（{}）{}，低于提醒线 {} 档，建议补充差距分析与提升举措",
                    dimLabel, anchorLevel, scale.getLevelLabel(), descriptor, tipBelowStar);
        }
        return StringUtils.format("{}当前 {} 档（{}）{}，已达提醒线 {} 档",
                dimLabel, anchorLevel, scale.getLevelLabel(), descriptor, tipBelowStar);
    }

    /**
     * 按字典顺序排五维
     *
     * <p>顺序取 {@code eval_ability_dim} 字典值的顺序，<b>不按主键</b>：
     * 五维是「师资 → 课程 → 实训 → 企业合作 → 成本」这样一条固定叙事，
     * 主键顺序取决于用户先填了哪一维，今天填师资在先、明天先填成本，页面顺序就会跳。
     * 字典取不到时回退到常量顺序，保证顺序始终稳定。
     */
    private List<FillAbilitySelf> sortByDimOrder(List<FillAbilitySelf> rows)
    {
        List<String> dictOrder = sztbDictMapper.selectDictValues(SztbDictTypes.ABILITY_DIM);
        final List<String> order = dictOrder == null || dictOrder.isEmpty()
                ? new ArrayList<>(DIM_LABELS.keySet()) : dictOrder;
        return rows.stream()
                .sorted(Comparator.comparingInt(row -> {
                    int index = order.indexOf(row.getDimCode());
                    return index < 0 ? Integer.MAX_VALUE : index;
                }))
                .collect(Collectors.toList());
    }

    private List<AbilitySelfVo> toVos(List<FillAbilitySelf> rows)
    {
        List<AbilitySelfVo> vos = AbilitySelfMapping.INSTANCE.toVoList(rows);
        for (AbilitySelfVo vo : vos)
        {
            vo.setDimLabel(dimLabel(vo.getDimCode()));
        }
        fillEvidenceFiles(vos);
        return vos;
    }

    /**
     * 归一化佐证附件ID：新字段 {@code evidenceFileIds}（多份）优先，
     * 为空时回退单份兼容字段 {@code evidenceFileId}（旧前端/旧调用方只传单份时仍可用）。
     *
     * @return 归一化后的附件ID列表（去 null，可能为空列表）
     */
    private List<Long> resolveEvidenceIds(AbilitySelfItem item)
    {
        if (item.getEvidenceFileIds() != null && !item.getEvidenceFileIds().isEmpty())
        {
            return new ArrayList<>(item.getEvidenceFileIds());
        }
        if (item.getEvidenceFileId() != null)
        {
            List<Long> single = new ArrayList<>(1);
            single.add(item.getEvidenceFileId());
            return single;
        }
        return new ArrayList<>();
    }

    /**
     * 覆盖写某自评行的佐证子表：先删旧、再按序插新。
     *
     * <p>能力表保存是「整表覆盖写」语义（见 {@link #saveBatch}），附件列表同样整体替换，
     * 不做增量 diff——这才能保证「删掉的附件」真正从该维移除，而不是残留在子表里。
     * 子表无 del_flag，物理删即可；同维内 {@code sort_no} 决定前端展示顺序。
     */
    private void replaceEvidence(Long selfId, List<Long> evidenceIds)
    {
        abilitySelfEvidenceMapper.delete(new LambdaQueryWrapper<FillAbilitySelfEvidence>()
                .eq(FillAbilitySelfEvidence::getSelfId, selfId));
        if (evidenceIds == null || evidenceIds.isEmpty())
        {
            return;
        }
        int sort = 0;
        for (Long fileId : evidenceIds)
        {
            if (fileId == null)
            {
                continue;
            }
            FillAbilitySelfEvidence row = new FillAbilitySelfEvidence();
            row.setSelfId(selfId);
            row.setFileId(fileId);
            row.setSortNo(sort++);
            abilitySelfEvidenceMapper.insert(row);
        }
    }

    /**
     * 批量回填自评行的佐证附件ID列表（一维多份）。
     *
     * <p>一次性按 {@code self_id in (...)} 取全部子表行再按行分组，避免 N+1；
     * 父表自评行最多 5 行、每行附件数少，一次 in 查询足够。文件名的解析留给前端
     * （前端已有 {@code getBizFile(fileId)} 的既有姿势），后端只下发 ID，不再跨模块 join biz_file。
     */
    private void fillEvidenceFiles(List<AbilitySelfVo> vos)
    {
        if (vos == null || vos.isEmpty())
        {
            return;
        }
        List<Long> selfIds = vos.stream().map(AbilitySelfVo::getId)
                .filter(id -> id != null).collect(Collectors.toList());
        if (selfIds.isEmpty())
        {
            return;
        }
        List<FillAbilitySelfEvidence> links = abilitySelfEvidenceMapper.selectList(
                new LambdaQueryWrapper<FillAbilitySelfEvidence>()
                        .in(FillAbilitySelfEvidence::getSelfId, selfIds)
                        .orderByAsc(FillAbilitySelfEvidence::getSelfId)
                        .orderByAsc(FillAbilitySelfEvidence::getSortNo));
        Map<Long, List<Long>> bySelf = new LinkedHashMap<>();
        for (FillAbilitySelfEvidence link : links)
        {
            bySelf.computeIfAbsent(link.getSelfId(), k -> new ArrayList<>()).add(link.getFileId());
        }
        for (AbilitySelfVo vo : vos)
        {
            vo.setEvidenceFileIds(bySelf.getOrDefault(vo.getId(), new ArrayList<>()));
        }
    }

    /** 维度中文名：优先字典，字典缺行时回退常量（不要把英文码甩给用户） */
    private String dimLabel(String dimCode)
    {
        if (StringUtils.isEmpty(dimCode))
        {
            return dimCode;
        }
        String label = sztbDictMapper.selectDictLabel(SztbDictTypes.ABILITY_DIM, dimCode);
        if (StringUtils.isNotEmpty(label))
        {
            return label;
        }
        return DIM_LABELS.getOrDefault(dimCode, dimCode);
    }

    /** 审计业务码：册子编码 + 维度中文名 */
    private String abilityBizCode(String submissionCode, String dimCode)
    {
        String label = dimLabel(dimCode);
        return StringUtils.isEmpty(submissionCode) ? label : StringUtils.format("{}/{}", submissionCode, label);
    }

    /** 取整数型参数，取不到回退兜底值（阈值一律走参数表，不在代码里写死） */
    private int intParam(String key, int defaultValue)
    {
        BigDecimal value = evalParamService.getDecimal(key, BigDecimal.valueOf(defaultValue));
        return value == null ? defaultValue : value.intValue();
    }
}
