package com.ruoyi.sztb.fill.validate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import com.ruoyi.sztb.fill.domain.entity.FillChartSheet;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostCourseMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.fill.mapper.FillAbilitySelfMapper;
import com.ruoyi.sztb.fill.mapper.FillChartSheetMapper;
import com.ruoyi.sztb.fill.mapper.FillIndustryEvidenceMapper;
import com.ruoyi.sztb.fill.mapper.FillIndustryMapMapper;
import com.ruoyi.sztb.fill.mapper.FillPostCourseMapMapper;
import com.ruoyi.sztb.fill.mapper.FillPostEnterpriseMapper;
import com.ruoyi.sztb.fill.mapper.FillPostMapMapper;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.mapper.DimChainLinkMapper;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IEvalParamService;

/**
 * 填报校验引擎（模块 04）
 *
 * <p>职责有二：<b>装配上下文</b>（一次性把该册子的全部填报内容与判定依据取回来）
 * 与<b>跑规则</b>（把 Spring 容器里所有 {@link FillCheck} 实现跑一遍，按级别归入报告）。
 *
 * <p>规则从容器注入而不是手工 new：以后加一条规则只要写个 {@code @Component} 就行，
 * 不必回来改引擎。代价是规则执行顺序不确定——所有规则互不依赖、只读上下文，
 * 因此顺序无关，报告里按 blocks / warns 分组展示即可。
 *
 * <p><b>装配思路</b>：先用一条 {@code in} 查询把所有证据行/样本行按父 ID 批量取回，
 * 再在内存里按父 ID 分组，全程只有 7 次查询且与数据量无关——
 * 若让每条规则自己查库，13 条规则会把这个数字变成几十次。
 *
 * <p>阈值一律走 {@link IEvalParamService}，字典一律走 {@link SztbDictMapper}，
 * 本类不出现任何硬编码的业务阈值。
 *
 * @author ocy
 */
@Component
public class FillCheckEngine
{
    /** 兜底阈值：参数表取不到时用，与 eval_param_def 中各参数的默认值保持一致 */
    private static final int DEFAULT_CHAIN_EVIDENCE_MIN = 3;
    private static final int DEFAULT_CHAIN_DRAGON_MIN = 1;
    private static final int DEFAULT_POST_SAMPLE_MIN = 3;
    private static final int DEFAULT_POST_SOURCE_KINDS = 2;
    private static final int DEFAULT_TIP_BELOW_STAR = 3;

    /** 起效中的链状态（dict: eval_chain_status） */
    private static final String CHAIN_STATUS_ACTIVE = "active";

    /** 表格类型：产业图（与 fill_chart_sheet.sheet_type 一致） */
    private static final String SHEET_INDUSTRY = "industry";

    /** 表格类型：岗位图 */
    private static final String SHEET_POST = "post";

    @Autowired
    private EvalSubmissionMapper submissionMapper;

    @Autowired
    private FillIndustryMapMapper industryMapMapper;

    @Autowired
    private FillIndustryEvidenceMapper evidenceMapper;

    @Autowired
    private FillPostMapMapper postMapMapper;

    @Autowired
    private FillPostEnterpriseMapper postEntMapper;

    @Autowired
    private FillPostCourseMapMapper courseMapMapper;

    @Autowired
    private FillAbilitySelfMapper abilitySelfMapper;

    /** 表格填报数据（产业图/岗位图的新存储），只用来判断「这张图是不是已经有数据了」 */
    @Autowired
    private FillChartSheetMapper chartSheetMapper;

    @Autowired
    private DimIndustryChainMapper chainMapper;

    @Autowired
    private DimChainLinkMapper chainLinkMapper;

    @Autowired
    private SztbDictMapper dictMapper;

    @Autowired
    private IEvalParamService paramService;

    /** 全部规则，由 Spring 按 {@link FillCheck} 类型注入 */
    @Autowired
    private List<FillCheck> checks;

    /**
     * 跑一次全量校验（自行装配上下文）
     *
     * @param submissionId 册子ID
     * @return 校验报告；册子不存在时返回一个c带单条 BLOCK 的报告，而不是抛异常——
     *         调用方（提交接口）拿到后统一走「blocks 非空即拒绝」的分支，少一处特殊处理
     */
    public FillCheckReport inspect(Long submissionId)
    {
        return inspect(assemble(submissionId));
    }

