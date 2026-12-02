package com.ruoyi.sztb.fill.service.impl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryEvidence;
import com.ruoyi.sztb.fill.domain.entity.FillIndustryMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostCourseMap;
import com.ruoyi.sztb.fill.domain.entity.FillPostEnterprise;
import com.ruoyi.sztb.fill.domain.entity.FillPostMap;
import com.ruoyi.sztb.fill.domain.vo.ChartRowVo;
import com.ruoyi.sztb.fill.domain.vo.ChartStageVo;
import com.ruoyi.sztb.fill.domain.vo.ChartVo;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.fill.service.IChartService;
import com.ruoyi.sztb.fill.validate.FillCheckContext;
import com.ruoyi.sztb.fill.validate.FillCheckEngine;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;
import com.ruoyi.sztb.imp.service.IImpRowDataService;
import com.ruoyi.sztb.org.domain.entity.DimCapabilityPoint;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.entity.DimSampleEnterprise;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.mapper.DimCapabilityPointMapper;
import com.ruoyi.sztb.org.mapper.DimChainLinkMapper;
import com.ruoyi.sztb.org.mapper.DimSampleEnterpriseMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;

/**·
 * 四图渲染服务实现
 *
 * <p><b>不新写跨表 join SQL</b>：产业图/岗位图所需的数据，{@link FillCheckEngine#assemble}
 * 已经按册子一次性取回并分好组（6 张 fill_* 表 + 链路主数据），
 * {@code pack()} 与 {@code openDetail()} 都走它。本类只在装配结果上**换一种分组方式**：
 * <ul>
 *   <li>产业图按**环节**分行（一个 link 一行）；</li>
 *   <li>岗位图按**链段**分行（同 stage_level 的环节合成一行）。</li>
 * </ul>
 * 两图同源，所以数字天然自洽，不会出现"产业图说有 3 个岗位、岗位图说有 4 个"。
 *
 * <p><b>列表都是并集，不是点对点对应</b>：图上「典型企业」格里的多家企业与
 * 「核心岗位」格里的多个岗位之间没有对应关系，环节级课程也是该环节下所有岗位的课程并集。
 * 这不是少了关联表，是渲染口径本来就如此（参见库表影响评估 §3）。
 *
 * @author ocy
 */
@Service
public class ChartServiceImpl implements IChartService {

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 招生图所在页面 */
    private static final String PAGE_ENROLL = "P07";

    /** 就业图所在页面 */
    private static final String PAGE_EMPLOY = "P08";

    /** 能力点类型：知识 */
    private static final String CAP_TYPE_KNOWLEDGE = "knowledge";

    /** 能力点类型：技能 */
    private static final String CAP_TYPE_SKILL = "skill";

    /** 能力点类型：素养 */
    private static final String CAP_TYPE_LITERACY = "literacy";

    /** 链段：上游 */
    private static final String STAGE_UP = "up";

    /** 链段：中游 */
    private static final String STAGE_MID = "mid";

    /** 链段：下游 */
    private static final String STAGE_DOWN = "down";

    /** 链段的渲染顺序；null 放最后，表示"尚未配置分段" */
    private static final List<String> STAGE_ORDER = Arrays.asList(STAGE_UP, STAGE_MID, STAGE_DOWN, null);

    /** 允许的图类型 */
    private static final Set<String> ALL_TYPES = new HashSet<>(
            Arrays.asList(TYPE_INDUSTRY, TYPE_POST, TYPE_ENROLL, TYPE_EMPLOY));

    @Autowired
    private EvalSubmissionMapper submissionMapper;

    @Autowired
    private FillPermissionSupport permissionSupport;

    @Autowired
    private FillCheckEngine checkEngine;

    @Autowired
    private DimChainLinkMapper chainLinkMapper;

    @Autowired
    private DimSampleEnterpriseMapper sampleEnterpriseMapper;

    @Autowired
    private DimCapabilityPointMapper capabilityPointMapper;

