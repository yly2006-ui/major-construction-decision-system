package com.ruoyi.sztb.snapshot.service.impl;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import com.ruoyi.sztb.fill.domain.vo.AbilitySelfVo;
import com.ruoyi.sztb.fill.service.IAbilitySelfService;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;
import com.ruoyi.sztb.imp.service.IImpRowDataService;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSubmission;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.vo.EvalSnapshotVo;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegritySummaryVo;
import com.ruoyi.sztb.snapshot.domain.vo.SnapshotIntegrityVo;
import com.ruoyi.sztb.snapshot.mapper.EvalRuleScoreMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.snapshot.service.IEvalSnapshotService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.domain.vo.ChartSheetBlockVo;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IBizFileService;
import com.ruoyi.sztb.support.service.IChartSheetReadService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 年度数据快照服务实现（模块 06）
 *
 * 冻结时把「册子基础信息 + 四图（产业/岗位表格原文 + 招生/就业趋势序列）+ 能力表 + 佐证清单 + 五维自评档位 + 当前参数值」
 * 打包为 payload_json，对整包算 SHA-256 存证，然后回填 {@code eval_submission.snapshot_id}。
 *
 * <p><b>2026-11-02 起载荷版本为 {@code snapshot/v3}</b>：v2 只封了产业图/岗位图两张，
 * 招生图（P07）、就业图（P08）是「导入台账 + 指标定义」实时算出的视图，没有实体表可搬，
 * 于是漏在 payload 之外——而 {@code imp_row_data} 可被重导入覆盖，定格后数字会变，
 * 快照里却没有任何可对照的原始数值。v3 补上 {@code charts.enroll / charts.employ}
 * （{@link ImpTrendVo} 原文，含指标口径、观察窗口、红线阈值与历年点值），
 * 并在 {@code abilitySelf} 段封存能力表整行，使「评审看定格」能整包兑现。
 *
 * <p><b>版本边界</b>：v1（无 {@code schemaVersion}）只有册子+自评+参数；
 * v2 增加 {@code chartSheets / chartSheetFiles / evidenceFiles}；
 * v3 再增加 {@code charts / abilitySelf}。老快照一律按原版本对待，
 * <b>绝不重算历史 hash</b>，也绝不回填——回填等于伪造历史。
 *
 * <p><b>旧形态册子的取舍</b>：用老卡片填报（{@code fill_industry_map / fill_post_map}）的册子，
 * 其产业/岗位图是聚合结果而非实体行，本段<b>不封</b>；专家材料接口对这类册子
 * 会显式标 {@code sections.charts = live}，不做静默降级。
 *
 * <b>快照不冻专家评分（2026-11-01 定稿，对齐设计稿）</b>：schema-v1.2.sql 对
 * {@code eval_snapshot.payload_json} 的定义是「册子+产业图+岗位图+招生图+就业图+能力表+佐证清单」，
 * 不含专家评分。根本原因是时序——正常流程为「定格期定格 → 评审期专家打分」，
 * 冻结那一刻评分必然还不存在，硬把评分封进来只会封到空数组。
 * 专家均分由 {@code generateVerdict} 一律查实时终评表（{@code selectFinalScores}），
 * 该表只取「已提交 + is_final_flag=1」，COI 锁定/重派会把旧任务置 0 从而正确退出汇总。
 *
 * <b>为什么封"原料"不封"成品"</b>：专家均分、规则分都是冻结后的下游计算结果
 * （generateVerdict / calcRuleScore），冻结那一刻成品还不存在，只能封原料。
 *
 * <p><b>核对方式</b>：专家材料接口读取 {@code chartSheets} 仅用于展示，<b>不做复算</b>；
 * {@code rule_level} 由 {@code selfAssessments} + 定格权重算出，核对为<b>人工比对</b>
 * （打开 payload 与结果表对数字），无自动入口。
 *
 * <p>五维自评（fill_ability_self）是规则分的唯一原料（2026-09-26 会议口径），
 * 此前未进 payload 是证据链缺口，2026-10-01 补齐。
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalSnapshotServiceImpl implements IEvalSnapshotService
{

    /** 册子状态：草稿（草稿不能冻结） */
    private static final String SUBMISSION_DRAFT = "draft";

    /**
     * 册子状态：已锁定 —— 即「学院初审通过」，是生成快照的前置条件。
     *
     * <p>时序：专业提交锁 → <b>院长初审通过</b> → 教务点确定生成年度快照。
     * 取值来自字典 {@code eval_submission_status}（draft 草稿 / submitted 已提交 /
     * college_audit 学院审核中 / rejected 已驳回 / locked 已锁定 / snapshot 已快照），
     * 其中只有 locked 代表「已过学院初审」。
     *
     * <p>⚠️ 该状态机属 A 线（模块 03/04），设计稿不在本仓库，
     * 本值按字典标签推断得出，**待与 A 线对齐**；若实际值不同，只需改本常量。
     */
    private static final String SUBMISSION_LOCKED = "locked";

    /** 冻结快照时一并留存的参数键：7 项评分权重 + 3 项类别分界线。
     * <p>这 10 项直接决定规则分与类别结论，必须与册子内容同批定格，事后调参数不影响已冻结的评审判定。 */
    private static final String[] SNAPSHOT_PARAM_KEYS = {
            SztbParamKeys.WEIGHT_RULE_SCORE, SztbParamKeys.WEIGHT_EXPERT_SCORE,
            SztbParamKeys.WEIGHT_FACULTY_DIM, SztbParamKeys.WEIGHT_COURSE_DIM,
            SztbParamKeys.WEIGHT_TRAINING_DIM, SztbParamKeys.WEIGHT_ENTERPRISE_DIM,
            SztbParamKeys.WEIGHT_COST_DIM,
            "categoryThreshold.focusIn", "categoryThreshold.upgradeIn",
            "categoryThreshold.incubatingIn" };

    /** 载荷结构版本：v3 = v2 + 招生/就业趋势序列 + 能力表整行（2026-11-02） */
    private static final String PAYLOAD_SCHEMA_VERSION = "snapshot/v3";

    /**
     * 批量校验的行数上限
     *
     * <p>单条载荷几十 KB，全量扫描会把整张表的内容一次性读进 JVM。超过上限时要求按批次校验，
     * 而不是靠分页偷偷截断——截断过的校验结果比不校验更危险（会给人"全绿"的错觉）。
     */
    private static final int MAX_VERIFY_ROWS = 2000;

    /** 页面编码：招生图（dim_indicator.page_code） */
    private static final String PAGE_ENROLL = "P07";

    /** 页面编码：就业图 */
    private static final String PAGE_EMPLOY = "P08";

    /**
     * payload 必须齐全的段落
     *
     * <p>存在的意义不是"取数"，而是**让漏段落变成失败而不是静默**：
     * 这份清单此前只写在 schema-v1.2 的注释里，注释不会报错，
     * 于是 v1 漏了四图、v2 漏了招生就业，两次都是"没人发现"。
     */
    private static final String[] REQUIRED_PAYLOAD_SECTIONS = {
            "submission", "schemaVersion", "chartSheets", "charts", "abilitySelf", "evidenceFiles",
            "selfAssessments", "params" };

    @Autowired
    private EvalSnapshotMapper snapshotMapper;

    @Autowired
    private EvalSubmissionMapper submissionMapper;

    @Autowired
    private EvalRuleScoreMapper ruleScoreMapper;

    @Autowired
    private EvalVerdictMapper verdictMapper;

    /** 批次只读 Mapper（冻结时读本批次的 snapshotDate 推导版本号） */
    @Autowired
    private com.ruoyi.sztb.batch.mapper.EvalBatchMapper batchMapper;

    /** 能力表五维自评只读 Mapper（规则分的唯一原料，跨线只读：B 线对 A 线表只 SELECT 不写） */
    @Autowired
    private com.ruoyi.sztb.output.mapper.FillAbilitySelfMapper fillAbilitySelfMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IBizAuditService bizAuditService;

    /** 表格填报只读读取（2026-11-01 新填报模式；B 线只读 A 线 fill_chart_sheet） */
    @Autowired
    private IChartSheetReadService chartSheetReadService;

    /** 佐证附件台账（冻结时把当时的佐证清单一并封存） */
    @Autowired
    private IBizFileService bizFileService;

    /** 导入指标趋势（招生 P07 / 就业 P08 的取数口径，与四图渲染同一入口） */
    @Autowired
    private IImpRowDataService impRowDataService;

    /** 能力表自评（冻结时封整行，评审端整包读才有内容可渲染） */
    @Autowired
    private IAbilitySelfService abilitySelfService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EvalSnapshot freeze(Long submissionId)
    {
        if (submissionId == null)
        {
            throw new ServiceException("提报册ID不能为空");
        }
        EvalSubmission submission = submissionMapper.selectById(submissionId);
        if (submission == null)
        {
            throw new ServiceException("提报册不存在，无法冻结");
        }
        if (SUBMISSION_DRAFT.equals(submission.getStatus()))
        {
            throw new ServiceException("册子尚未提交，不能冻结快照");
        }
        // 只有学院初审通过的册子才能定格：快照一旦生成即被专家评分引用，不能中途再变。
        // draft / submitted / college_audit / rejected 都属「尚未通过学院初审」，一律拒绝。
        if (!SUBMISSION_LOCKED.equals(submission.getStatus()))
        {
            throw new ServiceException(StringUtils.format(
                    "册子当前状态为「{}」，需通过学院初审（locked）后才能生成快照", submission.getStatus()));
        }

        // 版本号 = v + 快照定格日（yyyyMMdd），如 v20261130。
        // ★ 取值优先级：本批次的 snapshotDate（批次上自选的定格日，选了就以批次为准）
        //   → 全局参数 snapshot.date（惯例 11-30，只有「月-日」，年份取当前年）。
        //   旧实现只读全局参数、从不看批次字段，导致批次上选了 2026-10-07/10-10/10-30
        //   定格出的版本号仍是 v20261130（2026-10-08 office01 只读核查实测，
        //   批次 11/7/4 三条全部复现）——教务处「选了时间应该跟着走」的诉求即指此处。
        String snapshotVersion;
        {
            EvalBatch freezeBatch = batchMapper.selectById(submission.getBatchId());
            if (freezeBatch != null && freezeBatch.getSnapshotDate() != null)
            {
                snapshotVersion = "v" + com.ruoyi.common.utils.DateUtils.parseDateToStr("yyyyMMdd", freezeBatch.getSnapshotDate());
            }
            else
            {
                // ⚠️ 参数值只有「月-日」不含年份，漏拼年份会生成 v1130，导致唯一键拦不住重复冻结
                String snapshotDate = evalParamService.getValue(SztbParamKeys.SNAPSHOT_DATE);
                if (StringUtils.isEmpty(snapshotDate))
                {
                    snapshotDate = "11-30";
                }
                snapshotVersion = "v" + com.ruoyi.common.utils.DateUtils.parseDateToStr("yyyy", DateUtils.getNowDate())
                        + snapshotDate.replace("-", "");
            }
        }
        if (snapshotMapper.countByVersion(submission.getBatchId(), submission.getMajorId(), snapshotVersion) > 0)
        {
            throw new ServiceException(StringUtils.format("该册子在本快照日（{}）已冻结，同一版本不可重复冻结",
                    snapshotVersion));
        }

        // 收集冻结载荷：册子基础信息 + 评分摘要 + 当时的关键参数值
        Map<String, Object> payload = new LinkedHashMap<>();
        Map<String, Object> subInfo = new LinkedHashMap<>();
        subInfo.put("submissionId", submission.getSubmissionId());
        subInfo.put("submissionCode", submission.getSubmissionCode());
        subInfo.put("batchId", submission.getBatchId());
        subInfo.put("yearId", submission.getYearId());
        subInfo.put("majorId", submission.getMajorId());
        subInfo.put("contentVersion", submission.getContentVersion());
        payload.put("submission", subInfo);
        payload.put("schemaVersion", PAYLOAD_SCHEMA_VERSION);

        // ---- 四图表格填报内容（2026-11-01 甲方新填报模式） ----
        // 产业图/岗位图已改为整表 JSON（fill_chart_sheet），老表不再写入。快照必须封新表原文，
        // 否则 payload 里的「册子内容」只剩基础信息，专家评审与事后审计都无法还原当时填了什么。
        // 老快照（没有 schemaVersion / chartSheets）不在本段逻辑内，也不会被重算 hash。
        Map<String, ChartSheetBlockVo> chartSheets = chartSheetReadService.load(submissionId);
        verifySheetHashes(chartSheets);
        payload.put("chartSheets", chartSheets);
        payload.put("chartSheetFiles", chartSheetReadService.collectFileRefs(chartSheets));
        payload.put("evidenceFiles", evidenceFileMaps(submissionId));

        // ---- 招生图 / 就业图（2026-11-02 补，snapshot/v3） ----
        // 这两张图没有实体表：每次打开都由「启用中的指标定义 × 已入库导入行」实时算。
        // 不封的后果是——imp_row_data 被重导入覆盖后图会变，而快照里连当时的数都查不到，
        // 偏偏政策红线（去向落实率<60%、对口就业率<50%）判的就是这个数。
        // 封 ImpTrendVo 原文（指标编码/口径/窗口/红线阈值 + 历年点值），既留住了当时的数字，
        // 也留住了当时的口径，换一批指标定义也能复现同一张图。
        payload.put("charts", chartPayload(submission.getMajorId()));

        // 能力表整行（评审端整包读渲染要的是 dimLabel/descText/档位，不只是 dimCode+档位）
        List<AbilitySelfVo> abilitySelf = abilitySelfList(submissionId);
        if (abilitySelf.isEmpty())
        {
            log.warn("冻结快照时该册子尚无能力表自评，abilitySelf 记为空数组：submissionId={}", submissionId);
        }
        payload.put("abilitySelf", abilitySelf);

        // 评分摘要不进 payload（2026-11-01 定稿）：设计稿的定格载荷是「册子+四图+能力表+佐证+参数」，
        // 不含专家评分；且正常时序是「定格期定格 → 评审期打分」，冻结那一刻评分必然为 0 条。
        // 专家均分由 generateVerdict 一律查实时终评表 selectFinalScores（已提交 + is_final_flag=1）。

        // 五维自评档位封存：fill_ability_self 是规则分的唯一原料（2026-09-26 会议口径）。
        // 与 scoreSummaries 同理封"原料"——payload 有档位 + 定格权重，rule_level 留痕才可复算。
        // 自评为空不阻断冻结（冻结的是"当时有什么"这一事实，缺自评本身也是证据），
        // 下游 calcRuleScore 会对空自评报错兜底，这里仅告警提示证据链不完整。
        List<Map<String, Object>> selfAssessments = new ArrayList<>();
        for (Map<String, Object> row : fillAbilitySelfMapper.selectSelfLevels(submissionId))
        {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("dimCode", row.get("dimCode"));
            item.put("anchorLevel", row.get("anchorLevel"));
            item.put("scaleVersion", row.get("scaleVersion"));
            selfAssessments.add(item);
        }
        if (selfAssessments.isEmpty())
        {
            log.warn("冻结快照时该册子尚无五维自评数据，selfAssessments 记为空数组：submissionId={}", submissionId);
        }
        payload.put("selfAssessments", selfAssessments);

        Map<String, Object> params = new LinkedHashMap<>();
        for (String key : SNAPSHOT_PARAM_KEYS)
        {
            params.put(key, evalParamService.getValue(key));
        }
        payload.put("params", params);

        // 段落齐全性自检：缺一段就直接失败，不再让「少一段」悄悄进库。
        // 这条守卫是本次补 v3 时一并加的——前两版都是靠人记，漏了两年没人发现。
        verifyPayloadSections(payload, submissionId);

        String payloadJson = toJson(payload);
        String payloadHash = sha256Hex(payloadJson);

        EvalSnapshot snapshot = new EvalSnapshot();
        snapshot.setBatchId(submission.getBatchId());
        snapshot.setYearId(submission.getYearId());
        snapshot.setMajorId(submission.getMajorId());
        snapshot.setSubmissionId(submission.getSubmissionId());
        snapshot.setSnapshotVersion(snapshotVersion);
        snapshot.setContentVersion(submission.getContentVersion());
        snapshot.setFrozenAt(DateUtils.getNowDate());
        snapshot.setPayloadHash(payloadHash);
        snapshot.setPayloadJson(payloadJson);
        snapshotMapper.insert(snapshot);

        // 写后自检：把刚写进去的原文读回来，确认「被哈希的字节」与「被存储的字节」仍是同一份。
        // 这条自检不是洁癖：payload_json 曾经是 json 类型，MySQL 入库时会重排键序、压缩空白，
        // 哈希对象与存储对象在写库那一刻悄悄分家，之后无论怎么重算都对不上（线上 33 条全中）。
        // 宁可冻结失败（事务回滚、一行不留），也不产出一份从落地起就验不过的存证。
        verifyPersisted(snapshot, payloadJson, payloadHash);

        // 两阶段写入的第二次写入：回填 eval_submission.snapshot_id（B 线唯一允许写 A 线的字段）
        submissionMapper.updateSnapshotId(submissionId, snapshot.getSnapshotId());

        bizAuditService.recordChange(SztbAuditModule.VERDICT, SztbAuditAction.SNAPSHOT_FREEZE, "eval_snapshot",
                snapshot.getSnapshotId(), snapshot.getSnapshotVersion(), null, snapshot, false);
        log.info("快照已冻结：snapshotId={}, submissionId={}, version={}, hash={}", snapshot.getSnapshotId(),
                submissionId, snapshotVersion, payloadHash);
        return snapshot;
    }

    /**
     * 组装招生图 / 就业图的载荷（ImpTrendVo 原文）
     *
     * <p>取数口径刻意复用 {@code IImpRowDataService#trendSeries}——与四图渲染同一个入口。
     * 自己写 SQL 看似更"干净"，但窗口锚点（按数据最大年份而非自然年）、
     * 只取 {@code imp_batch.status='stored'} 这些口径立刻会有第二份实现，
     * 快照和界面就会出现「同一专业两个数字」。
     *
     * <p>某专业完全没有导入数据时，两张图各自是空列表——空是事实，照样封，
     * 不能因为"没数据"就跳过段落（那会让下游分不清"没导入"和"忘了封"）。
     *
     * @param majorId 专业ID
     * @return { enroll: [...], employ: [...] }
     */
    private Map<String, Object> chartPayload(Long majorId)
    {
        Map<String, Object> charts = new LinkedHashMap<>();
        charts.put("enroll", trendOf(majorId, PAGE_ENROLL));
        charts.put("employ", trendOf(majorId, PAGE_EMPLOY));
        return charts;
    }

    /**
     * 取某专业在指定页面上的趋势序列，异常不外抛
     *
     * <p>冻结的主线是"把册子当时的材料封下来"，导入侧读失败不应该让整次定格失败
     * （否则一个专业的脏数据会卡住整批定格）。读不到就封空数组，并在日志里留痕。
     *
     * @param majorId  专业ID
     * @param pageCode P07 / P08
     * @return 趋势序列；majorId 为空或读失败时返回空列表
     */
    private List<ImpTrendVo> trendOf(Long majorId, String pageCode)
    {
        if (majorId == null)
        {
            return new ArrayList<>();
        }
        try
        {
            List<ImpTrendVo> series = impRowDataService.trendSeries(majorId, pageCode, null);
            return series == null ? new ArrayList<>() : series;
        }
        catch (Exception e)
        {
            log.warn("冻结快照时读取指标趋势失败，按空数组封存：majorId={}, pageCode={}, error={}", majorId, pageCode,
                    e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 取能力表整行（供评审端整包读直接反序列化）
     *
     * @param submissionId 册子ID
     * @return 自评行；读失败或无数据时返回空列表
     */
    private List<AbilitySelfVo> abilitySelfList(Long submissionId)
    {
        try
        {
            R<List<AbilitySelfVo>> result = abilitySelfService.listBySubmission(submissionId);
            if (result == null || result.getData() == null)
            {
                return new ArrayList<>();
            }
            return result.getData();
        }
        catch (Exception e)
        {
            log.warn("冻结快照时读取能力表自评失败，按空数组封存：submissionId={}, error={}", submissionId,
                    e.getMessage());
            return new ArrayList<>();
        }
    }

    /**
     * 自检：payload 必须段落齐全
     *
     * <p>只校验"段落存在"，不校验"段落有数据"——空数据是事实（该专业没导入、没自评），
     * 缺段落才是实现错误。缺了就抛异常，让问题在定格那一刻暴露，
     * 而不是半年后审计翻 payload 才发现少了一张图。
     *
     * @param payload     待写入的载荷
     * @param submissionId 册子ID（仅用于日志与错误信息）
     */
    private void verifyPayloadSections(Map<String, Object> payload, Long submissionId)
    {
        List<String> missing = new ArrayList<>();
        for (String section : REQUIRED_PAYLOAD_SECTIONS)
        {
            if (!payload.containsKey(section))
            {
                missing.add(section);
            }
        }
        if (!missing.isEmpty())
        {
            throw new ServiceException(StringUtils.format(
                    "快照载荷缺少必要段落 {}，已拒绝冻结（submissionId={}）：宁可定不了格，也不能封一份残缺的存证",
                    String.join(",", missing), submissionId));
        }
    }

    /**
     * 校验 A 线表格保存时写下的 payload_hash 是否与原文一致
     *
     * <p>不一致只记 warning、不阻断冻结：冻结的是「当时库里的原文」这一事实，
     * 但审计要能看出「A 线记录的摘要与副本对不上」，便于追查手工改库。
     *
     * @param blocks 两张表的只读块
     */
    private void verifySheetHashes(Map<String, ChartSheetBlockVo> blocks)
    {
        if (blocks == null)
        {
            return;
        }
        for (ChartSheetBlockVo block : blocks.values())
        {
            if (block == null || !block.isPresent() || StringUtils.isEmpty(block.getPayloadJson()))
            {
                continue;
            }
            String actual = sha256Hex(block.getPayloadJson());
            if (StringUtils.isNotEmpty(block.getPayloadHash()) && !block.getPayloadHash().equals(actual))
            {
                block.addWarning("payload_hash 校验不一致：库内=" + block.getPayloadHash() + "，实算=" + actual);
                log.warn("冻结快照时表格摘要不一致：submissionId={}, sheetType={}, dbHash={}, actualHash={}",
                        block.getSubmissionId(), block.getSheetType(), block.getPayloadHash(), actual);
            }
        }
    }

    /**
     * 把冻结时刻的佐证附件清单转成可序列化的快照载荷
     *
     * <p>只取展示与核对需要的字段；不下发 file_path（磁盘路径）与 del_flag。
     * 新表格单元格里的附件不走 biz_id，已经由 chartSheetFiles 单独留痕。
     *
     * @param submissionId 册子ID
     * @return 附件元数据列表
     */
    private List<Map<String, Object>> evidenceFileMaps(Long submissionId)
    {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (BizFile file : bizFileService.selectEvidenceFilesBySubmission(submissionId))
        {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("fileId", file.getFileId());
            row.put("fileName", file.getFileName());
            row.put("fileExt", file.getFileExt());
            row.put("fileSize", file.getFileSize());
            row.put("mimeType", file.getMimeType());
            row.put("bizPrefix", file.getBizPrefix());
            row.put("bizType", file.getBizType());
            row.put("bizId", file.getBizId());
            row.put("uploaderUserId", file.getUploaderUserId());
            row.put("uploadTime", file.getUploadTime());
            rows.add(row);
        }
        return rows;
    }

    /** 查询某册子最新的快照（无则返回 null） */
    private EvalSnapshot latestSnapshot(Long submissionId)
    {
        return snapshotMapper.selectOne(Wrappers.<EvalSnapshot>lambdaQuery()
                .eq(EvalSnapshot::getSubmissionId, submissionId)
                .orderByDesc(EvalSnapshot::getSnapshotId).last("limit 1"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EvalSnapshot unfreeze(Long submissionId)
    {
        if (submissionId == null)
        {
            throw new ServiceException("提报册ID不能为空");
        }
        EvalSnapshot latest = latestSnapshot(submissionId);
        if (latest == null)
        {
            throw new ServiceException("该册子尚未冻结快照，无需解除");
        }
        // 下游守卫①：已完成审定的册子禁止解冻——审定链条（含可能的决策单）全部挂在
        // 该快照之下，解冻会让审定记录悬空。1.0 无审定撤回流程，回退只能走线下。
        Long verdictCount = verdictMapper.selectCount(Wrappers.<EvalVerdict>lambdaQuery()
                .eq(EvalVerdict::getSubmissionId, submissionId));
        if (verdictCount > 0)
        {
            throw new ServiceException("该册子已完成审定（存在审定记录），不允许解冻快照");
        }
        // 回退语义用 DELETE（快照"永不 UPDATE"指冻结数据本身不做修改；
        // 解除冻结 = 撤销整条冻结记录），同时清空册子的快照指向
        snapshotMapper.deleteById(latest.getSnapshotId());
        // 下游守卫②：规则分级联清理——解冻 = 回退到未计算状态。不级联的话，
        // 重新冻结后再算规则分会被「一册只保留一条计算留痕」幂等拦截，
        // 永远算不出新规则分（实测踩过：快照 17 的 rule_level 因此为空）。
        int removedScores = ruleScoreMapper.delete(Wrappers.<EvalRuleScore>lambdaQuery()
                .eq(EvalRuleScore::getSubmissionId, submissionId));
        submissionMapper.clearSnapshotId(submissionId);

        bizAuditService.recordChange(SztbAuditModule.VERDICT, SztbAuditAction.SNAPSHOT_UNFREEZE,
                "eval_snapshot", latest.getSnapshotId(), latest.getSnapshotVersion(), latest, null, true);
        log.warn("快照已解除冻结（高危回退）：snapshotId={}, submissionId={}, version={}, 级联清理规则分 {} 条",
                latest.getSnapshotId(), submissionId, latest.getSnapshotVersion(), removedScores);
        return latest;
    }

    @Override
    public List<EvalSnapshot> selectSnapshotList(EvalSnapshot query)
    {
        EvalSnapshot condition = query == null ? new EvalSnapshot() : query;
        return snapshotMapper.selectList(Wrappers.<EvalSnapshot>lambdaQuery()
                .eq(condition.getBatchId() != null, EvalSnapshot::getBatchId, condition.getBatchId())
                .eq(condition.getMajorId() != null, EvalSnapshot::getMajorId, condition.getMajorId())
                .eq(condition.getSubmissionId() != null, EvalSnapshot::getSubmissionId, condition.getSubmissionId())
                .eq(StringUtils.isNotEmpty(condition.getSnapshotVersion()), EvalSnapshot::getSnapshotVersion,
                        condition.getSnapshotVersion())
                .orderByDesc(EvalSnapshot::getSnapshotId));
    }

    @Override
    public EvalSnapshot selectSnapshotById(Long snapshotId)
    {
        if (snapshotId == null)
        {
            return null;
        }
        return snapshotMapper.selectById(snapshotId);
    }

    @Override
    public void fillDisplayNames(List<EvalSnapshotVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> majorIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> yearIds = new HashSet<>();
        for (EvalSnapshotVo row : rows)
        {
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
            if (row.getYearId() != null)
            {
                yearIds.add(row.getYearId());
            }
        }
        // 三次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> yearNames = orgNameService.yearNames(yearIds);
        for (EvalSnapshotVo row : rows)
        {
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setYearName(yearNames.get(row.getYearId()));
        }
    }

    @Override
    public void fillRuleLevels(List<EvalSnapshotVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> snapshotIds = new HashSet<>();
        for (EvalSnapshotVo row : rows)
        {
            if (row.getSnapshotId() != null)
            {
                snapshotIds.add(row.getSnapshotId());
            }
        }
        if (snapshotIds.isEmpty())
        {
            return;
        }
        // 一次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, BigDecimal> levelBySnapshotId = new HashMap<>();
        for (EvalRuleScore rule : ruleScoreMapper.selectLevelsBySnapshotIds(snapshotIds))
        {
            if (rule.getRuleLevel() != null)
            {
                levelBySnapshotId.put(rule.getSnapshotId(), rule.getRuleLevel());
            }
        }
        for (EvalSnapshotVo row : rows)
        {
            row.setRuleLevel(levelBySnapshotId.get(row.getSnapshotId()));
        }
    }

    @Override
    public SnapshotIntegrityVo verifyIntegrity(Long snapshotId)
    {
        if (snapshotId == null)
        {
            throw new ServiceException("快照ID不能为空");
        }
        EvalSnapshot snapshot = snapshotMapper.selectById(snapshotId);
        if (snapshot == null)
        {
            throw new ServiceException("快照不存在：" + snapshotId);
        }
        return doVerify(snapshot);
    }

    @Override
    public SnapshotIntegritySummaryVo verifyIntegrityBatch(Long batchId)
    {
        EvalSnapshot condition = new EvalSnapshot();
        condition.setBatchId(batchId);
        List<EvalSnapshot> rows = selectSnapshotList(condition);
        if (rows.size() > MAX_VERIFY_ROWS)
        {
            throw new ServiceException(StringUtils.format(
                    "本次校验涉及 %d 条快照，超过单次上限 %d 条，请按批次分别校验（传 batchId）",
                    rows.size(), MAX_VERIFY_ROWS));
        }

        SnapshotIntegritySummaryVo summary = new SnapshotIntegritySummaryVo();
        summary.setScope(batchId == null ? "全部" : "batch:" + batchId);
        List<SnapshotIntegrityVo> mismatches = new ArrayList<>();
        int match = 0;
        int mismatch = 0;
        int legacy = 0;
        int noHash = 0;
        int noPayload = 0;
        for (EvalSnapshot row : rows)
        {
            SnapshotIntegrityVo one = doVerify(row);
            if (SnapshotIntegrityVo.MATCH.equals(one.getStatus()))
            {
                match++;
            }
            else if (SnapshotIntegrityVo.MISMATCH.equals(one.getStatus()))
            {
                mismatch++;
                mismatches.add(one);
            }
            else if (SnapshotIntegrityVo.LEGACY.equals(one.getStatus()))
            {
                legacy++;
            }
            else if (SnapshotIntegrityVo.NO_HASH.equals(one.getStatus()))
            {
                noHash++;
            }
            else
            {
                noPayload++;
            }
        }
        summary.setTotal(rows.size());
        summary.setMatch(match);
        summary.setMismatch(mismatch);
        summary.setLegacy(legacy);
        summary.setNoHash(noHash);
        summary.setNoPayload(noPayload);
        summary.setMismatches(mismatches);
        log.info("快照完整性批量校验完成：scope={}, total={}, match={}, mismatch={}, legacy={}, noHash={}, noPayload={}",
                summary.getScope(), rows.size(), match, mismatch, legacy, noHash, noPayload);
        return summary;
    }

    // ==================== 内部方法 ====================

    /**
     * 序列化载荷（LinkedHashMap 固定键顺序，保证同数据同序列化结果，hash 才可比）
     *
     * @param payload 载荷
     * @return JSON 字符串
     */
    private String toJson(Map<String, Object> payload)
    {
        try
        {
            return new ObjectMapper().writeValueAsString(payload);
        }
        catch (Exception e)
        {
            throw new ServiceException("快照载荷序列化失败：" + e.getMessage());
        }
    }

    /**
     * 计算载荷的 SHA-256（与附件 file_hash 同一算法）
     *
     * @param text 文本
     * @return 十六进制小写哈希
     */
    private String sha256Hex(String text)
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes)
            {
                String item = Integer.toHexString(b & 0xFF);
                if (item.length() == 1)
                {
                    hex.append('0');
                }
                hex.append(item);
            }
            return hex.toString();
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new ServiceException("当前JDK不支持SHA-256算法：" + e.getMessage());
        }
    }

    /**
     * 冻结写后自检：读回库内原文，确认字节与内存中被哈希的那一份完全一致
     *
     * <p>校验两层：① 原文逐字符相等；② 对读回的原文重算 hash 与登记值相等。
     * 第一层抓「数据库改写」，第二层抓「hash 写错」。任一层不过都抛异常，由事务回滚兜底。
     *
     * @param snapshot     已插入的快照（snapshotId 已回填）
     * @param expectedJson 内存中用于计算 hash 的原文
     * @param expectedHash 该原文的 SHA-256
     */
    private void verifyPersisted(EvalSnapshot snapshot, String expectedJson, String expectedHash)
    {
        EvalSnapshot persisted = snapshotMapper.selectById(snapshot.getSnapshotId());
        String storedJson = persisted == null ? null : persisted.getPayloadJson();
        if (storedJson == null || !expectedJson.equals(storedJson))
        {
            throw new ServiceException(StringUtils.format(
                    "快照写入后原文被改写（内存 %d 字节 / 库内 %d 字节），已回滚并拒绝冻结。"
                            + "请确认 eval_snapshot.payload_json 列类型为 longtext"
                            + "（执行 sql/migration/2026-11-02-01-snapshot-payload-longtext.sql）；"
                            + "json 类型会在入库时重排键序、压缩空白，使 payload_hash 永久失效",
                    utf8Length(expectedJson), utf8Length(storedJson)));
        }
        String recomputed = sha256Hex(storedJson);
        if (!expectedHash.equalsIgnoreCase(recomputed))
        {
            throw new ServiceException("快照写入后 hash 无法复算，已回滚并拒绝冻结：登记值 "
                    + expectedHash + " / 读回重算 " + recomputed);
        }
    }

    /**
     * 对一条快照做完整性判定（不查库，入参即数据）
     *
     * <p>判定顺序有意为之：先排「没有内容」和「没有指纹」，再比 hash，最后才落到
     * LEGACY / MISMATCH 的分流。顺序颠倒会把空载荷误报成"被篡改"。
     *
     * @param snapshot 快照记录
     * @return 校验结果
     */
    private SnapshotIntegrityVo doVerify(EvalSnapshot snapshot)
    {
        SnapshotIntegrityVo vo = new SnapshotIntegrityVo();
        vo.setSnapshotId(snapshot.getSnapshotId());
        vo.setSnapshotVersion(snapshot.getSnapshotVersion());
        vo.setStoredHash(snapshot.getPayloadHash());

        String json = snapshot.getPayloadJson();
        if (StringUtils.isEmpty(json))
        {
            vo.setPayloadBytes(0);
            vo.setStatus(SnapshotIntegrityVo.NO_PAYLOAD);
            vo.setMessage("载荷为空：这份快照没有任何可还原的内容");
            return vo;
        }
        vo.setPayloadBytes(utf8Length(json));

        JsonNode node = null;
        try
        {
            node = new ObjectMapper().readTree(json);
        }
        catch (Exception e)
        {
            log.warn("快照载荷不是合法 JSON：snapshotId={}, error={}", snapshot.getSnapshotId(), e.getMessage());
        }
        if (node == null)
        {
            vo.setStatus(SnapshotIntegrityVo.MISMATCH);
            vo.setMessage("载荷不是合法 JSON，无法解析，存证已损坏");
            return vo;
        }

        JsonNode versionNode = node.get("schemaVersion");
        String schemaVersion = versionNode != null && versionNode.isTextual() ? versionNode.asText() : null;
        vo.setSchemaVersion(schemaVersion);

        if (StringUtils.isEmpty(snapshot.getPayloadHash()))
        {
            vo.setStatus(SnapshotIntegrityVo.NO_HASH);
            vo.setMessage("载荷存在但未登记 hash，无法比对");
            return vo;
        }

        String computed = sha256Hex(json);
        vo.setComputedHash(computed);

        if (snapshot.getPayloadHash().equalsIgnoreCase(computed))
        {
            vo.setStatus(SnapshotIntegrityVo.MATCH);
            vo.setMessage("原文重算与登记值一致，存证未被改动");
            return vo;
        }
        if (schemaVersion == null)
        {
            // 「早期格式」的免罪符不能随便发：v1 至少也有 submission 段。
            // 连 submission 都没有，说明这条记录不是 freeze() 产出的（手工插库、导数据），
            // 那就不该按"历史格式"放过，直接判不一致，让审计看见。
            if (node.get("submission") == null)
            {
                vo.setStatus(SnapshotIntegrityVo.MISMATCH);
                vo.setMessage("载荷缺少 submission 段，不是冻结流程产出的存证，请核查该记录来源");
                return vo;
            }
            vo.setStatus(SnapshotIntegrityVo.LEGACY);
            vo.setMessage("早期格式（无 schemaVersion）：payload_json 当时为 json 类型，字节在入库时已被数据库重排，"
                    + "无法判定真伪，也不回填 hash；如需可信存证请重新冻结生成新版快照");
            return vo;
        }
        vo.setStatus(SnapshotIntegrityVo.MISMATCH);
        vo.setMessage("原文重算与登记值不一致，存证可能已被改动，请核查");
        return vo;
    }

    /**
     * 字符串的 UTF-8 字节数（用于区分"内容不同"与"编码丢字"）
     *
     * @param text 文本，可为 null
     * @return 字节数；null 记 0
     */
    private int utf8Length(String text)
    {
        return text == null ? 0 : text.getBytes(StandardCharsets.UTF_8).length;
    }
}