    /**
     * 跑一次全量校验（上下文由调用方提供）
     *
     * <p>提交时服务层已经装过一次上下文（提交本身也要读四图数据），复用可省一轮查询。
     *
     * @param ctx 已装配的上下文
     * @return 校验报告
     */
    public FillCheckReport inspect(FillCheckContext ctx)
    {
        FillCheckReport report = new FillCheckReport();
        if (ctx == null || ctx.getSubmission() == null)
        {
            report.add(new FillCheckItem(CheckCodes.INDUSTRY_CHAIN_COUNT, FillCheckLevel.BLOCK,
                    "册子不存在，无法校验", "submission"));
            return report;
        }
        if (checks == null || checks.isEmpty())
        {
            return report;
        }
        // 已用表格模式填过的图，本轮「暂不校验」——见 relax()。先取一次，避免每条规则各查一次库。
        Set<String> sheetTypes = filledSheetTypes(ctx.getSubmission().getSubmissionId());
        for (FillCheck check : checks)
        {
            List<FillCheckItem> items = check.check(ctx);
            if (items == null || items.isEmpty())
            {
                continue;
            }
            for (FillCheckItem item : items)
            {
                report.add(relax(item, sheetTypes));
            }
        }
        return report;
    }

    /**
     * 本轮让位：表格填报已落数据的图，其 BLOCK 降为 WARN
     *
     * <p><b>为什么需要这一步</b>：2026-11-01 甲方要求产业图 / 岗位图改成表格填报，
     * 数据写进 {@code fill_chart_sheet}（JSON），与老的 {@code fill_industry_map} /
     * {@code fill_post_map} 完全脱钩。但闸门的 13 条规则仍然只认老表——
     * 用户在表格里填满了，提交时照样被「产业链至少 2 条」「岗位至少 1 个」拦住，
     * 表格模式于是变成一个只能看、交不上去的死页面。
     *
     * <p><b>为什么不改规则本身</b>：规则是全项目共用的口径（B 线评分、三张清单、
     * 驾驶舱都依赖同一份判定），改一条规则等于改所有下游。放在引擎出口做后置过滤，
     * 影响面只有「提交校验」这一个入口，且可随参数一键关掉。
     *
     * <p><b>让位的边界</b>：
     * <ul>
     *   <li>只降不删——仍然作为 WARN 呈现，填报人依旧看到「企业不足 3 家」提示；</li>
     *   <li>只降两张图相关的规则：{@code industry.*}（产业图 + 证据企业）、
     *       {@code post.*} 与 {@code courseMap.*}（岗位图 + 三级映射，表格模式下课程也是格子里的一列）；</li>
     *   <li>能力表（{@code ability.*}）不动——它本轮没有改填报方式，五维自评仍是必填；</li>
     *   <li>对应表<b>没有</b>表格数据时不让位，避免「什么都不填也能提交」。</li>
     * </ul>
     *
     * <p>开关：参数 {@code fill.chartSheet.relaxIndustryPost}（{@link SztbParamKeys#FILL_CHART_SHEET_RELAX}），
     * 1=让位、0=严格，缺行按 1 处理（新功能默认可用，否则线上会因为没配参数而卡住）。
     *
     * @param item       规则产出的一条结论
     * @param sheetTypes 本册子已有数据的表格类型集合
     * @return 原条目，或降级后的新条目
     */
    private FillCheckItem relax(FillCheckItem item, Set<String> sheetTypes)
    {
        if (item == null || item.getLevel() != FillCheckLevel.BLOCK || sheetTypes.isEmpty())
        {
            return item;
        }
        String code = item.getCode();
        if (code == null)
        {
            return item;
        }
        boolean industry = code.startsWith(CheckCodes.INDUSTRY_PREFIX);
        boolean postSide = code.startsWith(CheckCodes.POST_PREFIX) || code.startsWith(CheckCodes.COURSE_MAP_PREFIX);
        boolean demote = (industry && sheetTypes.contains(SHEET_INDUSTRY))
                || (postSide && sheetTypes.contains(SHEET_POST));
        if (!demote)
        {
            return item;
        }
        String message = item.getMessage() == null ? "" : item.getMessage();
        return new FillCheckItem(code, FillCheckLevel.WARN, message + "（该图已改用表格填报，本轮暂不阻断）",
                item.getTarget());
    }

    /**
     * 取本册子已经填过数据的表格类型
     *
     * <p>只查一次、只取类型列：这里要回答的问题是「这张图有没有数据」，
     * 不需要把可能上兆的 JSON 拉进内存。
     *
     * @param submissionId 册子ID
     * @return 类型集合（industry / post）；开关关闭或没有数据时返回空集合
     */
    private Set<String> filledSheetTypes(Long submissionId)
    {
        Set<String> types = new HashSet<>();
        if (submissionId == null || intParam(SztbParamKeys.FILL_CHART_SHEET_RELAX, 1) <= 0)
        {
            return types;
        }
        List<FillChartSheet> sheets = chartSheetMapper.selectList(new LambdaQueryWrapper<FillChartSheet>()
                .select(FillChartSheet::getSheetType, FillChartSheet::getRowCount)
                .eq(FillChartSheet::getSubmissionId, submissionId));
        for (FillChartSheet sheet : sheets)
        {
            if (sheet.getSheetType() != null && sheet.getRowCount() != null && sheet.getRowCount() > 0)
            {
                types.add(sheet.getSheetType());
            }
        }
        return types;
    }