    @Autowired
    private OrgMajorMapper majorMapper;

    @Autowired
    private IImpRowDataService impRowDataService;

    @Override
    public R<ChartVo> render(Long submissionId, String type) {
        if (submissionId == null)return R.fail("渲染失败，册子ID不能为空");

        EvalSubmission submission = submissionMapper.selectById(submissionId);
        if (submission == null)return R.fail("渲染失败，没有此册子");

        // 行级守卫：与 /detail、/check、/package 同一条。
        // 图里有岗位样本企业、课程、能力点，属册子正文；少这一道，换个 submissionId
        // 就能把别专业的图拉走。/package 当初就是漏了它（见 SubmissionController 的订正注释）。
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)return R.fail(denied);

        Set<String> wanted = resolveTypes(type);
        if (wanted == null)return R.fail("渲染失败，type 取值非法，仅允许 industry / post / enroll / employ");

        ChartVo vo = new ChartVo();
        vo.setSubmissionId(submissionId);
        vo.setMajorId(submission.getMajorId());
        OrgMajor major = submission.getMajorId() == null ? null : majorMapper.selectById(submission.getMajorId());
        vo.setMajorName(major == null ? null : major.getMajorName());

        // ---- 产业图 / 岗位图：来自本册子的填报内容 ----
        if (wanted.contains(TYPE_INDUSTRY) || wanted.contains(TYPE_POST)) {
            FillCheckContext ctx = checkEngine.assemble(submissionId);
            buildIndustryAndPost(ctx, vo, wanted);
        }

