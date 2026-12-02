package com.ruoyi.sztb.expert.service.impl;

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
import com.ruoyi.sztb.expert.domain.entity.EvalCoiHit;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiBatchResultVo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiHitVo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiPendingVo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiSurveyVo;
import com.ruoyi.sztb.expert.mapper.EvalCoiHitMapper;
import com.ruoyi.sztb.expert.mapper.EvalCoiSurveyMapper;
import com.ruoyi.sztb.expert.service.IEvalCoiSurveyService;
import com.ruoyi.sztb.expert.service.IEvalReviewAssignService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import com.ruoyi.sztb.expert.service.IEvalExpertAccountService;
import lombok.extern.slf4j.Slf4j;

/**
 * COI 问卷服务实现
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalCoiSurveyServiceImpl implements IEvalCoiSurveyService
{

    /** 命中项编码：本校任职 */
    private static final String ITEM_GRADUATE = "graduate";

    /** 命中项编码：合作企业任职 */
    private static final String ITEM_ENTERPRISE = "enterprise";

    /** 命中项编码：近三年横向课题 */
    private static final String ITEM_PROJECT = "project";

    /** 命中项编码：师生关系 */
    private static final String ITEM_STUDENT = "student";

    /** 是 */
    private static final String FLAG_YES = "1";

    /** 否 */
    private static final String FLAG_NO = "0";

    /** COI 状态：命中回避 */
    private static final String COI_HIT = "hit";

    /** COI 状态：无冲突 */
    private static final String COI_CLEARED = "cleared";

    /** 分配状态：冲突锁定（专家申报回避后任务由此锁定，等待重派或豁免） */
    private static final String ASSIGN_STATUS_COI_LOCKED = "coi_locked";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_SURVEY = "eval_coi_survey";

    @Autowired
    private EvalCoiSurveyMapper surveyMapper;

    @Autowired
    private EvalCoiHitMapper hitMapper;

    @Autowired
    private IEvalReviewAssignService evalReviewAssignService;

    @Autowired
    private IEvalExpertAccountService evalExpertAccountService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    public List<EvalCoiSurvey> selectSurveyList(EvalCoiSurvey query)
    {
        EvalCoiSurvey condition = query == null ? new EvalCoiSurvey() : query;
        // 分页参数先摘下：下面的专家归属查询会顶替列表查询吃掉 PageHelper 的 ThreadLocal，
        // 列表 SQL 退化成全表——翻到第几页都返回同一批数据
        Page<?> pendingPage = PageSupport.detachPendingPage();
        // 专家端数据隔离：绑定专家账号的登录用户只能看到本人名下的 COI 问卷；管理端（未绑定）不受限
        Long currentExpertId = evalExpertAccountService.selectExpertIdByUserId(
                com.ruoyi.common.utils.SecurityUtils.getUserId());
        PageSupport.rearm(pendingPage);
        return surveyMapper.selectList(Wrappers.<EvalCoiSurvey>lambdaQuery()
                .eq(condition.getAssignId() != null, EvalCoiSurvey::getAssignId, condition.getAssignId())
                .eq(condition.getExpertId() != null, EvalCoiSurvey::getExpertId, condition.getExpertId())
                .eq(condition.getMajorId() != null, EvalCoiSurvey::getMajorId, condition.getMajorId())
                .eq(condition.getBatchId() != null, EvalCoiSurvey::getBatchId, condition.getBatchId())
                .eq(StringUtils.isNotEmpty(condition.getHitFlag()), EvalCoiSurvey::getHitFlag,
                        condition.getHitFlag())
                .eq(StringUtils.isNotEmpty(condition.getDeclareAvoid()), EvalCoiSurvey::getDeclareAvoid,
                        condition.getDeclareAvoid())
                .eq(currentExpertId != null, EvalCoiSurvey::getExpertId, currentExpertId)
                .orderByDesc(EvalCoiSurvey::getSurveyId));
    }

    @Override
    public EvalCoiSurvey selectSurveyById(Long surveyId)
    {
        if (surveyId == null)
        {
            return null;
        }
        EvalCoiSurvey survey = surveyMapper.selectById(surveyId);
        if (survey != null)
        {
            survey.setHits(selectHits(surveyId));
            // 详情同样做归属校验：列表已按专家收窄，详情若不过滤，专家凭 ID 仍可读他人 COI 申报
            assertOwnership(survey.getExpertId());
        }
        return survey;
    }

    @Override
    public EvalCoiSurvey selectSurveyByAssignId(Long assignId)
    {
        if (assignId == null)
        {
            return null;
        }
        EvalCoiSurvey survey = surveyMapper.selectOne(Wrappers.<EvalCoiSurvey>lambdaQuery()
                .eq(EvalCoiSurvey::getAssignId, assignId)
                .last("limit 1"));
        if (survey != null)
        {
            survey.setHits(selectHits(survey.getSurveyId()));
            // 与 selectSurveyById 同口径：按任务查问卷也要做归属校验，
            // 否则专家可枚举 assignId 读出他人 COI 申报（含命中明细、关联企业）
            assertOwnership(survey.getExpertId());
        }
        return survey;
    }

    @Override
    public void fillDisplayNames(List<EvalCoiSurveyVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        Set<Long> entIds = new HashSet<>();
        for (EvalCoiSurveyVo row : rows)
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
            // 命中明细里的企业ID一并收集，与问卷主体共用同一次企业名查询
            if (row.getHits() != null)
            {
                for (EvalCoiHitVo hit : row.getHits())
                {
                    if (hit.getMatchedEntId() != null)
                    {
                        entIds.add(hit.getMatchedEntId());
                    }
                }
            }
        }
        // 四次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> expertNames = orgNameService.expertNames(expertIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> entNames = orgNameService.enterpriseNames(entIds);
        for (EvalCoiSurveyVo row : rows)
        {
            row.setExpertName(expertNames.get(row.getExpertId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
            if (row.getHits() != null)
            {
                for (EvalCoiHitVo hit : row.getHits())
                {
                    hit.setMatchedEntName(entNames.get(hit.getMatchedEntId()));
                }
            }
        }
    }

    @Override
    public List<EvalCoiPendingVo> selectPendingList(Long expertId)
    {
        Long targetExpertId = expertId;
        if (targetExpertId == null)
        {
            targetExpertId = evalExpertAccountService.selectExpertIdByUserId(
                    com.ruoyi.common.utils.SecurityUtils.getUserId());
        }
        if (targetExpertId == null)
        {
            // 未绑定专家档案时无法推断「我的待办」，报错比返回空列表更不容易被误读成「没有待申报」
            throw new ServiceException("当前账号未绑定专家档案，无法查询待申报任务");
        }
        // 与单条详情同口径：专家端只能查本人，管理端（未绑定专家账号）放行
        assertOwnership(targetExpertId);

        List<EvalCoiPendingVo> rows = surveyMapper.selectPendingByExpert(targetExpertId);
        if (rows.isEmpty())
        {
            return rows;
        }
        Set<Long> batchIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        for (EvalCoiPendingVo row : rows)
        {
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
        }
        // 两次批量查询覆盖整份清单，与行数无关
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        for (EvalCoiPendingVo row : rows)
        {
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<EvalCoiBatchResultVo> batchDeclare(List<EvalCoiSurvey> surveys)
    {
        if (surveys == null || surveys.isEmpty())
        {
            throw new ServiceException("至少选择一条评审任务");
        }

        // 第一步：写库前把归属与四项校验一次性做全，避免写到一半才发现某条非法
        Map<Long, EvalCoiSurvey> byAssign = new LinkedHashMap<>();
        for (EvalCoiSurvey survey : surveys)
        {
            if (survey == null || survey.getAssignId() == null)
            {
                throw new ServiceException("评审任务ID不能为空");
            }
            if (byAssign.containsKey(survey.getAssignId()))
            {
                throw new ServiceException(
                        StringUtils.format("评审任务 {} 在同一批里重复提交", survey.getAssignId()));
            }
            EvalReviewAssign assign = resolveAssign(survey);
            assertOwnership(assign.getExpertId());
            validateItems(survey);
            byAssign.put(survey.getAssignId(), survey);
        }

        // 第二步：逐条建问卷 / 补草稿后提交——一任务一份问卷，各自锁定、各自写审计，
        // 证据链不因「批量」而合并；已提交过的任务按 skipped 返回而不是让整批失败
        List<EvalCoiBatchResultVo> results = new ArrayList<>();
        int submitted = 0;
        int skipped = 0;
        for (EvalCoiSurvey survey : byAssign.values())
        {
            // 先摘出 assignId：updateSurvey 会把归属字段（含 assignId）置空并拒绝写入，
            // 若在它之后再取，回包里的 assignId 会变成 null，前端对不上是哪条任务
            Long assignId = survey.getAssignId();
            EvalCoiSurvey existing = surveyMapper.selectOne(Wrappers.<EvalCoiSurvey>lambdaQuery()
                    .eq(EvalCoiSurvey::getAssignId, assignId)
                    .last("limit 1"));
            if (existing != null && existing.getSubmitTime() != null)
            {
                results.add(EvalCoiBatchResultVo.of(assignId, existing.getSurveyId(),
                        EvalCoiBatchResultVo.RESULT_SKIPPED, "该任务 COI 问卷已提交，跳过"));
                skipped++;
                continue;
            }

            Long surveyId;
            if (existing == null)
            {
                insertSurvey(survey);
                surveyId = survey.getSurveyId();
            }
            else
            {
                // 已有草稿：按草稿ID提交，未传的项由 updateSurvey 按原值补齐
                survey.setSurveyId(existing.getSurveyId());
                updateSurvey(survey);
                surveyId = existing.getSurveyId();
            }
            submitSurvey(surveyId);
            results.add(EvalCoiBatchResultVo.of(assignId, surveyId,
                    EvalCoiBatchResultVo.RESULT_SUBMITTED, "已提交"));
            submitted++;
        }
        log.info("COI 批量申报完成：共 {} 条，提交 {} 条，跳过 {} 条", results.size(), submitted, skipped);
        return results;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertSurvey(EvalCoiSurvey survey)
    {
        EvalReviewAssign assign = resolveAssign(survey);
        validateItems(survey);
        if (surveyMapper.countByAssign(survey.getAssignId(), null) > 0)
        {
            throw new ServiceException("该评审任务已有 COI 问卷，一份任务只能申报一次");
        }

        // 专家/专业/批次一律从分配单带出，避免与分配单对不上
        assertOwnership(assign.getExpertId());
        survey.setSurveyId(null);
        survey.setExpertId(assign.getExpertId());
        survey.setMajorId(assign.getMajorId());
        survey.setBatchId(assign.getBatchId());
        survey.setHitFlag(computeHitFlag(survey));
        if (StringUtils.isEmpty(survey.getDeclareAvoid()))
        {
            survey.setDeclareAvoid(FLAG_NO);
        }
        survey.setSubmitTime(null);

        int rows = surveyMapper.insert(survey);
        replaceHits(survey);

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.COI_SURVEY_ADD, BIZ_TYPE_SURVEY,
                survey.getSurveyId(), buildBizCode(survey), null, survey, false);
        log.info("COI 问卷已创建：surveyId={}, assignId={}, hitFlag={}", survey.getSurveyId(),
                survey.getAssignId(), survey.getHitFlag());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateSurvey(EvalCoiSurvey survey)
    {
        if (survey == null || survey.getSurveyId() == null)
        {
            throw new ServiceException("问卷ID不能为空");
        }
        EvalCoiSurvey existing = selectSurveyById(survey.getSurveyId());
        if (existing == null)
        {
            throw new ServiceException("COI 问卷不存在");
        }
        if (existing.getSubmitTime() != null)
        {
            throw new ServiceException("问卷已提交，不允许修改");
        }
        assertOwnership(existing.getExpertId());
        // 部分更新：四项强制，未传的按原值补齐后再校验
        if (StringUtils.isEmpty(survey.getQGraduate()))
        {
            survey.setQGraduate(existing.getQGraduate());
        }
        if (StringUtils.isEmpty(survey.getQEnterprise()))
        {
            survey.setQEnterprise(existing.getQEnterprise());
        }
        if (StringUtils.isEmpty(survey.getQProject()))
        {
            survey.setQProject(existing.getQProject());
        }
        if (StringUtils.isEmpty(survey.getQStudent()))
        {
            survey.setQStudent(existing.getQStudent());
        }
        if (StringUtils.isEmpty(survey.getDeclareAvoid()))
        {
            survey.setDeclareAvoid(existing.getDeclareAvoid());
        }
        validateItems(survey);

        // 归属字段与提交时间不接受修改
        survey.setAssignId(null);
        survey.setExpertId(null);
        survey.setMajorId(null);
        survey.setBatchId(null);
        survey.setSubmitTime(null);
        survey.setHitFlag(computeHitFlag(survey));

        int rows = surveyMapper.updateById(survey);
        replaceHits(survey);

        EvalCoiSurvey updated = selectSurveyById(survey.getSurveyId());
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.COI_SURVEY_EDIT, BIZ_TYPE_SURVEY,
                survey.getSurveyId(), buildBizCode(updated), existing, updated, false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int submitSurvey(Long surveyId)
    {
        EvalCoiSurvey existing = selectSurveyById(surveyId);
        if (existing == null)
        {
            throw new ServiceException("COI 问卷不存在");
        }
        if (existing.getSubmitTime() != null)
        {
            throw new ServiceException("问卷已提交，请勿重复提交");
        }
        assertOwnership(existing.getExpertId());
        validateItems(existing);

        Date now = DateUtils.getNowDate();
        EvalCoiSurvey update = new EvalCoiSurvey();
        update.setSurveyId(surveyId);
        update.setSubmitTime(now);
        update.setHitFlag(computeHitFlag(existing));
        int rows = surveyMapper.updateById(update);

        // 联动分配单：命中记 hit、未命中记 cleared。
        // 触发锁定/换人的口径（2026-11-18 修）：主动申报回避，或三项实质冲突命中——
        // 「本校任职」刻意不触发，见 needsAvoidByHit 的说明。
        String coiStatus = FLAG_YES.equals(update.getHitFlag()) ? COI_HIT : COI_CLEARED;
        boolean avoid = FLAG_YES.equals(existing.getDeclareAvoid()) || needsAvoidByHit(existing);
        String assignStatus = avoid ? ASSIGN_STATUS_COI_LOCKED : null;
        evalReviewAssignService.syncCoiState(existing.getAssignId(), coiStatus, assignStatus);

        // 测试清单第 6 条「有回避直接更换专家」：锁定之后立刻尝试自动换人。
        // 换得动就换（旧单 re_assigned、新单 assigned），换不动就留在 coi_locked 等教务处处置——
        // 判断条件都在 reassignAfterCoiAvoid 内部，这里只负责触发。
        if (avoid)
        {
            Long newAssignId = evalReviewAssignService.reassignAfterCoiAvoid(existing.getAssignId(),
                    "专家申报 COI 回避，系统自动更换评审专家");
            if (newAssignId != null)
            {
                log.info("COI 申报回避已自动更换专家：surveyId={}，旧 assignId={}，新 assignId={}", surveyId,
                        existing.getAssignId(), newAssignId);
            }
        }

        EvalCoiSurvey updated = selectSurveyById(surveyId);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.COI_SURVEY_SUBMIT, BIZ_TYPE_SURVEY,
                surveyId, buildBizCode(updated), existing, updated, FLAG_YES.equals(update.getHitFlag()));
        log.info("COI 问卷已提交：surveyId={}, hitFlag={}, 分配单 COI 状态同步为 {}",
                surveyId, update.getHitFlag(), coiStatus);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteSurveyById(Long surveyId)
    {
        EvalCoiSurvey existing = selectSurveyById(surveyId);
        if (existing == null)
        {
            throw new ServiceException("COI 问卷不存在");
        }
        if (existing.getSubmitTime() != null)
        {
            throw new ServiceException("问卷已提交，属于评审留痕，不允许删除");
        }
        assertOwnership(existing.getExpertId());

        // 先删明细再删主表，避免留下孤儿明细
        hitMapper.delete(Wrappers.<EvalCoiHit>lambdaQuery().eq(EvalCoiHit::getSurveyId, surveyId));
        int rows = surveyMapper.deleteById(surveyId);

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.COI_SURVEY_DELETE, BIZ_TYPE_SURVEY,
                surveyId, buildBizCode(existing), existing, null, false);
        log.info("COI 问卷已删除（含命中明细）：surveyId={}", surveyId);
        return rows;
    }

    // ==================== 内部方法 ====================

    /**
     * 校验评审任务存在并返回（专家/专业/批次以分配单为准）
     *
     * @param survey 问卷
     * @return 对应的分配单
     */
    private EvalReviewAssign resolveAssign(EvalCoiSurvey survey)
    {
        if (survey == null || survey.getAssignId() == null)
        {
            throw new ServiceException("评审任务ID不能为空");
        }
        EvalReviewAssign assign = evalReviewAssignService.selectAssignById(survey.getAssignId());
        if (assign == null)
        {
            throw new ServiceException("评审任务不存在，无法申报 COI 问卷");
        }
        return assign;
    }

    /**
     * 四项强制校验：必须都是 0 或 1，不允许留空
     *
     * 留空会被数据库默认值悄悄补成 0（= 无冲突），属于静默放行，必须拦住。
     *
     * @param survey 问卷
     */
    private void validateItems(EvalCoiSurvey survey)
    {
        checkItem("本校任职", survey.getQGraduate());
        checkItem("合作企业任职", survey.getQEnterprise());
        checkItem("近三年横向课题", survey.getQProject());
        checkItem("师生关系", survey.getQStudent());
    }

    /**
     * 单个申报项取值校验
     *
     * @param label 中文名
     * @param value 取值
     */
    private void checkItem(String label, String value)
    {
        if (!FLAG_YES.equals(value) && !FLAG_NO.equals(value))
        {
            throw new ServiceException(StringUtils.format("COI 申报项「{}」必须明确选择是或否", label));
        }
    }

    /**
     * 由四项推导命中标志
     *
     * @param survey 问卷
     * @return 1 命中 / 0 未命中
     */
    private String computeHitFlag(EvalCoiSurvey survey)
    {
        boolean hit = FLAG_YES.equals(survey.getQGraduate()) || FLAG_YES.equals(survey.getQEnterprise())
                || FLAG_YES.equals(survey.getQProject()) || FLAG_YES.equals(survey.getQStudent());
        return hit ? FLAG_YES : FLAG_NO;
    }

    /**
     * 命中项中「必须回避」的部分：合作企业 / 横向课题 / 师生关系
     *
     * <p>2026-11-18 补：在此之前，锁定任务与自动换人只认专家手点的「申报回避」开关，
     * 四项答案只用于算 hit_flag 与留痕——专家一路答「是」但不点开关，任务照旧留在他名下，
     * 命中形同虚设，也对不上甲方「但凡存在需要回避的专业直接更换专家」的要求。
     * 现改为这三项任一为「是」即等同申报回避（锁任务 + 触发换人）。
     *
     * <p><b>「本校任职」刻意不计入触发条件</b>：该问原文是「您是否曾在该校（含本学院）毕业或任职」，
     * 本校教师几乎全部要答「是」；若据此触发回避，一个批次的评审专家会被整体换空，评审直接瘫痪。
     * 该项仍计入 {@link #computeHitFlag}（留痕、统计、材料提示口径不变），只是不驱动换人。
     *
     * @param survey 问卷
     * @return true 表示须按申报回避处理
     */
    private boolean needsAvoidByHit(EvalCoiSurvey survey)
    {
        return FLAG_YES.equals(survey.getQEnterprise()) || FLAG_YES.equals(survey.getQProject())
                || FLAG_YES.equals(survey.getQStudent());
    }

    /**
     * 重建命中明细：为每个「是」的项写一条明细
     *
     * 明细说明取前端传入的同项明细，未传则留空——保证明细表与问卷四项始终一致。
     *
     * @param survey 问卷
     */
    private void replaceHits(EvalCoiSurvey survey)
    {
        Long surveyId = survey.getSurveyId();
        hitMapper.delete(Wrappers.<EvalCoiHit>lambdaQuery().eq(EvalCoiHit::getSurveyId, surveyId));

        Map<String, EvalCoiHit> provided = new LinkedHashMap<>();
        if (survey.getHits() != null)
        {
            for (EvalCoiHit hit : survey.getHits())
            {
                if (hit != null && StringUtils.isNotEmpty(hit.getItemCode()))
                {
                    provided.put(hit.getItemCode(), hit);
                }
            }
        }

        List<EvalCoiHit> toInsert = new ArrayList<>();
        collectHit(toInsert, provided, ITEM_GRADUATE, survey.getQGraduate(), surveyId);
        collectHit(toInsert, provided, ITEM_ENTERPRISE, survey.getQEnterprise(), surveyId);
        collectHit(toInsert, provided, ITEM_PROJECT, survey.getQProject(), surveyId);
        collectHit(toInsert, provided, ITEM_STUDENT, survey.getQStudent(), surveyId);

        Date now = DateUtils.getNowDate();
        for (EvalCoiHit hit : toInsert)
        {
            hit.setId(null);
            hit.setSurveyId(surveyId);
            hit.setCreateTime(now);
            hitMapper.insert(hit);
        }
        // 回填给前端，省一次查询
        survey.setHits(toInsert);
    }

    /**
     * 若某项为「是」，则收集一条命中明细
     *
     * @param collector 收集容器
     * @param provided 前端传入的明细（按项编码索引）
     * @param itemCode 项编码
     * @param itemValue 项取值
     * @param surveyId 问卷ID
     */
    private void collectHit(List<EvalCoiHit> collector, Map<String, EvalCoiHit> provided, String itemCode,
            String itemValue, Long surveyId)
    {
        if (!FLAG_YES.equals(itemValue))
        {
            return;
        }
        EvalCoiHit source = provided.get(itemCode);
        EvalCoiHit hit = new EvalCoiHit();
        hit.setSurveyId(surveyId);
        hit.setItemCode(itemCode);
        if (source != null)
        {
            hit.setDetailText(source.getDetailText());
            hit.setMatchedEntId(source.getMatchedEntId());
        }
        collector.add(hit);
    }

    /**
     * 查询某问卷的命中明细
     *
     * @param surveyId 问卷ID
     * @return 明细列表
     */
    private List<EvalCoiHit> selectHits(Long surveyId)
    {
        return hitMapper.selectList(Wrappers.<EvalCoiHit>lambdaQuery()
                .eq(EvalCoiHit::getSurveyId, surveyId)
                .orderByAsc(EvalCoiHit::getId));
    }

    /**
     * 拼接审计用的可读业务编码
     *
     * @param survey 问卷
     * @return 形如 assign=1/expert=2/hit=1
     */
    private String buildBizCode(EvalCoiSurvey survey)
    {
        if (survey == null)
        {
            return null;
        }
        return StringUtils.format("assign={}/expert={}/hit={}", survey.getAssignId(), survey.getExpertId(),
                survey.getHitFlag());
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

}
