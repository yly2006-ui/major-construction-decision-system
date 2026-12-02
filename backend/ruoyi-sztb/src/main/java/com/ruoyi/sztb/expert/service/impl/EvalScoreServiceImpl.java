package com.ruoyi.sztb.expert.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.pagehelper.Page;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.expert.domain.entity.EvalScoreDim;
import com.ruoyi.sztb.expert.domain.vo.EvalScoreVo;
import com.ruoyi.sztb.expert.mapper.EvalScoreDimMapper;
import com.ruoyi.sztb.expert.mapper.EvalScoreMapper;
import com.ruoyi.sztb.expert.service.IEvalCoiSurveyService;
import com.ruoyi.sztb.expert.service.IEvalExpertService;
import com.ruoyi.sztb.expert.service.IEvalReviewAssignService;
import com.ruoyi.sztb.expert.service.IEvalScoreService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import com.ruoyi.sztb.expert.service.IEvalExpertAccountService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import lombok.extern.slf4j.Slf4j;

/**
 * 专家评分服务实现（模块 05 / T05-6）
 *
 * <p><b>硬规则</b>（不满足直接拒绝提交）：
 * <ol>
 *   <li>COI 前置：问卷未提交、或任务处于冲突锁定态，一律不准评分；</li>
 *   <li>评语字数：提交时评语不得少于 score.commentMinLength 个字（该参数取 0 表示不设下限）。</li>
 * </ol>
 *
 * <p><b>只提示不拦截</b>（字段照常回显，但取值不作为准入条件）：
 * <ul>
 *   <li>材料引用 comment_ref 非必填；</li>
 *   <li>材料是否完整不影响分类结论。</li>
 * </ul>
 *
 * <p>总分 total_level 由服务端按 weights.* 参数对五维加权计算，前端传值一律忽略，
 * 避免出现"分数与权重不一致"的争议数据。
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalScoreServiceImpl implements IEvalScoreService
{

    /** 评分状态：暂存（可改可删） */
    private static final String STATUS_DRAFT = "draft";

    /** 评分状态：已提交（锁定） */
    private static final String STATUS_SUBMITTED = "submitted";

    /** 材料完整（material_full_flag 的默认值，字段仅作页面提示） */
    private static final String MATERIAL_FULL = "1";

    /** 是（char(1) 型开关的统一取值） */
    private static final String FLAG_YES = "1";

    /** 分配状态：COI 冲突锁定（该状态的任务不允许评分） */
    private static final String ASSIGN_STATUS_COI_LOCKED = "coi_locked";

    /** COI 状态：命中回避（豁免后会变为 cleared，据此放行评分） */
    private static final String COI_HIT = "hit";

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE_SCORE = "eval_score";

    /** 评语最小字数兜底值（实际以参数 score.commentMinLength 为准） */
    private static final BigDecimal DEFAULT_COMMENT_MIN_LENGTH = new BigDecimal("50");

    /** 五维权重兜底值（实际以参数 weights.*Dim 为准） */
    private static final BigDecimal DEFAULT_DIM_WEIGHT = new BigDecimal("0.2");

    /** 五维维度编码，顺序与权重参数一一对应 */
    private static final String[] DIM_CODES = { "faculty", "course", "training", "enterprise", "cost" };

    /** 五维对应的权重参数键 */
    private static final String[] DIM_WEIGHT_KEYS = {
            SztbParamKeys.WEIGHT_FACULTY_DIM, SztbParamKeys.WEIGHT_COURSE_DIM,
            SztbParamKeys.WEIGHT_TRAINING_DIM, SztbParamKeys.WEIGHT_ENTERPRISE_DIM,
            SztbParamKeys.WEIGHT_COST_DIM };

    @Autowired
    private EvalScoreMapper scoreMapper;

    @Autowired
    private EvalScoreDimMapper scoreDimMapper;

    @Autowired
    private IEvalReviewAssignService evalReviewAssignService;

    @Autowired
    private IEvalCoiSurveyService evalCoiSurveyService;

    @Autowired
    private IEvalExpertService evalExpertService;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalExpertAccountService evalExpertAccountService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    public List<EvalScore> selectScoreList(EvalScore query)
    {
        EvalScore condition = query == null ? new EvalScore() : query;
        // 分页参数先摘下：下面的专家归属查询会顶替列表查询吃掉 PageHelper 的 ThreadLocal，
        // 列表 SQL 退化成全表——翻到第几页都返回同一批数据
        Page<?> pendingPage = PageSupport.detachPendingPage();
        // 专家端数据隔离：绑定专家账号的登录用户只能看到本人名下的评分；管理端（未绑定）不受限
        Long currentExpertId = evalExpertAccountService.selectExpertIdByUserId(
                com.ruoyi.common.utils.SecurityUtils.getUserId());
        PageSupport.rearm(pendingPage);
        return scoreMapper.selectList(Wrappers.<EvalScore>lambdaQuery()
                .eq(condition.getAssignId() != null, EvalScore::getAssignId, condition.getAssignId())
                .eq(condition.getBatchId() != null, EvalScore::getBatchId, condition.getBatchId())
                .eq(condition.getMajorId() != null, EvalScore::getMajorId, condition.getMajorId())
                .eq(condition.getExpertId() != null, EvalScore::getExpertId, condition.getExpertId())
                .eq(condition.getSubmissionId() != null, EvalScore::getSubmissionId, condition.getSubmissionId())
                .eq(StringUtils.isNotEmpty(condition.getScoreStatus()), EvalScore::getScoreStatus,
                        condition.getScoreStatus())
                .eq(currentExpertId != null, EvalScore::getExpertId, currentExpertId)
                .orderByDesc(EvalScore::getScoreId));
    }

    @Override
    public EvalScore selectScoreById(Long scoreId)
    {
        if (scoreId == null)
        {
            return null;
        }
        EvalScore score = scoreMapper.selectById(scoreId);
        if (score != null)
        {
            score.setDims(selectDims(scoreId));
            // 详情同样做归属校验：列表已按专家收窄，详情若不过滤，专家凭 ID 仍可读他人评分（含评语/署名）
            assertOwnership(score.getExpertId());
        }
        return score;
    }

    @Override
    public EvalScore selectScoreByAssignId(Long assignId)
    {
        if (assignId == null)
        {
            return null;
        }
        EvalScore score = scoreMapper.selectOne(Wrappers.<EvalScore>lambdaQuery()
                .eq(EvalScore::getAssignId, assignId)
                .last("limit 1"));
        if (score != null)
        {
            score.setDims(selectDims(score.getScoreId()));
            // 与 selectScoreById 同口径：按任务查评分也要做归属校验，
            // 否则专家可枚举 assignId 读出他人评分（含评语、署名、五维明细）
            assertOwnership(score.getExpertId());
        }
        return score;
    }

    @Override
    public void fillDisplayNames(List<EvalScoreVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        for (EvalScoreVo row : rows)
        {
            if (row.getExpertId() != null)
            {
                expertIds.add(row.getExpertId());
            }
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
        }
        // 三次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> expertNames = orgNameService.expertNames(expertIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        for (EvalScoreVo row : rows)
        {
            row.setExpertName(expertNames.get(row.getExpertId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertScore(EvalScore score)
    {
        if (score == null || score.getAssignId() == null)
        {
            throw new ServiceException("评审任务ID不能为空");
        }
        EvalReviewAssign assign = resolveAssign(score.getAssignId());
        if (scoreMapper.countByAssign(score.getAssignId(), null) > 0)
        {
            throw new ServiceException("该评审任务已有评分，一份任务只能评一次");
        }
        checkCoiSubmitted(assign);
        assertOwnership(assign.getExpertId());

        List<EvalScoreDim> dims = validateDims(score);
        String scaleVersion = dims.get(0).getScaleVersion();

        // 归属字段一律从分配单带出，不接受前端传值，避免挂错专业/批次
        score.setScoreId(null);
        score.setSubmissionId(assign.getSubmissionId());
        score.setMajorId(assign.getMajorId());
        score.setBatchId(assign.getBatchId());
        score.setExpertId(assign.getExpertId());
        score.setScaleVersion(scaleVersion);
        score.setTotalLevel(weightedLevel(dims));
        if (StringUtils.isEmpty(score.getMaterialFullFlag()))
        {
            score.setMaterialFullFlag(MATERIAL_FULL);
        }
        score.setScoreStatus(STATUS_DRAFT);
        score.setSubmitTime(null);
        score.setSignTime(null);
        score.setIsOutlierFlag("0");

        int rows = scoreMapper.insert(score);
        replaceDims(score.getScoreId(), dims);

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.SCORE_ADD, BIZ_TYPE_SCORE,
                score.getScoreId(), buildBizCode(score), null, score, false);
        log.info("专家评分已暂存：scoreId={}, assignId={}, expertId={}, totalLevel={}", score.getScoreId(),
                score.getAssignId(), score.getExpertId(), score.getTotalLevel());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateScore(EvalScore score)
    {
        if (score == null || score.getScoreId() == null)
        {
            throw new ServiceException("评分ID不能为空");
        }
        EvalScore existing = selectScoreById(score.getScoreId());
        if (existing == null)
        {
            throw new ServiceException("评分记录不存在");
        }
        if (!STATUS_DRAFT.equals(existing.getScoreStatus()))
        {
            throw new ServiceException("评分已提交，不允许修改；如需更正请联系教务处撤回");
        }
        assertOwnership(existing.getExpertId());

        // 归属字段与状态不接受修改
        score.setAssignId(null);
        score.setSubmissionId(null);
        score.setMajorId(null);
        score.setBatchId(null);
        score.setExpertId(null);
        score.setScaleVersion(null);
        score.setScoreStatus(null);
        score.setSubmitTime(null);
        score.setSignTime(null);

        // 材料是否完整只是页面提示，不影响能否修改与最终分类

        if (score.getDims() != null && !score.getDims().isEmpty())
        {
            List<EvalScoreDim> dims = validateDims(score);
            score.setTotalLevel(weightedLevel(dims));
            int rows = scoreMapper.updateById(score);
            replaceDims(score.getScoreId(), dims);
            writeEditAudit(existing, score.getScoreId());
            return rows;
        }

        int rows = scoreMapper.updateById(score);
        writeEditAudit(existing, score.getScoreId());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int submitScore(Long scoreId)
    {
        EvalScore existing = selectScoreById(scoreId);
        if (existing == null)
        {
            throw new ServiceException("评分记录不存在");
        }
        if (!STATUS_DRAFT.equals(existing.getScoreStatus()))
        {
            throw new ServiceException("评分已提交，请勿重复提交");
        }
        assertOwnership(existing.getExpertId());

        // COI 重校：草稿建好后分配单仍可能被置为 coi_locked（教务处处置冲突 / 补报回避命中），
        // 提交时必须再查一次，否则「已申报回避的专家仍能把草稿交上去」会绕过 COI 防线。
        checkCoiSubmitted(resolveAssign(existing.getAssignId()));

        // 提交时只校验评语字数；材料引用（commentRef）与材料完整性都不做必填或结论拦截
        int minChars = getCommentMinLength();
        String comment = existing.getCommentText();
        if (StringUtils.isEmpty(comment))
        {
            throw new ServiceException("请填写评语后再提交");
        }
        // 口径为「评语不得少于 min 个字」，即恰好等于 min 也放行——
        // 与前端提示「评语（≥N 字）」及模块说明「评语 >= 50 字」一致。
        // 2026-11-16 修：原判定为 <=（必须多于 min，即 51 字起），前后端差一个字导致卡在边界。
        // min 取 0 或负数表示不设字数下限，此时仅保留上面的「必须填写」一条（甲方反馈「是否取消 50 字限制」的落地开关）。
        if (minChars > 0 && comment.trim().length() < minChars)
        {
            throw new ServiceException(StringUtils.format("评语不得少于 {} 个字，当前 {} 个字",
                    minChars, comment.trim().length()));
        }

        // 五维必须齐全，避免只评了部分维度就提交
        if (existing.getDims() == null || existing.getDims().size() != DIM_CODES.length)
        {
            throw new ServiceException(StringUtils.format("五维评分不完整，需依次给出 {} 个维度",
                    DIM_CODES.length));
        }

        Date now = DateUtils.getNowDate();
        EvalScore update = new EvalScore();
        update.setScoreId(scoreId);
        update.setScoreStatus(STATUS_SUBMITTED);
        update.setSubmitTime(now);
        update.setSignTime(now);
        // 署名兜底：前端未传则从专家档案带出，保证提交件上有名有单位
        if (StringUtils.isEmpty(existing.getSignName()) || StringUtils.isEmpty(existing.getSignOrg()))
        {
            EvalExpert expert = evalExpertService.selectExpertById(existing.getExpertId());
            if (expert != null)
            {
                if (StringUtils.isEmpty(existing.getSignName()))
                {
                    update.setSignName(expert.getExpertName());
                }
                if (StringUtils.isEmpty(existing.getSignOrg()))
                {
                    update.setSignOrg(expert.getOrgName());
                }
            }
        }
        int rows = scoreMapper.updateById(update);

        // 联动分配单：评分提交后任务状态置已提交，并写入提交时间
        evalReviewAssignService.markScoreSubmitted(existing.getAssignId(), now);

        EvalScore updated = selectScoreById(scoreId);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.SCORE_SUBMIT, BIZ_TYPE_SCORE,
                scoreId, buildBizCode(updated), existing, updated, false);
        log.info("专家评分已提交：scoreId={}, assignId={}, totalLevel={}", scoreId, existing.getAssignId(),
                existing.getTotalLevel());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteScoreById(Long scoreId)
    {
        EvalScore existing = selectScoreById(scoreId);
        if (existing == null)
        {
            throw new ServiceException("评分记录不存在");
        }
        if (!STATUS_DRAFT.equals(existing.getScoreStatus()))
        {
            throw new ServiceException("评分已提交，属于评审留痕，不允许删除");
        }
        assertOwnership(existing.getExpertId());

        // 先删明细再删主表，避免孤儿明细
        scoreDimMapper.delete(Wrappers.<EvalScoreDim>lambdaQuery().eq(EvalScoreDim::getScoreId, scoreId));
        int rows = scoreMapper.deleteById(scoreId);

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.SCORE_DELETE, BIZ_TYPE_SCORE,
                scoreId, buildBizCode(existing), existing, null, false);
        log.info("专家评分已删除（含五维明细）：scoreId={}", scoreId);
        return rows;
    }

    // ==================== 内部方法 ====================

    /**
     * 校验评审任务存在
     *
     * @param assignId 评审任务ID
     * @return 分配单
     */
    private EvalReviewAssign resolveAssign(Long assignId)
    {
        EvalReviewAssign assign = evalReviewAssignService.selectAssignById(assignId);
        if (assign == null)
        {
            throw new ServiceException("评审任务不存在，无法评分");
        }
        return assign;
    }

    /**
     * COI 前置校验
     *
     * 两件事：任务不能处于冲突锁定态；问卷必须已提交。
     * 「未申报就给分」是评审合规的硬伤，必须拦住。
     *
     * @param assign 分配单
     */
    private void checkCoiSubmitted(EvalReviewAssign assign)
    {
        if (ASSIGN_STATUS_COI_LOCKED.equals(assign.getAssignStatus()))
        {
            throw new ServiceException("该评审任务因利益冲突已锁定，不能评分，请等待重新分派");
        }
        EvalCoiSurvey survey = evalCoiSurveyService.selectSurveyByAssignId(assign.getAssignId());
        if (survey == null || survey.getSubmitTime() == null)
        {
            throw new ServiceException("请先完成 COI 利益冲突申报问卷的提交，再进入评分");
        }
        // 兜底：申报了回避、且任务 COI 状态仍为「命中回避」时不允许评分。
        // 注意不能只看 declare_avoid——问卷提交后它一直是 1，
        // 教务处做过人工豁免（coiStatus 已置 cleared）后必须放行，否则豁免白做。
        if (FLAG_YES.equals(survey.getDeclareAvoid()) && COI_HIT.equals(assign.getCoiStatus()))
        {
            throw new ServiceException("该专家已申报利益冲突回避，不能评分，请等待任务重派或教务处豁免");
        }
    }

    /**
     * 校验五维明细：齐全、维度合法、档位 1-5、无重复；量表版本须一致
     *
     * @param score 评分
     * @return 校验通过的明细（已归一化）
     */
    private List<EvalScoreDim> validateDims(EvalScore score)
    {
        List<EvalScoreDim> dims = score.getDims();
        if (dims == null || dims.isEmpty())
        {
            throw new ServiceException("请填写五维评分明细");
        }
        if (dims.size() != DIM_CODES.length)
        {
            throw new ServiceException(StringUtils.format("五维评分必须齐全，需 {} 个维度，当前 {} 个",
                    DIM_CODES.length, dims.size()));
        }

        Map<String, EvalScoreDim> indexed = new LinkedHashMap<>();
        String scaleVersion = null;
        for (EvalScoreDim dim : dims)
        {
            if (dim == null || StringUtils.isEmpty(dim.getDimCode()))
            {
                throw new ServiceException("评分维度编码不能为空");
            }
            if (sztbDictMapper.existsDictValue(SztbDictTypes.ABILITY_DIM, dim.getDimCode()) == null)
            {
                throw new ServiceException(StringUtils.format("评分维度非法：{}", dim.getDimCode()));
            }
            if (indexed.containsKey(dim.getDimCode()))
            {
                throw new ServiceException(StringUtils.format("评分维度重复：{}", dim.getDimCode()));
            }
            if (dim.getAnchorLevel() == null || dim.getAnchorLevel() < 1 || dim.getAnchorLevel() > 5)
            {
                throw new ServiceException(StringUtils.format("维度「{}」的档位必须是 1-5", dim.getDimCode()));
            }
            if (StringUtils.isEmpty(dim.getScaleVersion()))
            {
                throw new ServiceException("评分必须标注所使用的量表版本号");
            }
            if (scaleVersion == null)
            {
                scaleVersion = dim.getScaleVersion();
            }
            else if (!scaleVersion.equals(dim.getScaleVersion()))
            {
                throw new ServiceException("五个维度的量表版本必须一致");
            }
            indexed.put(dim.getDimCode(), dim);
        }

        // 按固定维度顺序返回，保证落库与展示顺序稳定
        List<EvalScoreDim> ordered = new ArrayList<>();
        for (String code : DIM_CODES)
        {
            EvalScoreDim dim = indexed.get(code);
            if (dim == null)
            {
                throw new ServiceException(StringUtils.format("缺少维度评分：{}", code));
            }
            ordered.add(dim);
        }
        return ordered;
    }

    /**
     * 按参数权重对五维加权，得到档位总分。
     *
     * <p>五维权重全部读 {@code eval_param_value} 的 {@code weights.*Dim} 项，代码里不留裸数字，
     * 便于教务处随时调权。
     *
     * <p>权重只做取值、不做校验，也不归一化：参数配错（含权重和不为 1）时就按配的值如实算。
     * 这样做是为了让「配错」暴露在结果里，而不是被程序悄悄缩放掩盖掉。
     *
     * @param dims 五维明细，顺序与 {@code DIM_CODES} 一致
     * @return 加权档位，保留 2 位小数
     */
    private BigDecimal weightedLevel(List<EvalScoreDim> dims)
    {
        BigDecimal weighted = BigDecimal.ZERO;
        for (int i = 0; i < dims.size(); i++)
        {
            BigDecimal weight = evalParamService.getDecimal(DIM_WEIGHT_KEYS[i], DEFAULT_DIM_WEIGHT);
            weighted = weighted.add(weight.multiply(new BigDecimal(dims.get(i).getAnchorLevel())));
        }
        return weighted.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * 重建五维明细：先按评分ID清空旧明细，再按入参顺序整批写入。
     *
     * @param scoreId 评分ID
     * @param dims 明细
     */
    private void replaceDims(Long scoreId, List<EvalScoreDim> dims)
    {
        scoreDimMapper.delete(Wrappers.<EvalScoreDim>lambdaQuery().eq(EvalScoreDim::getScoreId, scoreId));
        Date now = DateUtils.getNowDate();
        for (EvalScoreDim dim : dims)
        {
            dim.setId(null);
            dim.setScoreId(scoreId);
            dim.setCreateTime(now);
            scoreDimMapper.insert(dim);
        }
    }

    /**
     * 查询某评分下的五维明细
     *
     * @param scoreId 评分ID
     * @return 明细列表
     */
    private List<EvalScoreDim> selectDims(Long scoreId)
    {
        return scoreDimMapper.selectList(Wrappers.<EvalScoreDim>lambdaQuery()
                .eq(EvalScoreDim::getScoreId, scoreId)
                .orderByAsc(EvalScoreDim::getId));
    }

    /**
     * 写评分修改审计：以「改前 → 改后」两个快照留痕，便于后续对比。
     *
     * @param before 修改前的评分快照
     * @param scoreId 评分ID
     */
    private void writeEditAudit(EvalScore before, Long scoreId)
    {
        EvalScore after = selectScoreById(scoreId);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.SCORE_EDIT, BIZ_TYPE_SCORE, scoreId,
                buildBizCode(after), before, after, false);
    }

    /**
     * 拼接审计用的可读业务编码
     *
     * @param score 评分
     * @return 形如 assign=1/expert=2/3.40
     */
    private String buildBizCode(EvalScore score)
    {
        if (score == null)
        {
            return null;
        }
        return StringUtils.format("assign={}/expert={}/{}", score.getAssignId(), score.getExpertId(),
                score.getTotalLevel());
    }
    /**
     * 登录归属校验（专家端）：当前登录账号绑定的专家必须与记录归属专家一致。
     *
     * <p>管理端账号（admin / 教务处，未绑定 expert_account）放行，以便教务处集中处理专家数据。
     *
     * @param recordExpertId 记录归属的专家ID
     */
    private void assertOwnership(Long recordExpertId)
    {
        Long currentExpertId = evalExpertAccountService.selectExpertIdByUserId(
                com.ruoyi.common.utils.SecurityUtils.getUserId());
        if (currentExpertId == null)
        {
            return;
        }
        if (recordExpertId == null || !currentExpertId.equals(recordExpertId))
        {
            throw new ServiceException("只能操作本人名下的评审数据");
        }
    }

    @Override
    public int getCommentMinLength()
    {
        BigDecimal minLength = evalParamService.getDecimal(SztbParamKeys.SCORE_COMMENT_MIN_LENGTH,
                DEFAULT_COMMENT_MIN_LENGTH);
        return minLength == null ? 0 : minLength.intValue();
    }

}
