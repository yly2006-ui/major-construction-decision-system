package com.ruoyi.sztb.snapshot.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.pagehelper.Page;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.snapshot.domain.dto.WfVerdictAuditBatchBo;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.entity.WfVerdictAudit;
import com.ruoyi.sztb.snapshot.domain.vo.EvalRuleScoreVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictOptionVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictVo;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditBatchResultVo;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditVo;
import com.ruoyi.sztb.snapshot.mapper.EvalRuleScoreMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalSnapshotMapper;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.snapshot.mapper.WfVerdictAuditMapper;
import com.ruoyi.sztb.snapshot.service.IEvalVerdictService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 规则分与审定服务实现（模块 06）
 *
 * <p><b>业务闭环</b>：{@code calcRuleScore}（五维加权算规则档 + 汇总专家均分）
 * → {@code generateVerdict}（L3 加权分对照阈值划「建议通过 / 建议整改 / 建议撤销」三类）
 * → 双闸门审定（college 学院初审 → office 教务处审定），教务处调类别须留理由。
 *
 * <p><b>未实现的能力</b>：L1 红线预扫描、L2 战略需求占位、兄弟学院交叉审核、
 * 滞回带、离群专家 z 值标注。这些能力在设计稿 v1.2 中留有对应列
 * （{@code red_line_*}、{@code l1_*} / {@code l2_*}、{@code hysteresis_note}、
 * {@code expert_outlier_json} 等），当前不写入也不读取，将来启用时再补。
 *
 * <p>权重取自参数表且不做校验、不归一化：参数配错时分数如实反映配置，不静默缩放、也不阻断流程。
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalVerdictServiceImpl implements IEvalVerdictService
{

    /** 五维维度编码（顺序固定） */
    private static final String[] DIM_CODES = { "faculty", "course", "training", "enterprise", "cost" };

    /** 五维权重参数键（与 DIM_CODES 一一对应） */
    private static final String[] DIM_WEIGHT_KEYS = {
            SztbParamKeys.WEIGHT_FACULTY_DIM, SztbParamKeys.WEIGHT_COURSE_DIM,
            SztbParamKeys.WEIGHT_TRAINING_DIM, SztbParamKeys.WEIGHT_ENTERPRISE_DIM,
            SztbParamKeys.WEIGHT_COST_DIM };

    /** 类别：重点强化 */
    private static final String CAT_FOCUS = "focus";
    /** 类别：转型升级 */
    private static final String CAT_TRANSFORM = "transform";
    /** 类别：培育观察 */
    private static final String CAT_INCUBATING = "incubating";
    /** 类别：结构调整 */
    private static final String CAT_RESTRUCTURE = "restructure";
    /** 类别：交叉融合（L3 自动分档不产出，由教务处调整给予） */
    private static final String CAT_CROSS = "cross";

    /** 五类结论中文名：判定依据是给用户看的文本，不能回显 focus / transform 这类编码 */
    private static final Map<String, String> CATEGORY_NAMES = Map.of(
            CAT_FOCUS, "重点强化", CAT_TRANSFORM, "转型升级", CAT_CROSS, "交叉融合",
            CAT_INCUBATING, "培育观察", CAT_RESTRUCTURE, "结构调整");

    /** 状态：待审 */
    private static final String STATUS_DRAFT = "draft";
    /** 状态：学院审核中 */
    private static final String STATUS_COLLEGE_AUDIT = "college_audit";
    /** 状态：教务处审定中 */
    private static final String STATUS_OFFICE_AUDIT = "office_audit";
    /** 状态：已审定 */
    private static final String STATUS_APPROVED = "approved";

    /** 闸门：学院初审 */
    private static final String GATE_COLLEGE = "college";
    /** 闸门：教务处审定 */
    private static final String GATE_OFFICE = "office";

    /** 评分状态：已提交（eval_score.score_status，专家均分只取已提交的评分） */
    private static final String SCORE_STATUS_SUBMITTED = "submitted";

    /** 1 分（档位归一化的下界） */
    private static final BigDecimal LEVEL_MIN = new BigDecimal("1");

    /** 档位跨度（1~5 档） */
    private static final BigDecimal LEVEL_SPAN = new BigDecimal("4");

    /** 档位上限（5 档） */
    private static final BigDecimal LEVEL_MAX = new BigDecimal("5");

    /** 下拉候选的取数上界：候选 = 已审定专业数 × 批次数，全校量级下也就几十到几百行 */
    private static final int OPTION_LIMIT = 500;

    /** 下拉标签里各段的分隔符 */
    private static final String LABEL_SEPARATOR = " · ";

    @Autowired
    private EvalVerdictMapper verdictMapper;

    @Autowired
    private EvalRuleScoreMapper ruleScoreMapper;

    @Autowired
    private WfVerdictAuditMapper gateAuditMapper;

    @Autowired
    private EvalSnapshotMapper snapshotMapper;

    /** 能力表五维自评只读 Mapper（规则分五维档位来源，2026-09-26 口径拍板后接入） */
    @Autowired
    private com.ruoyi.sztb.output.mapper.FillAbilitySelfMapper fillAbilitySelfMapper;

    /** 快照 payload_json.params 解析用（线程安全，可复用） */
    private static final ObjectMapper PAYLOAD_JSON = new ObjectMapper();

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    /**
     * 自身代理（{@code @Lazy} 打破自引用）：
     * {@link #submitGateAuditBatch} 逐单复用 {@link #submitGateAudit} 时，同类内直调不走 Spring 代理，
     * 单条上的 {@code @Transactional} 会失效 —— 整批共用一个事务，任一单失败把前面已成功的单一起回滚，
     * 「部分成功」语义就变成「一损俱损」。必须经代理调用，每单才有独立事务可回滚。
     */
    @Autowired
    @Lazy
    private IEvalVerdictService self;

    // ==================== 规则分 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EvalRuleScore calcRuleScore(Long submissionId)
    {
        if (submissionId == null)
        {
            throw new ServiceException("提报册ID不能为空");
        }
        EvalSnapshot snapshot = latestSnapshot(submissionId);
        if (snapshot == null)
        {
            throw new ServiceException("该册子尚未冻结快照，请先冻结快照再计算规则分");
        }
        if (ruleScoreMapper.selectOne(Wrappers.<EvalRuleScore>lambdaQuery()
                .eq(EvalRuleScore::getSubmissionId, submissionId).last("limit 1")) != null)
        {
            throw new ServiceException("该册子已生成规则分，一册只保留一条计算留痕");
        }

        // 会议口径（2026-09-26 拍板）：规则分 = 专业负责人能力表五维自评（fill_ability_self）按维加权重，
        // 专家评分只进 expert_avg（selectFinalScores，终评任务口径），两路输入彻底分离；
        // 不再从评分明细取均值 —— 规则分不再依赖专家是否已评分，冻结后即可计算。
        List<Map<String, Object>> selfLevels = fillAbilitySelfMapper.selectSelfLevels(submissionId);
        if (selfLevels.isEmpty())
        {
            throw new ServiceException("该册子尚无五维自评数据，无法计算规则分（规则分来源为专业负责人能力表自评）");
        }

        EvalRuleScore rule = new EvalRuleScore();
        rule.setBatchId(snapshot.getBatchId());
        rule.setSubmissionId(submissionId);
        rule.setMajorId(snapshot.getMajorId());
        rule.setSnapshotId(snapshot.getSnapshotId());
        fillDimLevels(rule, selfLevels);
        rule.setScaleVersion(scaleVersionOf(selfLevels));
        // B4-2：五维权重优先取快照定格值，冻结后改参数不影响已冻结册子的计算
        rule.setRuleLevel(weightedDimLevel(rule, snapshot));
        rule.setParamVersion("v" + DateUtils.dateTimeNow());
        rule.setCalcTime(DateUtils.getNowDate());
        ruleScoreMapper.insert(rule);

        bizAuditService.recordChange(SztbAuditModule.VERDICT, SztbAuditAction.RULE_SCORE_CALC,
                "eval_rule_score", rule.getId(), "submission=" + submissionId, null, rule, false);
        log.info("规则分已计算：submissionId={}, ruleLevel={}", submissionId, rule.getRuleLevel());
        return rule;
    }

    // ==================== 判定 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EvalVerdict generateVerdict(Long submissionId)
    {
        if (submissionId == null)
        {
            throw new ServiceException("提报册ID不能为空");
        }
        EvalSnapshot snapshot = latestSnapshot(submissionId);
        if (snapshot == null)
        {
            throw new ServiceException("该册子尚未冻结快照，无法生成审定记录");
        }
        EvalRuleScore rule = ruleScoreMapper.selectOne(Wrappers.<EvalRuleScore>lambdaQuery()
                .eq(EvalRuleScore::getSubmissionId, submissionId).last("limit 1"));
        if (rule == null)
        {
            throw new ServiceException("该册子尚未计算规则分，请先执行规则分计算");
        }
        if (verdictMapper.selectOne(Wrappers.<EvalVerdict>lambdaQuery()
                .eq(EvalVerdict::getSubmissionId, submissionId).last("limit 1")) != null)
        {
            throw new ServiceException("该册子已生成审定记录，一批次一专业只能有一条");
        }

        // 专家均分一律读实时终评表（2026-11-01 定稿，对齐设计稿）：快照不冻专家评分。
        // 理由有二：
        //   ① 时序 —— 正常流程是「定格期定格 → 评审期打分」，冻结那一刻评分还不存在，
        //      硬封只会封到空数组（2026-11-01 上午的改动正是在这里踩坑，已回退）；
        //   ② COI —— 任务被锁定/重派时 is_final_flag 置 0，该专家的分本就不该计入均分。
        //      读实时表这条规则才生效；读快照反而会把「不该算的分」永久固化进结论。
        // 评分本身不会乱变：submitScore 后 updateScore/delete 一律拒绝（评分已提交不可修改）。
        List<EvalScore> finalScores = verdictMapper.selectFinalScores(submissionId);
        if (finalScores.isEmpty())
        {
            throw new ServiceException("该册子没有有效专家评分（终评），无法生成审定记录");
        }
        // ★ 2026-11-01 新增：有效评审任务必须全部提交评分，不能只凭「≥1 条」就生成。
        // 此前 3 位专家只评 1 位也能生成，那 1 个人的分就成了整册的专家均分（权重 0.6），
        // 而审定一册只能生成一次：generateVerdict 拒绝重复、unfreeze 拒绝有审定的册子，
        // 后两位专家再补交也不会改变已固化的结论 —— 错了只能改库。
        // 有效任务 = is_final_flag='1'（COI 锁定 / 重派的旧任务已置 0，不计入待评范围）。
        List<Map<String, Object>> unscored = verdictMapper.selectUnscoredAssigns(submissionId);
        if (!unscored.isEmpty())
        {
            String names = unscored.stream()
                    .map(row -> String.valueOf(row.get("expertName")))
                    .collect(Collectors.joining("、"));
            throw new ServiceException(StringUtils.format(
                    "本册还有 {} 位专家未提交评分（{}），无法生成审定。如确需推进，请先在评审分配里撤销其任务",
                    unscored.size(), names));
        }

        BigDecimal expertAvg = averageLevel(finalScores);
        // B4-2：0.4/0.6 权重与划类阈值优先取快照定格值，冻结后改参数不影响已冻结册子的划类
        BigDecimal weighted = weightedScore(rule.getRuleLevel(), expertAvg, snapshot);

        // 按加权分对照分界线直接划三类（不做 L1 红线短路、不做 L2 战略占位、无滞回带）
        EvalVerdict v = new EvalVerdict();
        v.setBatchId(snapshot.getBatchId());
        v.setYearId(snapshot.getYearId());
        v.setSubmissionId(submissionId);
        v.setMajorId(snapshot.getMajorId());
        // 学院ID 是冗余列（台账按学院过滤用），由专业反查落库；
        // 必须落库，否则下游三清单 / 决策单 / 决策任务会丢掉学院维度。
        v.setCollegeId(orgNameService.collegeIdOfMajor(snapshot.getMajorId()));
        v.setSnapshotId(snapshot.getSnapshotId());
        v.setRuleLevel(rule.getRuleLevel());
        v.setExpertAvgLevel(expertAvg);
        v.setWeightedScore(weighted);
        v.setExpertCount(finalScores.size());
        v.setScaleVersion(rule.getScaleVersion());
        v.setParamVersion(rule.getParamVersion());
        v.setVerdictStatus(STATUS_DRAFT);
        v.setCreateTime(DateUtils.getNowDate());

        String l3 = classifyByScore(weighted, snapshot);
        v.setL3Category(l3);
        v.setHitLevel("L3");
        v.setPrevCategory(null);
        v.setSysSuggest(l3);
        v.setFinalCategory(l3);
        v.setListType(listTypeOf(l3));
        v.setSysSuggestReason(StringUtils.format("L3 加权分 {} 对照分界线划为「{}」", weighted,
                CATEGORY_NAMES.getOrDefault(l3, l3)));
        verdictMapper.insert(v);

        bizAuditService.recordChange(SztbAuditModule.VERDICT, SztbAuditAction.VERDICT_GENERATE,
                "eval_verdict", v.getVerdictId(), "major=" + v.getMajorId(), null, v, false);
        log.info("审定记录已生成：verdictId={}, submissionId={}, suggest={}, hitLevel={}", v.getVerdictId(),
                submissionId, v.getSysSuggest(), v.getHitLevel());
        return v;
    }

    /** L3 自动分档（阈值×5 后比较，产出对齐字典 eval_verdict_category；阈值优先取快照定格值） */
    private String classifyByScore(BigDecimal weighted, EvalSnapshot snapshot)
    {
        if (weighted.compareTo(times5(snapshot, "categoryThreshold.focusIn")) >= 0)
        {
            return CAT_FOCUS;
        }
        if (weighted.compareTo(times5(snapshot, "categoryThreshold.upgradeIn")) >= 0)
        {
            return CAT_TRANSFORM;
        }
        if (weighted.compareTo(times5(snapshot, "categoryThreshold.incubatingIn")) >= 0)
        {
            return CAT_INCUBATING;
        }
        return CAT_RESTRUCTURE;
    }

    /** 类别 → 三张清单类型映射（培育观察不进清单） */
    private String listTypeOf(String category)
    {
        if (CAT_FOCUS.equals(category))
        {
            return "key_build";
        }
        if (CAT_TRANSFORM.equals(category) || CAT_CROSS.equals(category))
        {
            return "upgrade";
        }
        if (CAT_RESTRUCTURE.equals(category))
        {
            return "restrict";
        }
        return null;
    }

    // ==================== 双闸门 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int submitGateAudit(WfVerdictAudit audit)
    {
        if (audit == null || audit.getVerdictId() == null || StringUtils.isEmpty(audit.getGateType()))
        {
            throw new ServiceException("审定记录ID与闸门类型不能为空");
        }
        EvalVerdict verdict = verdictMapper.selectById(audit.getVerdictId());
        if (verdict == null)
        {
            throw new ServiceException("审定记录不存在");
        }
        if (STATUS_APPROVED.equals(verdict.getVerdictStatus()))
        {
            throw new ServiceException("该审定已通过，不能再提交闸门审核");
        }
        if (sztbDictMapper.existsDictValue(SztbDictTypes.GATE_TYPE, audit.getGateType()) == null)
        {
            throw new ServiceException("闸门类型非法：" + audit.getGateType());
        }
        if (sztbDictMapper.existsDictValue(SztbDictTypes.AUDIT_RESULT, audit.getAuditResult()) == null)
        {
            throw new ServiceException("审核结果非法：" + audit.getAuditResult());
        }
        // 闸门只有两层：院长初审 → 教务处审定
        if (!GATE_COLLEGE.equals(audit.getGateType()) && !GATE_OFFICE.equals(audit.getGateType()))
        {
            throw new ServiceException("闸门类型仅支持 college（学院初审）/ office（教务处审定）");
        }
        // 闸门顺序校验：不加这层，持有 office 权限的人可直接提交教务处审定、跳过学院初审
        String currentStatus = verdict.getVerdictStatus();
        if (GATE_COLLEGE.equals(audit.getGateType()))
        {
            if (!STATUS_DRAFT.equals(currentStatus) && !STATUS_COLLEGE_AUDIT.equals(currentStatus))
            {
                throw new ServiceException(StringUtils.format(
                        "当前审定状态（{}）不允许提交学院初审", currentStatus));
            }
            // 行级收窄：学院初审限本院——审定记录所属学院须与审核人绑定学院一致（此前仅前端拦，
            // 后端不判则学院可跨院互审）。无学院绑定（超管/教务处）保持全局视角，
            // 与 A 线台账行级口径同源（OrgNameMapper.selectCollegeIdByUserId）。
            Long userCollegeId = orgNameService.collegeIdOfUser(com.ruoyi.common.utils.SecurityUtils.getUserId());
            if (userCollegeId != null && !userCollegeId.equals(verdict.getCollegeId()))
            {
                throw new ServiceException("学院初审限本院：该审定记录属于其他学院，不能代为初审");
            }
        }
        else if (!STATUS_OFFICE_AUDIT.equals(currentStatus))
        {
            throw new ServiceException(StringUtils.format(
                    "需先通过学院初审才能提交教务处审定（当前状态：{}）", currentStatus));
        }

        String nextStatus = nextStatusAfterGate(audit);

        // 并发幂等：用「预期状态」做条件更新抢占流转。抢不到说明状态已被他人变更
        // （双击提交 / 并行提交），此时不能再写留痕，否则会出现同一闸门两条留痕 + 终态被覆盖。
        int rows = verdictMapper.updateStatusIfMatch(verdict.getVerdictId(), nextStatus, currentStatus);
        if (rows == 0)
        {
            throw new ServiceException(StringUtils.format(
                    "审定状态已被他人变更（预期 {}），请刷新后重试", currentStatus));
        }

        audit.setBatchId(verdict.getBatchId());
        audit.setMajorId(verdict.getMajorId());
        audit.setAuditorUserId(com.ruoyi.common.utils.SecurityUtils.getUserId());
        audit.setAuditTime(DateUtils.getNowDate());
        audit.setRoundNo(1);

        if (GATE_OFFICE.equals(audit.getGateType()) && "pass".equals(audit.getAuditResult()))
        {
            EvalVerdict update = new EvalVerdict();
            update.setVerdictId(verdict.getVerdictId());
            update.setVerdictStatus(nextStatus);
            // 教务处审定通过：最终类别默认采纳系统建议；
            // 调整类别通过 formalCheckJson 携带 {"finalCategory":"xx","adjustReason":"xx"}，调整必须填理由
            String finalCategory = null;
            Map<String, Object> ext = parseFormalCheckJson(audit.getFormalCheckJson());
            if (ext.containsKey("finalCategory"))
            {
                Object adjusted = ext.get("finalCategory");
                if (adjusted != null)
                {
                    finalCategory = adjusted.toString();
                    // 调整后的类别必须在字典内，否则 listTypeOf 会算出空清单类型、清单归类错乱
                    if (sztbDictMapper.existsDictValue(SztbDictTypes.VERDICT_CATEGORY, finalCategory) == null)
                    {
                        throw new ServiceException(StringUtils.format("调整后的审定类别非法：{}", finalCategory));
                    }
                    // 教务处调整结论必须填理由，否则无法追溯改判依据
                    Object reasonObj = ext.get("adjustReason");
                    if (reasonObj == null || StringUtils.isEmpty(reasonObj.toString().trim()))
                    {
                        throw new ServiceException("调整最终类别时必须填写调整理由");
                    }
                    update.setAdjustFlag("1");
                    update.setAdjustReason(reasonObj.toString());
                    audit.setReason(reasonObj.toString());
                }
            }
            if (StringUtils.isEmpty(finalCategory))
            {
                finalCategory = StringUtils.isNotEmpty(verdict.getSysSuggest()) ? verdict.getSysSuggest()
                        : verdict.getL3Category();
            }
            update.setFinalCategory(finalCategory);
            update.setListType(listTypeOf(finalCategory));
            update.setDecisionUserId(audit.getAuditorUserId());
            update.setDecisionTime(DateUtils.getNowDate());
            verdictMapper.updateById(update);
        }

        gateAuditMapper.insert(audit);

        bizAuditService.recordChange(SztbAuditModule.VERDICT, SztbAuditAction.GATE_AUDIT, "eval_verdict",
                verdict.getVerdictId(), verdict.getMajorId() + "/" + audit.getGateType(), verdict,
                verdictMapper.selectById(verdict.getVerdictId()), false);
        log.info("闸门审核已提交：verdictId={}, gate={}, result={}, 下一步状态={}", verdict.getVerdictId(),
                audit.getGateType(), audit.getAuditResult(), nextStatus);
        return rows;
    }

    @Override
    public R<WfVerdictAuditBatchResultVo> submitGateAuditBatch(WfVerdictAuditBatchBo bo)
    {
        if (bo == null || bo.getVerdictIds() == null || bo.getVerdictIds().isEmpty())
        {
            throw new ServiceException("批量提交失败，审定记录ID列表不能为空");
        }
        if (bo.getVerdictIds().size() > WfVerdictAuditBatchBo.MAX_BATCH_SIZE)
        {
            throw new ServiceException(StringUtils.format("批量提交失败，单批最多 {} 条，当前 {} 条",
                    WfVerdictAuditBatchBo.MAX_BATCH_SIZE, bo.getVerdictIds().size()));
        }
        // 调整类别是逐册行为（理由无法整批共享），批量一律按系统建议通过。
        // 这里直接报错而不是静默忽略：静默的话教务处以为调整生效，实际全被系统建议覆盖，且 adjustFlag 不置位、事后无从察觉
        if (containsCategoryAdjust(bo.getFormalCheckJson()))
        {
            throw new ServiceException("批量审核不支持调整最终类别，请改用单条「提交闸门审核」");
        }

        // 去重且保序：多选带重复 ID 时第二条必撞「状态已被他人变更」，逐单结果里冒出的失败像 bug，提前合并掉
        List<Long> verdictIds = new ArrayList<>(new LinkedHashSet<>(bo.getVerdictIds()));

        List<WfVerdictAuditBatchResultVo.Item> results = new ArrayList<>(verdictIds.size());
        int successCount = 0;
        int failCount = 0;
        for (Long verdictId : verdictIds)
        {
            WfVerdictAuditBatchResultVo.Item row = new WfVerdictAuditBatchResultVo.Item();
            row.setVerdictId(verdictId);
            if (verdictId == null)
            {
                row.setSuccess(false);
                row.setMessage("审定记录ID不能为空");
                failCount++;
                results.add(row);
                continue;
            }
            WfVerdictAudit audit = new WfVerdictAudit();
            audit.setVerdictId(verdictId);
            audit.setGateType(bo.getGateType());
            audit.setAuditResult(bo.getAuditResult());
            audit.setReason(bo.getReason());
            audit.setFormalCheckJson(bo.getFormalCheckJson());
            audit.setAuditorDept(bo.getAuditorDept());
            audit.setSlaDueAt(bo.getSlaDueAt());
            try
            {
                // 经代理调用：单条独立事务。闸门顺序、学院行级收窄、并发幂等全在单条内判，这里不重复实现
                self.submitGateAudit(audit);
                row.setSuccess(true);
                row.setMessage("审核已提交");
                successCount++;
            }
            catch (ServiceException e)
            {
                // 业务校验失败原因原样回传，与单条接口口径一致（如「学院初审限本院：……」「审定状态已被他人变更」）
                row.setSuccess(false);
                row.setMessage(e.getMessage());
                failCount++;
            }
            catch (Exception e)
            {
                // 非业务异常不回显原始信息（可能带 SQL / 库细节），只记日志，对外给可读提示
                log.error("闸门审核批量提交单条异常：verdictId={}", verdictId, e);
                row.setSuccess(false);
                row.setMessage("审核异常，请稍后重试或联系管理员");
                failCount++;
            }
            results.add(row);
        }

        WfVerdictAuditBatchResultVo data = new WfVerdictAuditBatchResultVo();
        data.setTotal(verdictIds.size());
        data.setSuccessCount(successCount);
        data.setFailCount(failCount);
        data.setResults(results);
        log.info("闸门审核批量提交完成：gate={}, result={}, total={}, success={}, fail={}",
                bo.getGateType(), bo.getAuditResult(), verdictIds.size(), successCount, failCount);
        return R.ok(data, StringUtils.format("批量提交完成：成功 {} 条，失败 {} 条", successCount, failCount));
    }

    /**
     * 形式审查 JSON 里是否带了类别调整（教务处审定的改判通道）
     *
     * <p>复用单条路径的解析口径 {@link #parseFormalCheckJson}：空白按「没带」处理，
     * 格式非法由它抛业务错（与单条一致，不在这里另造一套容错）。
     *
     * @param formalCheckJson 形式审查 JSON
     * @return 带了 finalCategory 返回 true
     */
    private boolean containsCategoryAdjust(String formalCheckJson)
    {
        return parseFormalCheckJson(formalCheckJson).containsKey("finalCategory");
    }

    /**
     * 闸门通过后的下一个状态（双层闸门：college → office）
     *
     * @param audit 本次审核
     * @return 下一个状态
     */
    private String nextStatusAfterGate(WfVerdictAudit audit)
    {
        boolean pass = "pass".equals(audit.getAuditResult());
        if (!pass)
        {
            // 退回：回到学院审核中，重新走流程
            return STATUS_COLLEGE_AUDIT;
        }
        if (GATE_COLLEGE.equals(audit.getGateType()))
        {
            // 学院初审通过 → 教务处审定
            return STATUS_OFFICE_AUDIT;
        }
        return STATUS_APPROVED;
    }

    /**
     * 解析闸门审核携带的 formalCheckJson（{"finalCategory":"xx","adjustReason":"xx"}）。
     *
     * <p>空白返回空 Map；<b>格式非法直接抛业务错</b>——它是教务处调整结论的唯一载体，
     * 解析失败若静默回落空 Map，调整会无声失效（finalCategory 回落系统建议、adjustFlag 不置位），
     * 事后只留下一段坏 JSON，无从察觉。
     */
    private Map<String, Object> parseFormalCheckJson(String json)
    {
        if (StringUtils.isEmpty(json))
        {
            return new LinkedHashMap<>();
        }
        try
        {
            Map<String, Object> map = PAYLOAD_JSON.readValue(json, Map.class);
            return map == null ? new LinkedHashMap<>() : map;
        }
        catch (Exception e)
        {
            throw new ServiceException("形式审查 JSON 格式非法，无法解析调整参数：" + e.getMessage());
        }
    }

    // ==================== 查询 ====================

    @Override
    public List<EvalVerdict> selectVerdictList(EvalVerdict query)
    {
        EvalVerdict condition = query == null ? new EvalVerdict() : query;
        // 分页参数先摘下：下面的可见性查询会顶替列表查询把 PageHelper 的 ThreadLocal 吃掉，
        // 列表 SQL 因此退化成全表——翻到第几页都返回同一批数据（且第 2 页起学院收窄也会失效）
        Page<?> pendingPage = PageSupport.detachPendingPage();
        // 行级数据范围：学院管理员（sys_user_ext.college_id 非空）只看本院审定；教务处/校领导/超管不绑学院 → 全校视角
        Long viewerCollegeId = currentViewerCollegeId();
        PageSupport.rearm(pendingPage);
        return verdictMapper.selectList(Wrappers.<EvalVerdict>lambdaQuery()
                .eq(condition.getBatchId() != null, EvalVerdict::getBatchId, condition.getBatchId())
                .eq(condition.getMajorId() != null, EvalVerdict::getMajorId, condition.getMajorId())
                .eq(condition.getSubmissionId() != null, EvalVerdict::getSubmissionId, condition.getSubmissionId())
                .eq(StringUtils.isNotEmpty(condition.getVerdictStatus()), EvalVerdict::getVerdictStatus,
                        condition.getVerdictStatus())
                .eq(viewerCollegeId != null, EvalVerdict::getCollegeId, viewerCollegeId)
                .orderByDesc(EvalVerdict::getVerdictId));
    }

    @Override
    public EvalVerdict selectVerdictById(Long verdictId)
    {
        return verdictId == null ? null : verdictMapper.selectById(verdictId);
    }

    @Override
    public String verdictVisibleError(EvalVerdict verdict)
    {
        if (verdict == null)
        {
            return "审定记录不存在";
        }
        Long viewerCollegeId = currentViewerCollegeId();
        if (viewerCollegeId != null && !viewerCollegeId.equals(verdict.getCollegeId()))
        {
            return "无权查看其他学院的审定记录";
        }
        return null;
    }

    /**
     * 当前登录人绑定的学院ID（行级数据范围用）
     *
     * <p>教务处 / 校领导 / 超管在 {@code sys_user_ext.college_id} 为空，返回 null 表示全校视角；
     * 学院管理员绑了学院，返回该学院ID，读接口据此收窄到本院。
     * 与写路径 {@code submitGateAudit} 的学院初审行级口径同源
     * （{@code OrgNameMapper.selectCollegeIdByUserId}）。
     */
    private Long currentViewerCollegeId()
    {
        try
        {
            return orgNameService.collegeIdOfUser(com.ruoyi.common.utils.SecurityUtils.getUserId());
        }
        catch (Exception e)
        {
            return null;
        }
    }

    @Override
    public List<WfVerdictAudit> selectGateAudits(Long verdictId)
    {
        return gateAuditMapper.selectByVerdictId(verdictId);
    }

    @Override
    public List<EvalVerdictOptionVo> selectOrderCandidates(Long batchId, Long majorId, Long collegeId,
                                                          boolean includeGenerated)
    {
        // 行级数据范围：学院管理员只看本院候选，忽略前端传的 collegeId（否则改参数即可列出别院审定）
        Long viewerCollegeId = currentViewerCollegeId();
        if (viewerCollegeId != null)
        {
            collegeId = viewerCollegeId;
        }
        List<EvalVerdictOptionVo> rows = verdictMapper.selectOrderCandidates(batchId, majorId, collegeId,
                !includeGenerated, OPTION_LIMIT);
        if (rows.isEmpty())
        {
            // 空候选直接返回：名称服务对空集合也会返回空 Map，但没必要白跑四次查询
            return rows;
        }
        // 四次批量查询覆盖整份候选，与行数无关；不做逐行查询
        Set<Long> batchIds = new HashSet<>();
        Set<Long> yearIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        for (EvalVerdictOptionVo row : rows)
        {
            addIfPresent(batchIds, row.getBatchId());
            addIfPresent(yearIds, row.getYearId());
            addIfPresent(majorIds, row.getMajorId());
            addIfPresent(collegeIds, row.getCollegeId());
        }
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> yearNames = orgNameService.yearNames(yearIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> collegeNames = orgNameService.collegeNames(collegeIds);
        for (EvalVerdictOptionVo row : rows)
        {
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setYearName(yearNames.get(row.getYearId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setCollegeName(collegeNames.get(row.getCollegeId()));
            row.setLabel(buildLabel(row));
        }
        return rows;
    }

    /**
     * 非空才收集ID，避免把 null 送进名称服务的 IN 查询
     *
     * <p>与 {@code fillDisplayNames} 的逐列判空同一口径，抽出来只是为了让
     * 四列收集不至于写成十六行 if。
     *
     * @param ids ID集合（原地追加）
     * @param id 待收集的ID，可为 null
     */
    private void addIfPresent(Set<Long> ids, Long id)
    {
        if (id != null)
        {
            ids.add(id);
        }
    }

    /**
     * 拼下拉标签：专业 → 学院 → 批次，缺哪段跳哪段
     *
     * <p>放在服务端拼而不是让前端拼：这条下拉是「选完审定记录就知道决策单会落到哪个专业 / 学院」的入口，
     * 各段名称都来自名称服务的同一口径，服务端拼能保证不会出现半截标签。
     * 前端仍可以拿 {@code majorName} 等字段另拼，{@code label} 只是默认文案。
     *
     * <p>不放类别（{@code finalCategory}）：它是字典编码，译名在前端手上（{@code eval_verdict_category}），
     * 硬拼进标签只会让用户看到 {@code focus} 这样的原文。
     *
     * @param row 已回填名称的下拉项
     * @return 形如 {@code 软件工程 · 计算机与信息工程学院 · 2026-2027 学年·年度评审批次}
     */
    private String buildLabel(EvalVerdictOptionVo row)
    {
        StringBuilder sb = new StringBuilder();
        appendLabelPart(sb, row.getMajorName());
        appendLabelPart(sb, row.getCollegeName());
        appendLabelPart(sb, row.getBatchName());
        return sb.toString();
    }

    /**
     * 追加一段标签（非空且非首段时先补分隔符）
     *
     * @param sb 累积中的标签
     * @param part 待追加的段，空则跳过
     */
    private void appendLabelPart(StringBuilder sb, String part)
    {
        if (StringUtils.isNotEmpty(part))
        {
            if (sb.length() > 0)
            {
                sb.append(LABEL_SEPARATOR);
            }
            sb.append(part);
        }
    }

    @Override
    public void fillDisplayNames(List<EvalVerdictVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> majorIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> yearIds = new HashSet<>();
        for (EvalVerdictVo row : rows)
        {
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
            if (row.getCollegeId() != null)
            {
                collegeIds.add(row.getCollegeId());
            }
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
            if (row.getYearId() != null)
            {
                yearIds.add(row.getYearId());
            }
            if (row.getDecisionUserId() != null)
            {
                userIds.add(row.getDecisionUserId());
            }
        }
        // 五次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> collegeNames = orgNameService.collegeNames(collegeIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> yearNames = orgNameService.yearNames(yearIds);
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        for (EvalVerdictVo row : rows)
        {
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setCollegeName(collegeNames.get(row.getCollegeId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setYearName(yearNames.get(row.getYearId()));
            row.setDecisionUserName(userNames.get(row.getDecisionUserId()));
        }
    }

    @Override
    public void fillRuleScoreNames(List<EvalRuleScoreVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> majorIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        for (EvalRuleScoreVo row : rows)
        {
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
        }
        // 两次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        for (EvalRuleScoreVo row : rows)
        {
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
        }
    }

    @Override
    public void fillGateAuditNames(List<WfVerdictAuditVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> majorIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (WfVerdictAuditVo row : rows)
        {
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
            if (row.getAuditorUserId() != null)
            {
                userIds.add(row.getAuditorUserId());
            }
        }
        // 三次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        for (WfVerdictAuditVo row : rows)
        {
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setAuditorName(userNames.get(row.getAuditorUserId()));
        }
    }

    @Override
    public List<EvalRuleScore> selectRuleScoreList(EvalRuleScore query)
    {
        EvalRuleScore condition = query == null ? new EvalRuleScore() : query;
        // 分页参数先摘下：本方法在列表查询前要查两次库（用户→学院、学院→专业集合），
        // 任何一条都会顶替列表查询吃掉分页参数，导致翻页数据恒定
        Page<?> pendingPage = PageSupport.detachPendingPage();
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<EvalRuleScore> wrapper =
                Wrappers.<EvalRuleScore>lambdaQuery()
                        .eq(condition.getBatchId() != null, EvalRuleScore::getBatchId, condition.getBatchId())
                        .eq(condition.getMajorId() != null, EvalRuleScore::getMajorId, condition.getMajorId())
                        .eq(condition.getSubmissionId() != null, EvalRuleScore::getSubmissionId, condition.getSubmissionId())
                        .orderByDesc(EvalRuleScore::getId);
        // 行级数据范围：eval_rule_score 无 college_id 冗余列，学院管理员靠「专业 → 学院」反查本院专业集合收窄
        Long viewerCollegeId = currentViewerCollegeId();
        if (viewerCollegeId != null)
        {
            List<Long> majorIds = orgNameService.majorIdsOfCollege(viewerCollegeId);
            if (majorIds.isEmpty())
            {
                // 本院暂无任何专业：宁可查不出，也不放开成全校视角
                wrapper.apply("1 = 0");
            }
            else
            {
                wrapper.in(EvalRuleScore::getMajorId, majorIds);
            }
        }
        PageSupport.rearm(pendingPage);
        return ruleScoreMapper.selectList(wrapper);
    }

    @Override
    public EvalRuleScore selectRuleScoreById(Long id)
    {
        return id == null ? null : ruleScoreMapper.selectById(id);
    }

    // ==================== 私有计算 ====================

    /** 查询某册子最新的快照 */
    private EvalSnapshot latestSnapshot(Long submissionId)
    {
        return snapshotMapper.selectOne(Wrappers.<EvalSnapshot>lambdaQuery()
                .eq(EvalSnapshot::getSubmissionId, submissionId)
                .orderByDesc(EvalSnapshot::getSnapshotId).last("limit 1"));
    }

    /**
     * 五维档位 = 专业负责人能力表自评（fill_ability_self）的锚点档位，一维一档直取
     *
     * <p>来源口径（2026-09-26 会议拍板）：规则分的五维是「专业负责人自评」，不是专家评分；
     * 自评经学院审核后随册子锁定，此处直取，不做二次加工。五维必须齐全才可计算。
     */
    private void fillDimLevels(EvalRuleScore rule, List<Map<String, Object>> selfLevels)
    {
        Map<String, Integer> byDim = new LinkedHashMap<>();
        for (Map<String, Object> row : selfLevels)
        {
            String dimCode = String.valueOf(row.get("dimCode"));
            Object level = row.get("anchorLevel");
            if (level == null)
            {
                log.warn("自评行 anchor_level 为空，已跳过：dimCode={}", dimCode);
                continue;
            }
            int lv = ((Number) level).intValue();
            if (lv < 1 || lv > 5)
            {
                throw new ServiceException(StringUtils.format("自评档位非法：dimCode={}, level={}", dimCode, lv));
            }
            byDim.put(dimCode, lv);
        }
        for (int i = 0; i < DIM_CODES.length; i++)
        {
            Integer level = byDim.get(DIM_CODES[i]);
            if (level == null)
            {
                throw new ServiceException(StringUtils.format("维度「{}」缺少自评档位，无法计算规则分", DIM_CODES[i]));
            }
            assignDimLevel(rule, i, level);
        }
    }

    private void assignDimLevel(EvalRuleScore rule, int index, int level)
    {
        switch (index)
        {
            case 0:
                rule.setFacultyLevel(level);
                break;
            case 1:
                rule.setCourseLevel(level);
                break;
            case 2:
                rule.setTrainingLevel(level);
                break;
            case 3:
                rule.setEnterpriseLevel(level);
                break;
            default:
                rule.setCostLevel(level);
                break;
        }
    }

    /**
     * 规则分 = 五维自评加权（五维档位取 fill_ability_self 自评；权重走参数 {@code weights.*Dim}）
     *
     * <p>权重不校验求和、不静默归一化，配置如实参与计算。
     * 权重优先取快照定格值（freeze 时写入 {@code payload_json.params}）：
     * 冻结后超管改参数不影响已冻结册子的计算结果，快照才真正可复算。
     */
    private BigDecimal weightedDimLevel(EvalRuleScore rule, EvalSnapshot snapshot)
    {
        BigDecimal total = BigDecimal.ZERO;
        Integer[] levels = { rule.getFacultyLevel(), rule.getCourseLevel(), rule.getTrainingLevel(),
                rule.getEnterpriseLevel(), rule.getCostLevel() };
        for (int i = 0; i < levels.length; i++)
        {
            BigDecimal w = getParam(snapshot, DIM_WEIGHT_KEYS[i], new BigDecimal("0.2"));
            total = total.add(w.multiply(new BigDecimal(levels[i])));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /** 专家均分 = 终评 total_level 的算术平均（2 位小数）；total_level 为 null 的脏行剔除分母，全空报错 */
    private BigDecimal averageLevel(List<EvalScore> scores)
    {
        // 原实现把 null 记 0 计入分母，会静默拉低专家均分、压低划类且无告警
        List<BigDecimal> valid = scores.stream()
                .map(EvalScore::getTotalLevel).filter(java.util.Objects::nonNull).toList();
        if (valid.isEmpty())
        {
            throw new ServiceException("终评评分缺少总分档位，无法计算专家均分");
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal v : valid)
        {
            sum = sum.add(v);
        }
        return sum.divide(new BigDecimal(valid.size()), 2, RoundingMode.HALF_UP);
    }

    /**
     * 计算加权分：1~5 档先归一化到 0~1，按规则分/专家均分两路权重加权后 ×5 还原。
     *
     * <p>权重优先取快照定格值，无则回落实时参数；不校验求和、不静默归一化。
     *
     * <p>注：需求转述里另一种写法是「直加」（域 [1,5]），与本实现（归一化，域 [0,5]）数学不等价；
     * 阈值参数按 0~1 比率标定，与归一化口径配套。若改为直加，只需改本方法公式
     * 并同步重标定 categoryThreshold.*。
     */
    private BigDecimal weightedScore(BigDecimal ruleLevel, BigDecimal expertAvg, EvalSnapshot snapshot)
    {
        BigDecimal ruleW = getParam(snapshot, SztbParamKeys.WEIGHT_RULE_SCORE, new BigDecimal("0.4"));
        BigDecimal expW = getParam(snapshot, SztbParamKeys.WEIGHT_EXPERT_SCORE, new BigDecimal("0.6"));
        BigDecimal regNorm = ruleLevel.subtract(LEVEL_MIN).divide(LEVEL_SPAN, 4, RoundingMode.HALF_UP);
        BigDecimal expNorm = expertAvg.subtract(LEVEL_MIN).divide(LEVEL_SPAN, 4, RoundingMode.HALF_UP);
        BigDecimal v = regNorm.multiply(ruleW).add(expNorm.multiply(expW)).multiply(LEVEL_MAX);
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 读参数：优先取快照定格值（freeze 时写入 payload_json.params），快照无该键或解析失败回落实时参数。
     *
     * 这是「定格语义」的落地：冻结后改参数不改变已冻结册子的划类结果，快照 hash 才能复算出当时的结论。
     */
    private BigDecimal getParam(EvalSnapshot snapshot, String key, BigDecimal defaultValue)
    {
        if (snapshot != null && StringUtils.isNotEmpty(snapshot.getPayloadJson()))
        {
            try
            {
                JsonNode params = PAYLOAD_JSON.readTree(snapshot.getPayloadJson()).path("params");
                JsonNode v = params.get(key);
                if (v != null && v.isValueNode() && StringUtils.isNotEmpty(v.asText()))
                {
                    return new BigDecimal(v.asText());
                }
            }
            catch (Exception e)
            {
                log.warn("快照参数解析失败，回落实时参数：snapshotId={}, key={}", snapshot.getSnapshotId(), key);
            }
        }
        return evalParamService.getDecimal(key, defaultValue);
    }

    /**
     * 自评量表版本：取自评行的 scale_version，全册必须一致（BR-DICT-05 版本落库）；
     * 全部为空时按种子版本 AS-1.0 兜底（与旧口径一致）
     */
    private String scaleVersionOf(List<Map<String, Object>> selfLevels)
    {
        String version = null;
        for (Map<String, Object> row : selfLevels)
        {
            Object v = row.get("scaleVersion");
            if (v == null || StringUtils.isEmpty(String.valueOf(v)))
            {
                continue;
            }
            String current = String.valueOf(v);
            if (version != null && !version.equals(current))
            {
                throw new ServiceException("该册子五维自评的量表版本不一致，无法计算规则分");
            }
            version = current;
        }
        return version != null ? version : "AS-1.0";
    }

    /** 阈值参数（0~1 比率）× 5 → 档位分界（加权分是 1~5 档）；优先取快照定格值 */
    private BigDecimal times5(EvalSnapshot snapshot, String thresholdKey)
    {
        BigDecimal th = getParam(snapshot, thresholdKey, BigDecimal.ZERO);
        return th.multiply(LEVEL_MAX);
    }
}