    /**
     * 装配校验上下文
     *
     * @param submissionId 册子ID
     * @return 上下文；册子不存在时 submission 为 null
     */
    public FillCheckContext assemble(Long submissionId)
    {
        FillCheckContext ctx = new FillCheckContext();
        if (submissionId == null)
        {
            return ctx;
        }

        EvalSubmission submission = submissionMapper.selectById(submissionId);
        ctx.setSubmission(submission);
        if (submission == null)
        {
            return ctx;
        }

        // ---- 产业图 + 证据企业 ----
        List<FillIndustryMap> maps = industryMapMapper.selectList(
                new LambdaQueryWrapper<FillIndustryMap>()
                        .eq(FillIndustryMap::getSubmissionId, submissionId)
                        .orderByAsc(FillIndustryMap::getSeqNo));
        ctx.setIndustryMaps(maps);
        List<Long> mapIds = maps.stream().map(FillIndustryMap::getMapId).collect(Collectors.toList());
        ctx.setEvidencesByMap(groupEvidences(evidenceMapper.selectList(
                new LambdaQueryWrapper<FillIndustryEvidence>()
                        .in(!mapIds.isEmpty(), FillIndustryEvidence::getMapId, mapIds)
                        .orderByAsc(FillIndustryEvidence::getEvidenceId))));

        // ---- 岗位图 + 样本企业 + 三级映射 ----
        List<FillPostMap> posts = postMapMapper.selectList(
                new LambdaQueryWrapper<FillPostMap>()
                        .eq(FillPostMap::getSubmissionId, submissionId)
                        .orderByAsc(FillPostMap::getPostId));
        ctx.setPosts(posts);
        List<Long> postIds = posts.stream().map(FillPostMap::getPostId).collect(Collectors.toList());
        ctx.setPostEntsByPost(groupPostEnts(postEntMapper.selectList(
                new LambdaQueryWrapper<FillPostEnterprise>()
                        .in(!postIds.isEmpty(), FillPostEnterprise::getPostId, postIds)
                        .orderByAsc(FillPostEnterprise::getSeqNo))));
        ctx.setCourseMapsByPost(groupCourseMaps(courseMapMapper.selectList(
                new LambdaQueryWrapper<FillPostCourseMap>()
                        .eq(FillPostCourseMap::getSubmissionId, submissionId)
                        .orderByAsc(FillPostCourseMap::getSeqNo))));

        // ---- 能力表五维 ----
        ctx.setAbilitySelves(abilitySelfMapper.selectList(
                new LambdaQueryWrapper<FillAbilitySelf>()
                        .eq(FillAbilitySelf::getSubmissionId, submissionId)
                        .orderByAsc(FillAbilitySelf::getId)));

        // ---- 产业链主数据：链名（报错要用中文名）+ 生效链集合 ----
        loadChainData(ctx, maps, posts);

        // ---- 阈值（全部来自参数表，取不到才回退默认值） ----
        ctx.setChainEvidenceMin(intParam(SztbParamKeys.FILL_CHAIN_EVIDENCE_MIN, DEFAULT_CHAIN_EVIDENCE_MIN));
        ctx.setChainDragonMin(intParam(SztbParamKeys.FILL_CHAIN_DRAGON_MIN, DEFAULT_CHAIN_DRAGON_MIN));
        ctx.setPostSampleMin(intParam(SztbParamKeys.FILL_POST_SAMPLE_MIN, DEFAULT_POST_SAMPLE_MIN));
        ctx.setPostSourceKinds(intParam(SztbParamKeys.FILL_POST_SOURCE_KINDS, DEFAULT_POST_SOURCE_KINDS));
        ctx.setTipBelowStar(intParam(SztbParamKeys.FILL_TIP_BELOW_STAR, DEFAULT_TIP_BELOW_STAR));

        // ---- 字典值集合（一次取回整个字典，避免规则里逐条 existsDictValue） ----
        ctx.setSchoolPositions(dictValues(SztbDictTypes.SCHOOL_POSITION));
        ctx.setTrendSources(dictValues(SztbDictTypes.TREND_SOURCE));
        ctx.setPostEduReqs(dictValues(SztbDictTypes.POST_EDU_REQ));
        ctx.setPostSources(dictValues(SztbDictTypes.POST_SOURCE));
        ctx.setAbilityDims(dictValues(SztbDictTypes.ABILITY_DIM));
        ctx.setSupportLevels(dictValues(SztbDictTypes.SUPPORT_LEVEL));
        return ctx;
    }

