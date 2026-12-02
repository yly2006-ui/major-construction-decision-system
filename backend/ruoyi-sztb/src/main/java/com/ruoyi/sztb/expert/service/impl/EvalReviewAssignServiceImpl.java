package com.ruoyi.sztb.expert.service.impl;

import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.pagehelper.Page;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalConflictLog;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignOptionVo;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignVo;
import com.ruoyi.sztb.expert.mapper.EvalCoiSurveyMapper;
import com.ruoyi.sztb.expert.mapper.EvalConflictLogMapper;
import com.ruoyi.sztb.expert.mapper.EvalReviewAssignMapper;
import com.ruoyi.sztb.expert.mapper.EvalScoreMapper;
import com.ruoyi.sztb.expert.service.IEvalExpertAccountService;
import com.ruoyi.sztb.expert.service.IEvalExpertService;
import com.ruoyi.sztb.expert.service.IEvalReviewAssignService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 评审任务分配服务实现
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalReviewAssignServiceImpl implements IEvalReviewAssignService
{

    /** 默认分配状态：待接收 */
    private static final String STATUS_ASSIGNED = "assigned";

    /** 分配状态：已提交（评分提交后由 markScoreSubmitted 联动写入） */
    private static final String STATUS_SUBMITTED = "submitted";

    /** 分配状态：已撤销（专家不再需要评分，任务退出终评汇总；字典 eval_assign_status 于 2026-11-01 新增该值） */
    private static final String STATUS_CANCELLED = "cancelled";

    /** 默认 COI 状态：未申报 */
    private static final String COI_UNFILLED = "unfilled";

    /** 默认轮次 */
    private static final int ROUND_DEFAULT = 1;

    /** COI 回避自动重派时，若原截止时间已过期，给新专家的默认评分天数 */
    private static final int REASSIGN_DEADLINE_DAYS = 7;

    /** 默认终评标记：是 */
    private static final String FINAL_FLAG_YES = "1";

    /** 终评标记：否（设计稿 schema-v1.2.sql:876「重派/锁定后旧任务置0」） */
    private static final String FINAL_FLAG_NO = "0";

    /** 分配状态：冲突锁定 —— 旧任务退出专家均分汇总 */
    private static final String ASSIGN_STATUS_COI_LOCKED = "coi_locked";

    /** 分配状态：已重派 —— 旧任务退出专家均分汇总 */
    private static final String ASSIGN_STATUS_RE_ASSIGNED = "re_assigned";

    /** 分配状态：已接收 —— 人工豁免后恢复，重新计入汇总 */
    private static final String ASSIGN_STATUS_ACCEPTED = "accepted";

    /** 默认材料不全标记：否 */
    private static final String MATERIAL_INCOMPLETE_NO = "0";

    /** 分配编码前缀 */
    private static final String CODE_PREFIX = "RA-";

    /** 自动生成编码时的最大尝试次数 */
    private static final int CODE_GENERATE_MAX_TRY = 1000000;

    /** 自动编码撞 uk_ra_code 唯一键时的换号重试上限（并发生成会同号互撞，靠重试兜底） */
    private static final int CODE_INSERT_MAX_RETRY = 50;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_ASSIGN = "eval_review_assign";

    @Autowired
    private EvalReviewAssignMapper assignMapper;

    @Autowired
    private EvalScoreMapper scoreMapper;

    @Autowired
    private EvalCoiSurveyMapper surveyMapper;

    @Autowired
    private EvalConflictLogMapper conflictLogMapper;

    @Autowired
    private IEvalExpertService evalExpertService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalExpertAccountService evalExpertAccountService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    public List<EvalReviewAssign> selectAssignList(EvalReviewAssign query)
    {
        EvalReviewAssign condition = query == null ? new EvalReviewAssign() : query;
        // 分页参数先摘下：下面的专家归属查询会顶替列表查询吃掉 PageHelper 的 ThreadLocal，
        // 列表 SQL 退化成全表——翻到第几页都返回同一批数据
        Page<?> pendingPage = PageSupport.detachPendingPage();
        // 专家端数据隔离：绑定专家账号的登录用户只能看到本人名下的分配单；管理端（未绑定）不受限
        Long currentExpertId = evalExpertAccountService.selectExpertIdByUserId(SecurityUtils.getUserId());
        PageSupport.rearm(pendingPage);
        return assignMapper.selectList(Wrappers.<EvalReviewAssign>lambdaQuery()
                .eq(condition.getBatchId() != null, EvalReviewAssign::getBatchId, condition.getBatchId())
                .eq(condition.getSubmissionId() != null, EvalReviewAssign::getSubmissionId,
                        condition.getSubmissionId())
                .eq(condition.getMajorId() != null, EvalReviewAssign::getMajorId, condition.getMajorId())
                .eq(condition.getCollegeId() != null, EvalReviewAssign::getCollegeId, condition.getCollegeId())
                .eq(condition.getExpertId() != null, EvalReviewAssign::getExpertId, condition.getExpertId())
                .eq(condition.getRoundNo() != null, EvalReviewAssign::getRoundNo, condition.getRoundNo())
                .eq(StringUtils.isNotEmpty(condition.getAssignStatus()), EvalReviewAssign::getAssignStatus,
                        condition.getAssignStatus())
                .eq(StringUtils.isNotEmpty(condition.getCoiStatus()), EvalReviewAssign::getCoiStatus,
                        condition.getCoiStatus())
                .eq(StringUtils.isNotEmpty(condition.getIsFinalFlag()), EvalReviewAssign::getIsFinalFlag,
                        condition.getIsFinalFlag())
                .like(StringUtils.isNotEmpty(condition.getAssignCode()), EvalReviewAssign::getAssignCode,
                        condition.getAssignCode())
                .eq(currentExpertId != null, EvalReviewAssign::getExpertId, currentExpertId)
                .orderByDesc(EvalReviewAssign::getAssignId));
    }

    @Override
    public EvalReviewAssign selectAssignById(Long assignId)
    {
        if (assignId == null)
        {
            return null;
        }
        EvalReviewAssign assign = assignMapper.selectById(assignId);
        if (assign != null)
        {
            // 详情同样做归属校验：列表已按专家收窄，详情若不过滤，专家凭 ID 仍可读他人分配单
            assertOwnership(assign.getExpertId());
        }
        return assign;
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
    public void fillDisplayNames(List<EvalReviewAssignVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (EvalReviewAssignVo row : rows)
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
            if (row.getCollegeId() != null)
            {
                collegeIds.add(row.getCollegeId());
            }
            if (row.getAssignUserId() != null)
            {
                userIds.add(row.getAssignUserId());
            }
        }
        // 五次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> expertNames = orgNameService.expertNames(expertIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> collegeNames = orgNameService.collegeNames(collegeIds);
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        for (EvalReviewAssignVo row : rows)
        {
            row.setExpertName(expertNames.get(row.getExpertId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setCollegeName(collegeNames.get(row.getCollegeId()));
            row.setAssignUserName(userNames.get(row.getAssignUserId()));
        }

        // 富化评分总分列与冲突原因 tooltip：一次收集全部 assignId，两次批量查询搞定
        Set<Long> assignIds = new HashSet<>();
        for (EvalReviewAssignVo row : rows)
        {
            if (row.getAssignId() != null)
            {
                assignIds.add(row.getAssignId());
            }
        }
        if (assignIds.isEmpty())
        {
            return;
        }
        Map<Long, java.math.BigDecimal> scoreByAssign = new LinkedHashMap<>();
        for (EvalScore s : scoreMapper.selectList(Wrappers.<EvalScore>lambdaQuery()
                .select(EvalScore::getAssignId, EvalScore::getTotalLevel)
                .in(EvalScore::getAssignId, assignIds)))
        {
            if (s.getAssignId() != null)
            {
                scoreByAssign.putIfAbsent(s.getAssignId(), s.getTotalLevel());
            }
        }
        Map<Long, EvalConflictLog> logByAssign = new LinkedHashMap<>();
        for (EvalConflictLog c : conflictLogMapper.selectList(Wrappers.<EvalConflictLog>lambdaQuery()
                .in(EvalConflictLog::getAssignId, assignIds)
                .orderByDesc(EvalConflictLog::getId)))
        {
            logByAssign.putIfAbsent(c.getAssignId(), c);
        }
        for (EvalReviewAssignVo row : rows)
        {
            row.setScoreOverall(scoreByAssign.get(row.getAssignId()));
            EvalConflictLog c = logByAssign.get(row.getAssignId());
            if (c != null && StringUtils.isNotEmpty(c.getConflictEntName()))
            {
                row.setConflictReason("关联企业：" + c.getConflictEntName());
            }
        }
    }

    @Override
    public List<EvalReviewAssignOptionVo> selectCoiCandidates(Long batchId, Long expertId, boolean includeSurveyed)
    {
        // 专家端强制收窄：绑定了专家的登录用户只出本人名下的任务。
        // 前端传的 expertId 在这里被覆盖掉，是为了让「选了别人的任务」根本选不到——
        // 写路径（insertSurvey → assertOwnership）本来就会拒，提前在候选里掐掉，
        // 用户看到的是「列表里没有」，而不是「提交后报错」。
        Long currentExpertId = evalExpertAccountService.selectExpertIdByUserId(SecurityUtils.getUserId());
        Long effectiveExpertId = currentExpertId != null ? currentExpertId : expertId;

        List<EvalReviewAssignOptionVo> options = assignMapper.selectCoiCandidates(batchId, effectiveExpertId,
                includeSurveyed);
        fillOptionNames(options);
        return options;
    }

    /**
     * 为下拉候选批量补齐展示名称（专家 / 批次 / 专业 / 学院）
     *
     * <p>与 {@link #fillDisplayNames(List)} 同一姿势：把这一页出现过的 ID 去重后四次批量取回，
     * 与行数无关，<b>不逐行查库</b>。不复用那个方法是因为它吃的是分配单 Vo（字段多、还顺带查
     * 评分与冲突日志），下拉用不上，硬套会白查两张表。
     *
     * @param options 已查出的候选行（原地回填名称）
     */
    private void fillOptionNames(List<EvalReviewAssignOptionVo> options)
    {
        if (options == null || options.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        for (EvalReviewAssignOptionVo option : options)
        {
            if (option.getExpertId() != null)
            {
                expertIds.add(option.getExpertId());
            }
            if (option.getBatchId() != null)
            {
                batchIds.add(option.getBatchId());
            }
            if (option.getMajorId() != null)
            {
                majorIds.add(option.getMajorId());
            }
            if (option.getCollegeId() != null)
            {
                collegeIds.add(option.getCollegeId());
            }
        }
        Map<Long, String> expertNames = orgNameService.expertNames(expertIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> collegeNames = orgNameService.collegeNames(collegeIds);
        for (EvalReviewAssignOptionVo option : options)
        {
            option.setExpertName(expertNames.get(option.getExpertId()));
            option.setBatchName(batchNames.get(option.getBatchId()));
            option.setMajorName(majorNames.get(option.getMajorId()));
            option.setCollegeName(collegeNames.get(option.getCollegeId()));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertAssign(EvalReviewAssign assign)
    {
        // 分配人与分配时间由服务端记录，不接受前端传值。
        // 注意必须放在校验**之前**：否则「截止时间不能早于分配时间」这条
        // 会因 assignTime 尚为空而被跳过（实测踩过）。
        assign.setAssignUserId(SecurityUtils.getUserId());
        assign.setAssignTime(DateUtils.getNowDate());
        normalizeAndValidate(assign, null);

        String assignCode = StringUtils.trim(assign.getAssignCode());
        boolean manualCode = StringUtils.isNotEmpty(assignCode);
        if (manualCode)
        {
            if (assignMapper.countByCode(assignCode) > 0)
            {
                throw new ServiceException(StringUtils.format("分配编码已存在：{}", assignCode));
            }
            assign.setAssignCode(assignCode);
        }
        else
        {
            assign.setAssignCode(generateAssignCode());
        }

        if (countSameAssign(assign.getBatchId(), assign.getMajorId(), assign.getExpertId(), assign.getRoundNo(),
                null) > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该批次下专家 {} 对专业 {} 第 {} 轮已有分配单，请勿重复分配",
                    assign.getExpertId(), assign.getMajorId(), assign.getRoundNo()));
        }

        assign.setAssignId(null);
        if (StringUtils.isEmpty(assign.getAssignStatus()))
        {
            assign.setAssignStatus(STATUS_ASSIGNED);
        }
        if (StringUtils.isEmpty(assign.getCoiStatus()))
        {
            assign.setCoiStatus(COI_UNFILLED);
        }
        if (assign.getRoundNo() == null)
        {
            assign.setRoundNo(ROUND_DEFAULT);
        }
        if (StringUtils.isEmpty(assign.getIsFinalFlag()))
        {
            assign.setIsFinalFlag(FINAL_FLAG_YES);
        }
        if (StringUtils.isEmpty(assign.getMaterialIncompleteFlag()))
        {
            assign.setMaterialIncompleteFlag(MATERIAL_INCOMPLETE_NO);
        }

        int rows = insertAssignRow(assign, manualCode);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.ASSIGN_ADD, BIZ_TYPE_ASSIGN,
                assign.getAssignId(), assign.getAssignCode(), null, assign, false);
        log.info("评审任务已分配：assignId={}, code={}, expertId={}, majorId={}, round={}",
                assign.getAssignId(), assign.getAssignCode(), assign.getExpertId(), assign.getMajorId(),
                assign.getRoundNo());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateAssign(EvalReviewAssign assign)
    {
        if (assign == null || assign.getAssignId() == null)
        {
            throw new ServiceException("分配ID不能为空");
        }
        EvalReviewAssign existing = selectAssignById(assign.getAssignId());
        if (existing == null)
        {
            throw new ServiceException("评审任务分配不存在");
        }
        if (StringUtils.isNotEmpty(assign.getAssignCode())
                && !assign.getAssignCode().equals(existing.getAssignCode()))
        {
            throw new ServiceException("分配编码不允许修改，如需变更请重新分配");
        }
        // 部分更新：把校验必需字段按原值补齐后再校验
        assign.setAssignCode(existing.getAssignCode());
        if (assign.getBatchId() == null)
        {
            assign.setBatchId(existing.getBatchId());
        }
        if (assign.getSubmissionId() == null)
        {
            assign.setSubmissionId(existing.getSubmissionId());
        }
        if (assign.getMajorId() == null)
        {
            assign.setMajorId(existing.getMajorId());
        }
        if (assign.getExpertId() == null)
        {
            assign.setExpertId(existing.getExpertId());
        }
        if (assign.getRoundNo() == null)
        {
            assign.setRoundNo(existing.getRoundNo());
        }
        if (StringUtils.isEmpty(assign.getAssignStatus()))
        {
            assign.setAssignStatus(existing.getAssignStatus());
        }
        if (StringUtils.isEmpty(assign.getCoiStatus()))
        {
            assign.setCoiStatus(existing.getCoiStatus());
        }
        // 归属字段变更闸门：已挂 COI 问卷或评分的分配单禁止转移归属（批次/提报册/专业/专家），
        // 否则问卷与评分会和分配单脱钩（评审记录指向被换掉的专家或册子）。无引用时允许改
        // ——"派错了改一下"是合理业务动作。
        boolean ownershipChanged = !java.util.Objects.equals(assign.getBatchId(), existing.getBatchId())
                || !java.util.Objects.equals(assign.getSubmissionId(), existing.getSubmissionId())
                || !java.util.Objects.equals(assign.getMajorId(), existing.getMajorId())
                || !java.util.Objects.equals(assign.getExpertId(), existing.getExpertId());
        if (ownershipChanged)
        {
            long refCount = scoreMapper.selectCount(Wrappers.<EvalScore>lambdaQuery()
                    .eq(EvalScore::getAssignId, assign.getAssignId()))
                    + surveyMapper.selectCount(Wrappers.<EvalCoiSurvey>lambdaQuery()
                    .eq(EvalCoiSurvey::getAssignId, assign.getAssignId()));
            if (refCount > 0)
            {
                throw new ServiceException(
                        "该分配单下已存在 COI 问卷或评分，不能变更归属（批次/提报册/专业/专家）；如需调整请先删除相关问卷与评分");
            }
        }
        // 分配人与分配时间不接受修改
        assign.setAssignUserId(null);
        assign.setAssignTime(null);
        normalizeAndValidate(assign, existing.getAssignTime());

        if (countSameAssign(assign.getBatchId(), assign.getMajorId(), assign.getExpertId(), assign.getRoundNo(),
                assign.getAssignId()) > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该批次下专家 {} 对专业 {} 第 {} 轮已有分配单，不能改成重复的组合",
                    assign.getExpertId(), assign.getMajorId(), assign.getRoundNo()));
        }

        int rows = assignMapper.updateById(assign);
        EvalReviewAssign updated = selectAssignById(assign.getAssignId());
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.ASSIGN_EDIT, BIZ_TYPE_ASSIGN,
                assign.getAssignId(), existing.getAssignCode(), existing, updated, false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAssignById(Long assignId)
    {
        EvalReviewAssign existing = selectAssignById(assignId);
        if (existing == null)
        {
            throw new ServiceException("评审任务分配不存在");
        }

        // 防孤儿：COI 问卷 / 冲突日志 / 评分都挂在分配单下，有引用就不能删
        long coiCount = assignMapper.countCoiSurvey(assignId);
        long conflictCount = assignMapper.countConflictLog(assignId);
        long scoreCount = assignMapper.countScore(assignId);
        if (coiCount > 0 || conflictCount > 0 || scoreCount > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该分配单已被引用（COI 问卷 {} 条、冲突日志 {} 条、评分 {} 条），不允许删除；"
                            + "如需终止评审请改分配状态（如冲突锁定 / 已重派）",
                    coiCount, conflictCount, scoreCount));
        }

        int rows = assignMapper.deleteById(assignId);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.ASSIGN_DELETE, BIZ_TYPE_ASSIGN,
                assignId, existing.getAssignCode(), existing, null, false);
        log.info("评审任务分配已删除：assignId={}, code={}", assignId, existing.getAssignCode());
        return rows;
    }

    // ==================== 内部方法 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int markScoreSubmitted(Long assignId, Date submitTime)
    {
        if (assignId == null)
        {
            throw new ServiceException("分配ID不能为空");
        }
        EvalReviewAssign existing = selectAssignById(assignId);
        if (existing == null)
        {
            throw new ServiceException("评审任务分配不存在");
        }
        Date effectiveTime = submitTime == null ? DateUtils.getNowDate() : submitTime;

        EvalReviewAssign update = new EvalReviewAssign();
        update.setAssignId(assignId);
        update.setAssignStatus(STATUS_SUBMITTED);
        update.setSubmitTime(effectiveTime);
        int rows = assignMapper.updateById(update);

        EvalReviewAssign updated = selectAssignById(assignId);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.ASSIGN_SCORE_SUBMIT, BIZ_TYPE_ASSIGN,
                assignId, updated == null ? null : updated.getAssignCode(), existing, updated, false);
        log.info("评分提交已回写分配单：assignId={}, assignStatus={}", assignId, STATUS_SUBMITTED);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int cancelAssign(Long assignId, String reason)
    {
        if (assignId == null)
        {
            throw new ServiceException("分配ID不能为空");
        }
        if (StringUtils.isEmpty(reason) || StringUtils.isBlank(reason))
        {
            throw new ServiceException("撤销理由不能为空");
        }
        EvalReviewAssign existing = selectAssignById(assignId);
        if (existing == null)
        {
            throw new ServiceException("评审任务分配不存在");
        }
        if (STATUS_CANCELLED.equals(existing.getAssignStatus()))
        {
            throw new ServiceException("该评审任务已撤销，无需重复操作");
        }
        // 已提交评分的任务不能撤销：分已经产生，撤销会让「已评」变「未评」而评分记录仍留在库里，
        // 两边对不上。这类场景要作废分数应走「重派」（re_assigned 同样把 is_final_flag 置 0）。
        if (STATUS_SUBMITTED.equals(existing.getAssignStatus()))
        {
            throw new ServiceException("该专家已提交评分，不能撤销；如需作废其评分请走「重派」流程");
        }

        EvalReviewAssign update = new EvalReviewAssign();
        update.setAssignId(assignId);
        update.setAssignStatus(STATUS_CANCELLED);
        // 关键一步：退出终评汇总。不置 0 的话，「生成审定」的未提交任务校验仍会把它算进来，
        // 撤销就白做了（这是本功能与重派/COI 锁定共用同一套机制的地方）。
        update.setIsFinalFlag(FINAL_FLAG_NO);
        int rows = assignMapper.updateById(update);

        EvalReviewAssign updated = selectAssignById(assignId);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.ASSIGN_CANCEL, BIZ_TYPE_ASSIGN,
                assignId, existing.getAssignCode(), existing, updated, true);
        log.warn("评审任务已撤销：assignId={}, code={}, 原状态={}, reason={}", assignId,
                existing.getAssignCode(), existing.getAssignStatus(), reason);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int syncCoiState(Long assignId, String coiStatus, String assignStatus)
    {
        if (assignId == null)
        {
            throw new ServiceException("分配ID不能为空");
        }
        if (StringUtils.isNotEmpty(coiStatus)
                && sztbDictMapper.existsDictValue(SztbDictTypes.COI_STATUS, coiStatus) == null)
        {
            throw new ServiceException(StringUtils.format("COI 状态非法：{}", coiStatus));
        }
        if (StringUtils.isNotEmpty(assignStatus)
                && sztbDictMapper.existsDictValue(SztbDictTypes.ASSIGN_STATUS, assignStatus) == null)
        {
            throw new ServiceException(StringUtils.format("分配状态非法：{}", assignStatus));
        }
        EvalReviewAssign existing = selectAssignById(assignId);
        if (existing == null)
        {
            throw new ServiceException("评审任务分配不存在");
        }
        boolean coiChanged = StringUtils.isNotEmpty(coiStatus) && !coiStatus.equals(existing.getCoiStatus());
        boolean statusChanged = StringUtils.isNotEmpty(assignStatus)
                && !assignStatus.equals(existing.getAssignStatus());
        if (!coiChanged && !statusChanged)
        {
            return 0;
        }

        EvalReviewAssign update = new EvalReviewAssign();
        update.setAssignId(assignId);
        if (coiChanged)
        {
            update.setCoiStatus(coiStatus);
        }
        if (statusChanged)
        {
            update.setAssignStatus(assignStatus);
            // 设计稿 schema-v1.2.sql:876 —— is_final_flag 注释为「是否计入汇总（重派/锁定后旧任务置0）」，
            // 且 eval_verdict.expert_avg_level 注明「仅计 is_final_flag=1 的任务」。
            // 此前只改 assign_status、不置本标记，导致：专家先评完分、事后被登记冲突锁定时，
            // 旧任务的分仍留在专家均分里（人数与均分都被多算）。
            // 豁免恢复到 accepted 时重新置 1，否则豁免后专家补评的分永远进不了汇总。
            if (ASSIGN_STATUS_COI_LOCKED.equals(assignStatus)
                    || ASSIGN_STATUS_RE_ASSIGNED.equals(assignStatus))
            {
                update.setIsFinalFlag(FINAL_FLAG_NO);
            }
            else if (ASSIGN_STATUS_ACCEPTED.equals(assignStatus))
            {
                update.setIsFinalFlag(FINAL_FLAG_YES);
            }
        }
        int rows = assignMapper.updateById(update);

        EvalReviewAssign updated = selectAssignById(assignId);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.ASSIGN_COI_SYNC, BIZ_TYPE_ASSIGN,
                assignId, existing.getAssignCode(), existing, updated, true);
        log.info("分配单 COI 状态已联动：assignId={}, coiStatus={}, assignStatus={}", assignId, coiStatus,
                assignStatus);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long reassignAfterCoiAvoid(Long assignId, String reason)
    {
        EvalReviewAssign existing = selectAssignById(assignId);
        if (existing == null)
        {
            return null;
        }
        // 已提交评分的任务不自动换人：分已经产生，换人得由教务处在「重派」里作废分数后处理
        if (STATUS_SUBMITTED.equals(existing.getAssignStatus()))
        {
            log.warn("COI 回避后自动重派跳过：assignId={} 已提交评分", assignId);
            return null;
        }
        Long candidateExpertId = assignMapper.selectReassignExpertId(existing.getBatchId(),
                existing.getMajorId(), existing.getSubmissionId(), existing.getExpertId());
        if (candidateExpertId == null)
        {
            // 没有可换的人：任务保持 coi_locked，等教务处在「冲突处置」里人工重派或豁免。
            // 不能因为系统没选到人就把它恢复成可评分状态 —— 回避是专家的权利。
            log.warn("COI 回避后无可更换专家，任务保持锁定：assignId={}, batchId={}, majorId={}", assignId,
                    existing.getBatchId(), existing.getMajorId());
            return null;
        }

        // 旧任务：置 re_assigned 并退出终评汇总（syncCoiState 内部会写审计）
        syncCoiState(assignId, null, ASSIGN_STATUS_RE_ASSIGNED);

        EvalReviewAssign fresh = new EvalReviewAssign();
        fresh.setBatchId(existing.getBatchId());
        fresh.setSubmissionId(existing.getSubmissionId());
        fresh.setMajorId(existing.getMajorId());
        fresh.setCollegeId(existing.getCollegeId());
        fresh.setRoundNo(nextRound(existing, candidateExpertId));
        fresh.setDeadlineAt(resolveReassignDeadline(existing));
        fresh.setExpertId(candidateExpertId);
        fresh.setAssignStatus(STATUS_ASSIGNED);
        fresh.setCoiStatus(COI_UNFILLED);
        fresh.setIsFinalFlag(FINAL_FLAG_YES);
        fresh.setMaterialIncompleteFlag(MATERIAL_INCOMPLETE_NO);
        fresh.setAssignCode(generateAssignCode());
        // 分配人沿用原单：这是系统按 COI 规则自动重派，登录人此刻是申报回避的专家本人，
        // 记成他等于"自己给自己派活"，会误导审计。
        fresh.setAssignUserId(existing.getAssignUserId());
        fresh.setAssignTime(DateUtils.getNowDate());

        insertAssignRow(fresh, false);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.ASSIGN_ADD, BIZ_TYPE_ASSIGN,
                fresh.getAssignId(), fresh.getAssignCode(), null, fresh, false);
        log.info("COI 回避后已自动更换专家：旧 assignId={} → 新 assignId={}，新专家 expertId={}，理由={}",
                assignId, fresh.getAssignId(), candidateExpertId, reason);
        return fresh.getAssignId();
    }

    /**
     * 自动重派的新单轮次
     *
     * <p>表注释为「分配轮次（COI 命中重派后 +1）」——此前实现沿用原单轮次、从不递增，
     * 导致「轮次」列在页面上恒为 1，成了死字段。此处按注释补齐递增语义。
     *
     * <p>不能简单地「原单轮次 + 1」：唯一键 {@code uk_ra_batch_major_expert_round} 是
     * (batch, major, expert, round)，若新专家在同一批次同一专业已手工填过更大的轮次
     * （库中确有 round_no=2 的手工数据），插入会撞唯一键并让整笔 COI 提交事务回滚。
     * 故取「原单轮次」与「该专家在此批次此专业的已用最大轮次」的较大值再 +1。
     *
     * @param existing      原分配单
     * @param newExpertId   接手的专家ID
     * @return 新单轮次
     */
    private Integer nextRound(EvalReviewAssign existing, Long newExpertId)
    {
        int baseRound = existing.getRoundNo() == null ? ROUND_DEFAULT : existing.getRoundNo();
        Integer usedMax = assignMapper.selectMaxRound(existing.getBatchId(), existing.getMajorId(), newExpertId);
        int maxRound = usedMax == null ? 0 : usedMax;
        return Math.max(baseRound, maxRound) + 1;
    }

    /**
     * 自动重派后的评分截止时间
     *
     * <p>原单截止时间仍在未来就沿用；已经过期（或用空）则从当前时间顺延
     * {@link #REASSIGN_DEADLINE_DAYS} 天。直接照抄原单会把一个已过去的截止时间带给新专家，
     * 既不合理也会在「截止时间不能早于分配时间」上留下脏数据。
     */
    private Date resolveReassignDeadline(EvalReviewAssign existing)
    {
        Date now = DateUtils.getNowDate();
        if (existing.getDeadlineAt() != null && existing.getDeadlineAt().after(now))
        {
            return existing.getDeadlineAt();
        }
        return DateUtils.addDays(now, REASSIGN_DEADLINE_DAYS);
    }

    /**
     * 归一化并校验分配记录
     *
     * 引用完整性（2026-09-26 补齐）：batch_id / submission_id 指向的 A 线表已有数据，
     * 落库前校验真实存在；major_id / college_id 仍只校验非空 ——
     * 学院归属计划改为按 majorId 服务端反查（见待办），反查落地时一并收敛。
     *
     * @param assign 分配记录
     * @param existingAssignTime 库中已有的分配时间（修改时传，新增传 null）。
     *        修改接口不接受改分配时间，故需借库里的值来校验截止时间先后。
     */
    private void normalizeAndValidate(EvalReviewAssign assign, Date existingAssignTime)
    {
        if (assign == null)
        {
            throw new ServiceException("评审任务分配不能为空");
        }
        if (assign.getBatchId() == null)
        {
            throw new ServiceException("评审批次ID不能为空");
        }
        if (assignMapper.countBatchById(assign.getBatchId()) == 0)
        {
            throw new ServiceException(StringUtils.format("评审批次不存在：batchId={}", assign.getBatchId()));
        }
        if (assign.getSubmissionId() == null)
        {
            throw new ServiceException("被评专业提报册ID不能为空");
        }
        if (assignMapper.countSubmissionById(assign.getSubmissionId()) == 0)
        {
            throw new ServiceException(StringUtils.format("提报册不存在：submissionId={}", assign.getSubmissionId()));
        }
        if (assign.getMajorId() == null)
        {
            throw new ServiceException("专业ID不能为空");
        }
        if (assign.getExpertId() == null)
        {
            throw new ServiceException("专家ID不能为空");
        }
        EvalExpert expert = evalExpertService.selectExpertById(assign.getExpertId());
        if (expert == null)
        {
            throw new ServiceException("专家不存在或已删除，无法分配评审任务");
        }
        if (assign.getRoundNo() != null && assign.getRoundNo() < 1)
        {
            throw new ServiceException("轮次必须大于 0");
        }
        if (StringUtils.isNotEmpty(assign.getAssignStatus())
                && sztbDictMapper.existsDictValue(SztbDictTypes.ASSIGN_STATUS, assign.getAssignStatus()) == null)
        {
            throw new ServiceException(StringUtils.format("分配状态非法：{}", assign.getAssignStatus()));
        }
        if (StringUtils.isNotEmpty(assign.getCoiStatus())
                && sztbDictMapper.existsDictValue(SztbDictTypes.COI_STATUS, assign.getCoiStatus()) == null)
        {
            throw new ServiceException(StringUtils.format("COI 状态非法：{}", assign.getCoiStatus()));
        }
        Date effectiveAssignTime = assign.getAssignTime() != null ? assign.getAssignTime() : existingAssignTime;
        if (effectiveAssignTime != null && assign.getDeadlineAt() != null
                && assign.getDeadlineAt().before(effectiveAssignTime))
        {
            throw new ServiceException("评分截止时间不能早于分配时间");
        }
    }

    /**
     * 插入分配单；自动编码撞 uk_ra_code 唯一键时自动换号重试
     *
     * <p>编号生成是「先查后插」的检查式（{@link #generateAssignCode()}），并发分配
     * （单个专业分配多个专家、多个专业同时分配）会同时拿到同一个「空闲」编号，
     * 唯一键只放行一个，其余报 Duplicate entry。这里在插入层兜底：确认冲突出在
     * uk_ra_code 上就换下一个编号重插，直到成功或达到重试上限。
     * MySQL 下重复键报错只回滚该条语句、事务仍可用，同事务内重插是安全的。
     *
     * @param assign 待插入的分配单
     * @param manualCode 编码是否用户手工指定（手工指定的冲突不代改，原样抛出）
     * @return 插入行数
     */
    private int insertAssignRow(EvalReviewAssign assign, boolean manualCode)
    {
        for (int attempt = 0; attempt <= CODE_INSERT_MAX_RETRY; attempt++)
        {
            try
            {
                return assignMapper.insert(assign);
            }
            catch (DuplicateKeyException e)
            {
                if (manualCode || !String.valueOf(e.getMessage()).contains("uk_ra_code"))
                {
                    throw e;
                }
                log.warn("分配编码 {} 并发冲突，换号重试（第 {} 次）", assign.getAssignCode(), attempt + 1);
                assign.setAssignCode(generateAssignCode(assign.getAssignCode()));
            }
        }
        throw new ServiceException("分配编码并发冲突次数过多，请稍后重试");
    }

    /**
     * 生成下一个可用的分配编码（RA-000001 起，跳过已占用的）
     *
     * @return 可用编码
     */
    private String generateAssignCode()
    {
        return generateAssignCode(null);
    }

    /**
     * 从指定编码之后生成下一个可用的分配编码（RA-000001 起，跳过已占用的）
     *
     * <p>重试换号时把当前冲突编码传进来，从它的序号之后接着找，避免重复撞同一个号。
     * 起点编码只用来解析数字序号，库中是否存在不关心（插入层有唯一键兜底）。
     *
     * @param afterCode 起点编码（重试换号时传当前编码），null/非法格式从头找
     * @return 可用编码
     */
    private String generateAssignCode(String afterCode)
    {
        long start = parseCodeSeq(afterCode);
        for (long i = start + 1; i <= CODE_GENERATE_MAX_TRY; i++)
        {
            String candidate = CODE_PREFIX + String.format("%06d", i);
            if (assignMapper.countByCode(candidate) == 0)
            {
                return candidate;
            }
        }
        throw new ServiceException("分配编码已用尽，请手工指定编码");
    }

    /**
     * 解析分配编码里的数字序号，解析不了按 0 处理（从 RA-000001 找起）
     *
     * @param code 分配编码
     * @return 数字序号，非法格式返回 0
     */
    private long parseCodeSeq(String code)
    {
        if (StringUtils.isEmpty(code) || !code.startsWith(CODE_PREFIX))
        {
            return 0L;
        }
        try
        {
            return Long.parseLong(code.substring(CODE_PREFIX.length()).trim());
        }
        catch (NumberFormatException e)
        {
            return 0L;
        }
    }

    /**
     * 统计同批次+专业+专家+轮次的分配单数
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @param expertId 专家ID
     * @param roundNo 轮次
     * @param excludeId 需排除的分配ID（修改时传自身，新增传 null）
     * @return 条数
     */
    private long countSameAssign(Long batchId, Long majorId, Long expertId, Integer roundNo, Long excludeId)
    {
        return assignMapper.selectCount(Wrappers.<EvalReviewAssign>lambdaQuery()
                .eq(EvalReviewAssign::getBatchId, batchId)
                .eq(EvalReviewAssign::getMajorId, majorId)
                .eq(EvalReviewAssign::getExpertId, expertId)
                .eq(EvalReviewAssign::getRoundNo, roundNo)
                .ne(excludeId != null, EvalReviewAssign::getAssignId, excludeId));
    }
}