        // ---- 招生图 / 就业图：来自导入的指标数据，挂在专业上而非册子上 ----
        if (wanted.contains(TYPE_ENROLL)) {
            List<ImpTrendVo> enroll = impRowDataService.trendSeries(submission.getMajorId(), PAGE_ENROLL, null);
            vo.setEnroll(enroll);
            if (allPointsEmpty(enroll)) {
                vo.getTips().add("该专业尚未导入招生数据，教务处导入后本图才有数据");
            }
        }
        if (wanted.contains(TYPE_EMPLOY)) {
            List<ImpTrendVo> employ = impRowDataService.trendSeries(submission.getMajorId(), PAGE_EMPLOY, null);
            vo.setEmploy(employ);
            if (allPointsEmpty(employ)) {
                vo.getTips().add("该专业尚未导入就业数据，教务处导入后本图才有数据");
            }
        }
        return R.ok(vo);
    }

    // ==================================================================
    // 产业图 / 岗位图
    // ==================================================================

    /**
     * 在装配结果上按环节建行，再按需分组
     *
     * @param ctx   册子装配上下文
     * @param vo    输出载体
     * @param wanted 本次请求要的图类型
     */
    private void buildIndustryAndPost(FillCheckContext ctx, ChartVo vo, Set<String> wanted) {
        List<FillIndustryMap> maps = ctx.getIndustryMaps() == null
                ? Collections.emptyList() : ctx.getIndustryMaps();
        List<FillPostMap> posts = ctx.getPosts() == null
                ? Collections.emptyList() : ctx.getPosts();

        // 本册子涉及到的链
        Set<Long> chainIds = new LinkedHashSet<>();
        for (FillIndustryMap map : maps) {
            if (map.getChainId() != null)chainIds.add(map.getChainId());
        }
        for (FillPostMap post : posts) {
            if (post.getChainId() != null)chainIds.add(post.getChainId());
        }
        if (chainIds.isEmpty()) {
            if (wanted.contains(TYPE_INDUSTRY))vo.setIndustry(new ArrayList<>());
            if (wanted.contains(TYPE_POST))vo.setPost(new ArrayList<>());
            vo.getTips().add("本册子尚未挂接产业链，产业图与岗位图无内容");
            return;
        }

        // 环节主数据：环节名与分段都在这儿。只取用到的链，不整表 load。
        List<DimChainLink> links = chainLinkMapper.selectList(new LambdaQueryWrapper<DimChainLink>()
                .in(DimChainLink::getChainId, chainIds)
                .eq(DimChainLink::getDelFlag, DEL_FLAG_NORMAL));
        Map<Long, DimChainLink> linkById = links.stream()
                .collect(Collectors.toMap(DimChainLink::getLinkId, l -> l, (a, b) -> a, LinkedHashMap::new));

        // 本册子**实际用到**的环节 = 产业图挂的 ∪ 岗位挂的。
        // 不按整条链的环节全列 —— 专业只切入了 2 个环节，图上不该出现另外 3 个空白格。
        Set<Long> usedLinkIds = new LinkedHashSet<>();
        for (FillIndustryMap map : maps) {
            if (map.getLinkId() != null)usedLinkIds.add(map.getLinkId());
        }
        for (FillPostMap post : posts) {
            if (post.getLinkId() != null)usedLinkIds.add(post.getLinkId());
        }

        Map<Long, String> entNames = loadEnterpriseNames(ctx);
        Map<Long, DimCapabilityPoint> caps = loadCapabilities(ctx);

        List<ChartRowVo> rows = new ArrayList<>();
        for (Long linkId : usedLinkIds) {
            DimChainLink link = linkById.get(linkId);
            // 环节已被教务处删除：跳过。历史册子的图上会少这一行，
            // 这是可接受的 —— 记录仍在 fill_* 表里，填报原文随时可查。
            if (link == null)continue;

            ChartRowVo row = new ChartRowVo();
            row.setChainId(link.getChainId());
            row.setChainName(ctx.getChainNames() == null ? null : ctx.getChainNames().get(link.getChainId()));
            row.setLinkId(link.getLinkId());
            row.setLinkName(link.getLinkName());
            row.setLinkOrder(link.getLinkOrder());
            row.setStageLevel(normalizeStage(link.getStageLevel()));
            fillCells(row.getEnterprises(), row.getPosts(), row.getTasks(),
                    row.getKnowledgeModules(), row.getSkillModules(), row.getLiteracyModules(), row.getCourses(),
                    link, maps, posts,
                    ctx.getEvidencesByMap(), ctx.getPostEntsByPost(), ctx.getCourseMapsByPost(),
                    entNames, caps);
            rows.add(row);
        }

        // 稳定排序：先链、再环节序号，最后 ID 兜底（link_order 并列时顺序才不会抖）
        rows.sort((a, b) -> {
            int c = Long.compare(nz(a.getChainId()), nz(b.getChainId()));
            if (c != 0)return c;
            c = Integer.compare(nz(a.getLinkOrder()), nz(b.getLinkOrder()));
            if (c != 0)return c;
            return Long.compare(nz(a.getLinkId()), nz(b.getLinkId()));
        });

        // hasUnstagedLinks：stage_level 为空的环节在岗位图里被并进「未配置分段」一行，
        // 图上不显眼，按 ChartVo 字段注释的承诺显式回填标志，前端据此提示去补分段。
        // 只在岗位图本次要渲染时置值，与前端按返回链段行自行推导的口径等价。
        if (wanted.contains(TYPE_POST)) {
            for (ChartRowVo row : rows) {
                if (row.getStageLevel() == null) {
                    vo.setHasUnstagedLinks(true);
                    break;
                }
            }
        }

        if (wanted.contains(TYPE_INDUSTRY))vo.setIndustry(rows);
        if (wanted.contains(TYPE_POST))vo.setPost(groupStages(rows, chainIds, ctx));
    }

    /**
     * 把一个环节下要渲染的各格数据填进对应的列表
     *
     * <p>全部为**并集 + 去重 + 保持来源顺序**，同一份册子重复请求结果一致。
     */
    private void fillCells(List<String> enterprises, List<String> postNames, List<String> tasks,
            List<String> knowledge, List<String> skills, List<String> literacies, List<String> courses,
            DimChainLink link, List<FillIndustryMap> maps, List<FillPostMap> posts,
            Map<Long, List<FillIndustryEvidence>> evidencesByMap,
            Map<Long, List<FillPostEnterprise>> postEntsByPost,
            Map<Long, List<FillPostCourseMap>> courseMapsByPost,
            Map<Long, String> entNames, Map<Long, DimCapabilityPoint> caps)
    {
        // ---- 本环节的岗位 ----
        List<FillPostMap> linkPosts = new ArrayList<>();
        for (FillPostMap post : posts) {
            if (link.getChainId().equals(post.getChainId()) && link.getLinkId().equals(post.getLinkId())) {
                linkPosts.add(post);
            }
        }

        // ---- 典型企业 = 产业证据企业 ∪ 岗位样本企业 ----
        Set<Long> entIds = new LinkedHashSet<>();
        for (FillIndustryMap map : maps) {
            if (!link.getChainId().equals(map.getChainId()) || !link.getLinkId().equals(map.getLinkId()))continue;
            for (FillIndustryEvidence ev : nvl(evidencesByMap.get(map.getMapId()))) {
                if (ev.getEntId() != null)entIds.add(ev.getEntId());
            }
        }
        for (FillPostMap post : linkPosts) {
            for (FillPostEnterprise pe : nvl(postEntsByPost.get(post.getPostId()))) {
                if (pe.getEntId() != null)entIds.add(pe.getEntId());
            }
        }
        for (Long entId : entIds) {
            String name = entNames.get(entId);
            if (StringUtils.isNotEmpty(name))enterprises.add(name);
        }

        // ---- 岗位、典型工作任务 ----
        LinkedHashSet<String> postSet = new LinkedHashSet<>();
        LinkedHashSet<String> taskSet = new LinkedHashSet<>();
        for (FillPostMap post : linkPosts) {
            if (StringUtils.isNotEmpty(post.getPostName()))postSet.add(post.getPostName());
            taskSet.addAll(splitTasks(post.getPostTaskDesc()));
        }
        postNames.addAll(postSet);
        tasks.addAll(taskSet);

        // ---- 知识 / 技能 / 素养模块、核心课程 ----
        LinkedHashSet<String> knowledgeSet = new LinkedHashSet<>();
        LinkedHashSet<String> skillSet = new LinkedHashSet<>();
        LinkedHashSet<String> literacySet = new LinkedHashSet<>();
        LinkedHashSet<String> courseSet = new LinkedHashSet<>();
        for (FillPostMap post : linkPosts) {
            for (FillPostCourseMap cm : nvl(courseMapsByPost.get(post.getPostId()))) {
                DimCapabilityPoint cap = cm.getCapId() == null ? null : caps.get(cm.getCapId());
                String capName = StringUtils.isNotEmpty(cm.getCapNameSnap())
                        ? cm.getCapNameSnap()
                        : (cap == null ? null : cap.getCapName());
                if (StringUtils.isNotEmpty(capName)) {
                    String capType = cap == null ? null : cap.getCapType();
                    if (CAP_TYPE_KNOWLEDGE.equals(capType)) {
                        knowledgeSet.add(capName);
                    } else if (CAP_TYPE_SKILL.equals(capType)) {
                        skillSet.add(capName);
                    } else if (CAP_TYPE_LITERACY.equals(capType)) {
                        literacySet.add(capName);
                    }
                    // capType 为空（能力点主数据被物理删除）时该名称不进任何模块：
                    // 宁可少一格，也不要猜它属于知识还是技能。快照名仍在 fill_post_course_map 里可溯源。
                }
                // course_id = 0 是「暂无课程」的约定值（见 FillPostCourseMap），不是课程
                if (cm.getCourseId() != null && cm.getCourseId() != 0L
                        && StringUtils.isNotEmpty(cm.getCourseNameSnap())) {
                    courseSet.add(cm.getCourseNameSnap());
                }
            }
        }
        knowledge.addAll(knowledgeSet);
        skills.addAll(skillSet);
        literacies.addAll(literacySet);
        courses.addAll(courseSet);
    }

    /**
     * 把环节行按 链 → 链段 合成岗位图的行
     *
     * <p>链段顺序固定为 上游 → 中游 → 下游 → 未配置，不按环节出现顺序 ——
     * 否则同一条链在不同册子上会画出不同的行序。
     *
     * @param rows     产业图行（已排序）
     * @param chainIds 本册子涉及的链（保持出现顺序）
     * @param ctx      装配上下文（取链名）
     * @return 岗位图行
     */
    private List<ChartStageVo> groupStages(List<ChartRowVo> rows, Set<Long> chainIds, FillCheckContext ctx) {
        List<ChartStageVo> result = new ArrayList<>();
        for (Long chainId : chainIds) {
            for (String stage : STAGE_ORDER) {
                List<ChartRowVo> group = new ArrayList<>();
                for (ChartRowVo row : rows) {
                    if (chainId.equals(row.getChainId()) && eq(stage, row.getStageLevel()))group.add(row);
                }
                if (group.isEmpty())continue;

                ChartStageVo stageVo = new ChartStageVo();
                stageVo.setChainId(chainId);
                stageVo.setChainName(ctx.getChainNames() == null ? null : ctx.getChainNames().get(chainId));
                stageVo.setStageLevel(stage);
                stageVo.setStageLabel(stageLabel(stage));
                for (ChartRowVo row : group) {
                    if (StringUtils.isNotEmpty(row.getLinkName()))stageVo.getLinkNames().add(row.getLinkName());
                    merge(stageVo.getEnterprises(), row.getEnterprises());
                    merge(stageVo.getPosts(), row.getPosts());
                    merge(stageVo.getTasks(), row.getTasks());
                    merge(stageVo.getKnowledgeModules(), row.getKnowledgeModules());
                    merge(stageVo.getSkillModules(), row.getSkillModules());
                    merge(stageVo.getLiteracyModules(), row.getLiteracyModules());
                    merge(stageVo.getCourses(), row.getCourses());
                }
                result.add(stageVo);
            }
        }
        return result;
    }

    // ==================================================================
    // 主数据装载
    // ==================================================================

    /**
     * 企业ID → 企业名
     *
     * <p>刻意**不过滤 del_flag**：往年册子里的企业后来被注销/停用了，
     * 图上也该显示它当时的名字，而不是一个空白格。企业改名则按现名显示 ——
     * 名称快照（ent_name_snap）是 2.0 的事，1.0 先接受"历史图随主数据改名而变"。
     */
    private Map<Long, String> loadEnterpriseNames(FillCheckContext ctx) {
        Set<Long> ids = new LinkedHashSet<>();
        for (List<FillIndustryEvidence> list : nvlMap(ctx.getEvidencesByMap()).values()) {
            for (FillIndustryEvidence ev : nvl(list)) {
                if (ev.getEntId() != null)ids.add(ev.getEntId());
            }
        }
        for (List<FillPostEnterprise> list : nvlMap(ctx.getPostEntsByPost()).values()) {
            for (FillPostEnterprise pe : nvl(list)) {
                if (pe.getEntId() != null)ids.add(pe.getEntId());
            }
        }
        if (ids.isEmpty())return Collections.emptyMap();

        List<DimSampleEnterprise> ents = sampleEnterpriseMapper.selectList(
                new LambdaQueryWrapper<DimSampleEnterprise>().in(DimSampleEnterprise::getEntId, ids));
        Map<Long, String> names = new LinkedHashMap<>();
        for (DimSampleEnterprise ent : ents) {
            if (StringUtils.isNotEmpty(ent.getEntName()))names.put(ent.getEntId(), ent.getEntName());
        }
        return names;
    }

    /**
     * 能力点ID → 能力点（要的是 cap_type，用来分知识/技能/素养三格）
     *
     * <p>同样**不过滤 del_flag** —— 能力点被删除不影响它当时是知识还是技能，
     * 类型是历史事实，过滤掉反而会把这一格数据判成"无法归类"。
     */
    private Map<Long, DimCapabilityPoint> loadCapabilities(FillCheckContext ctx) {
        Set<Long> ids = new LinkedHashSet<>();
        for (List<FillPostCourseMap> list : nvlMap(ctx.getCourseMapsByPost()).values()) {
            for (FillPostCourseMap cm : nvl(list)) {
                if (cm.getCapId() != null)ids.add(cm.getCapId());
            }
        }
        if (ids.isEmpty())return Collections.emptyMap();

        List<DimCapabilityPoint> caps = capabilityPointMapper.selectList(
                new LambdaQueryWrapper<DimCapabilityPoint>().in(DimCapabilityPoint::getCapId, ids));
        return caps.stream().collect(Collectors.toMap(DimCapabilityPoint::getCapId, c -> c,
                (a, b) -> a, LinkedHashMap::new));
    }

    // ==================================================================
    // 工具
    // ==================================================================

    /**
     * 解析 type 参数
     *
     * @param type 逗号分隔的类型串；空表示四张全要
     * @return 要渲染的类型集合；出现非法取值时返回 null（由调用方转成失败响应，
     *         而不是静默忽略 —— 前端把 type 拼错时应当立刻看得出来）
     */
    private Set<String> resolveTypes(String type) {
        if (StringUtils.isEmpty(type))return new LinkedHashSet<>(ALL_TYPES);
        Set<String> wanted = new LinkedHashSet<>();
        for (String part : type.split(",")) {
            String t = part.trim();
            if (t.isEmpty())continue;
            if (!ALL_TYPES.contains(t))return null;
            wanted.add(t);
        }
        return wanted.isEmpty() ? new LinkedHashSet<>(ALL_TYPES) : wanted;
    }

    /** 典型工作任务拆条：按中文/英文分号与换行拆，去空白、去重、保持录入顺序 */
    private List<String> splitTasks(String desc) {
        if (StringUtils.isEmpty(desc))return Collections.emptyList();
        LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String part : desc.split("[；;\\r\\n]+")) {
            String t = part.trim();
            if (!t.isEmpty())set.add(t);
        }
        return new ArrayList<>(set);
    }

    /** 链段取值归一：只认 up/mid/down，其余（含空串）一律按"未配置"处理 */
    private String normalizeStage(String stage) {
        if (STAGE_UP.equals(stage) || STAGE_MID.equals(stage) || STAGE_DOWN.equals(stage))return stage;
        return null;
    }

    /** 链段显示名 */
    private String stageLabel(String stage) {
        if (STAGE_UP.equals(stage))return "上游";
        if (STAGE_MID.equals(stage))return "中游";
        if (STAGE_DOWN.equals(stage))return "下游";
        return "未配置分段";
    }

    /** 把来源列表并入目标列表，去重（目标本身是 LinkedHashSet 语义时才能保持顺序） */
    private void merge(List<String> target, List<String> source) {
        if (source == null || source.isEmpty())return;
        LinkedHashSet<String> set = new LinkedHashSet<>(target);
        set.addAll(source);
        target.clear();
        target.addAll(set);
    }

    /** 四张图全部指标都没有数据点时返回 true（用于生成 tips） */
    private boolean allPointsEmpty(List<ImpTrendVo> series) {
        if (series == null || series.isEmpty())return true;
        for (ImpTrendVo one : series) {
            if (one.getPoints() != null && !one.getPoints().isEmpty())return false;
        }
        return true;
    }

    private static long nz(Long v) {
        return v == null ? 0L : v;
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static <T> List<T> nvl(List<T> list) {
        return list == null ? Collections.emptyList() : list;
    }

    private static <K, V> Map<K, V> nvlMap(Map<K, V> map) {
        return map == null ? Collections.emptyMap() : map;
    }
}