    /**
     * 装载产业链主数据：链名映射、生效链集合、链下的环节集合
     *
     * <p>只取本册子与岗位涉及到的链，不整表load——产业链是全校共享主数据，全量拉没有必要。
     */
    private void loadChainData(FillCheckContext ctx, List<FillIndustryMap> maps, List<FillPostMap> posts)
    {
        Set<Long> chainIds = new HashSet<>();
        for (FillIndustryMap map : maps)
        {
            if (map.getChainId() != null)
            {
                chainIds.add(map.getChainId());
            }
        }
        for (FillPostMap post : posts)
        {
            if (post.getChainId() != null)
            {
                chainIds.add(post.getChainId());
            }
        }
        if (chainIds.isEmpty())
        {
            ctx.setChainNames(Collections.emptyMap());
            ctx.setActiveChainIds(Collections.emptySet());
            ctx.setLinkIdsByChain(Collections.emptyMap());
            return;
        }

        List<DimIndustryChain> chains = chainMapper.selectList(new LambdaQueryWrapper<DimIndustryChain>()
                .in(DimIndustryChain::getChainId, chainIds));
        Map<Long, String> names = new LinkedHashMap<>();
        Set<Long> active = new HashSet<>();
        for (DimIndustryChain chain : chains)
        {
            names.put(chain.getChainId(), chain.getChainName());
            if (CHAIN_STATUS_ACTIVE.equals(chain.getChainStatus()))
            {
                active.add(chain.getChainId());
            }
        }
        ctx.setChainNames(names);
        ctx.setActiveChainIds(active);

        List<DimChainLink> links = chainLinkMapper.selectList(new LambdaQueryWrapper<DimChainLink>()
                .in(DimChainLink::getChainId, chainIds));
        Map<Long, Set<Long>> linkIdsByChain = new HashMap<>();
        for (DimChainLink link : links)
        {
            linkIdsByChain.computeIfAbsent(link.getChainId(), k -> new HashSet<>()).add(link.getLinkId());
        }
        ctx.setLinkIdsByChain(linkIdsByChain);
    }

    /** 证据行按 mapId 分组 */
    private Map<Long, List<FillIndustryEvidence>> groupEvidences(List<FillIndustryEvidence> rows)
    {
        Map<Long, List<FillIndustryEvidence>> grouped = new LinkedHashMap<>();
        if (rows == null)
        {
            return grouped;
        }
        for (FillIndustryEvidence row : rows)
        {
            grouped.computeIfAbsent(row.getMapId(), k -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    /** 样本企业按 postId 分组 */
    private Map<Long, List<FillPostEnterprise>> groupPostEnts(List<FillPostEnterprise> rows)
    {
        Map<Long, List<FillPostEnterprise>> grouped = new LinkedHashMap<>();
        if (rows == null)
        {
            return grouped;
        }
        for (FillPostEnterprise row : rows)
        {
            grouped.computeIfAbsent(row.getPostId(), k -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    /** 三级映射按 postId 分组 */
    private Map<Long, List<FillPostCourseMap>> groupCourseMaps(List<FillPostCourseMap> rows)
    {
        Map<Long, List<FillPostCourseMap>> grouped = new LinkedHashMap<>();
        if (rows == null)
        {
            return grouped;
        }
        for (FillPostCourseMap row : rows)
        {
            grouped.computeIfAbsent(row.getPostId(), k -> new ArrayList<>()).add(row);
        }
        return grouped;
    }

    /** 取整数参数，取不到回退默认值 */
    private int intParam(String key, int defaultValue)
    {
        BigDecimal value = paramService.getDecimal(key, BigDecimal.valueOf(defaultValue));
        return value == null ? defaultValue : value.intValue();
    }

    /** 取字典的全部启用值，取不到返回空集合（让规则判非法而不是抛 NPE） */
    private Set<String> dictValues(String dictType)
    {
        List<String> values = dictMapper.selectDictValues(dictType);
        return values == null ? Collections.emptySet() : new HashSet<>(values);
    }

    /**
     * 供服务层复用的分组工具：把集合按 key 分组
     *
     * <p>对外暴露一个泛型分组方法，避免服务层（回填派生列时）再写一遍同样的循环。
     *
     * @param source 源集合
     * @param keyFn 取键函数
     * @param <T> 元素类型
     * @param <K> 键类型
     * @return 分组结果，源为 null 时返回空 Map
     */
    public static <T, K> Map<K, List<T>> groupBy(Collection<T> source, java.util.function.Function<T, K> keyFn)
    {
        Map<K, List<T>> grouped = new LinkedHashMap<>();
        if (source == null)
        {
            return grouped;
        }
        for (T item : source)
        {
            grouped.computeIfAbsent(keyFn.apply(item), k -> new ArrayList<>()).add(item);
        }
        return grouped;
    }
}
