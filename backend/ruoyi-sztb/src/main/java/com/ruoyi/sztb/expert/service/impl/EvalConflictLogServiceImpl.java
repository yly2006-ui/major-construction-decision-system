package com.ruoyi.sztb.expert.service.impl;

import java.util.HashSet;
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
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalConflictLog;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.vo.EvalConflictLogVo;
import com.ruoyi.sztb.expert.mapper.EvalConflictLogMapper;
import com.ruoyi.sztb.expert.service.IEvalConflictLogService;
import com.ruoyi.sztb.expert.service.IEvalExpertAccountService;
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
 * 冲突处置日志服务实现
 *
 * <p><b>冲突处置主链</b>：专家申报命中或主动申请回避 → 该专家任务锁定、不能评分
 * → 教务处看到后<b>手动重派</b>给另一专家。
 *
 * <p>{@code exempted}（人工豁免，准予该专家继续评）代码与接口保留，
 * 但不纳入主流程——冲突的恢复路径是重派，不是豁免。
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalConflictLogServiceImpl implements IEvalConflictLogService
{

    /** 处置动作：锁定分配 */
    private static final String ACTION_LOCKED = "locked";

    /** 处置动作：重派任务 */
    private static final String ACTION_RE_ASSIGNED = "re_assigned";

    /** 处置动作：人工豁免 */
    private static final String ACTION_EXEMPTED = "exempted";

    /** 分配状态：冲突锁定 */
    private static final String ASSIGN_STATUS_COI_LOCKED = "coi_locked";

    /** 分配状态：已重派 */
    private static final String ASSIGN_STATUS_RE_ASSIGNED = "re_assigned";

    /** 分配状态：已接收（人工豁免后任务恢复到此状态，专家可继续评分） */
    private static final String ASSIGN_STATUS_ACCEPTED = "accepted";

    /** COI 状态：命中回避 */
    private static final String COI_HIT = "hit";

    /** COI 状态：无冲突 */
    private static final String COI_CLEARED = "cleared";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_CONFLICT = "eval_conflict_log";

    @Autowired
    private EvalConflictLogMapper conflictLogMapper;

    @Autowired
    private IEvalReviewAssignService evalReviewAssignService;

    @Autowired
    private IEvalExpertAccountService evalExpertAccountService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    public List<EvalConflictLog> selectConflictLogList(EvalConflictLog query)
    {
        EvalConflictLog condition = query == null ? new EvalConflictLog() : query;
        // 分页参数先摘下：下面的专家归属查询会顶替列表查询吃掉 PageHelper 的 ThreadLocal，
        // 列表 SQL 退化成全表——翻到第几页都返回同一批数据
        Page<?> pendingPage = PageSupport.detachPendingPage();
        // 专家端数据隔离（2026-10-12 补）：绑定专家账号的登录用户只能看到本人的冲突记录；
        // 管理端（教务处 / 超管，未绑定专家）不受限。
        // 补这一步是因为同模块的分配单 / 评分 / COI 问卷都收了，只有冲突日志开着 ——
        // 而它的权限（sztb:coi:list）同样授给了 review_expert，专家能读到全校的冲突命中记录。
        Long currentExpertId = evalExpertAccountService.selectExpertIdByUserId(SecurityUtils.getUserId());
        PageSupport.rearm(pendingPage);
        return conflictLogMapper.selectList(Wrappers.<EvalConflictLog>lambdaQuery()
                .eq(condition.getBatchId() != null, EvalConflictLog::getBatchId, condition.getBatchId())
                .eq(condition.getAssignId() != null, EvalConflictLog::getAssignId, condition.getAssignId())
                .eq(condition.getExpertId() != null, EvalConflictLog::getExpertId, condition.getExpertId())
                .eq(condition.getMajorId() != null, EvalConflictLog::getMajorId, condition.getMajorId())
                .eq(StringUtils.isNotEmpty(condition.getMatchSource()), EvalConflictLog::getMatchSource,
                        condition.getMatchSource())
                .eq(StringUtils.isNotEmpty(condition.getActionTaken()), EvalConflictLog::getActionTaken,
                        condition.getActionTaken())
                .eq(StringUtils.isNotEmpty(condition.getMatchType()), EvalConflictLog::getMatchType,
                        condition.getMatchType())
                .eq(currentExpertId != null, EvalConflictLog::getExpertId, currentExpertId)
                .orderByDesc(EvalConflictLog::getId));
    }

    @Override
    public EvalConflictLog selectConflictLogById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        EvalConflictLog existing = conflictLogMapper.selectById(id);
        if (existing != null)
        {
            // 详情同样做归属校验：列表已按专家收窄，详情若不过滤，专家凭 ID 仍可读他人的冲突记录
            assertOwnership(existing.getExpertId());
        }
        return existing;
    }

    /**
     * 登录归属校验（专家端）：当前登录账号绑定的专家必须与记录归属专家一致。
     *
     * <p>管理端账号（admin / 教务处，未绑定 {@code eval_expert_account}）放行，
     * 以便教务处集中处理专家数据。与同模块 {@code EvalReviewAssignServiceImpl} /
     * {@code EvalScoreServiceImpl} / {@code EvalCoiSurveyServiceImpl} 的
     * {@code assertOwnership} 同一口径、同一文案。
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
    public void fillDisplayNames(List<EvalConflictLogVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> entIds = new HashSet<>();
        for (EvalConflictLogVo row : rows)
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
            if (row.getOperatorUserId() != null)
            {
                userIds.add(row.getOperatorUserId());
            }
            if (row.getMatchedEntId() != null && row.getMatchedEntId() > 0)
            {
                entIds.add(row.getMatchedEntId());
            }
        }
        // 五次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> expertNames = orgNameService.expertNames(expertIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        Map<Long, String> entNames = entIds.isEmpty() ? java.util.Collections.emptyMap()
                : orgNameService.enterpriseNames(entIds);
        for (EvalConflictLogVo row : rows)
        {
            row.setExpertName(expertNames.get(row.getExpertId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setOperatorName(userNames.get(row.getOperatorUserId()));
            row.setMatchedEntName(entNames.get(row.getMatchedEntId()));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertConflictLog(EvalConflictLog conflictLog)
    {
        if (conflictLog == null)
        {
            throw new ServiceException("冲突处置记录不能为空");
        }

        // 传了 assignId 时，批次/专家/专业一律以分配单为准，避免对不上
        EvalReviewAssign assign = null;
        if (conflictLog.getAssignId() != null)
        {
            assign = evalReviewAssignService.selectAssignById(conflictLog.getAssignId());
            if (assign == null)
            {
                throw new ServiceException("评审任务不存在，无法登记冲突处置");
            }
            conflictLog.setBatchId(assign.getBatchId());
            conflictLog.setExpertId(assign.getExpertId());
            conflictLog.setMajorId(assign.getMajorId());
        }
        else if (conflictLog.getBatchId() == null || conflictLog.getExpertId() == null
                || conflictLog.getMajorId() == null)
        {
            throw new ServiceException("未指定评审任务时，批次ID、专家ID、专业ID均为必填");
        }

        validateDicts(conflictLog);
        // 人工豁免必须写理由留痕
        if (ACTION_EXEMPTED.equals(conflictLog.getActionTaken())
                && StringUtils.isEmpty(conflictLog.getExemptReason()))
        {
            throw new ServiceException("人工豁免必须填写豁免理由");
        }

        conflictLog.setId(null);
        conflictLog.setOperatorUserId(SecurityUtils.getUserId());
        conflictLog.setOperateTime(DateUtils.getNowDate());

        int rows = conflictLogMapper.insert(conflictLog);

        // 处置联动分配单状态
        if (assign != null)
        {
            applyActionToAssign(conflictLog.getActionTaken(), assign.getAssignId());
        }

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.COI_CONFLICT_ADD, BIZ_TYPE_CONFLICT,
                conflictLog.getId(), buildBizCode(conflictLog), null, conflictLog, true);
        log.info("冲突处置已登记：id={}, assignId={}, action={}, source={}", conflictLog.getId(),
                conflictLog.getAssignId(), conflictLog.getActionTaken(), conflictLog.getMatchSource());
        return rows;
    }

    // ==================== 内部方法 ====================

    /**
     * 按处置动作联动分配单状态
     *
     * locked → 分配状态置「冲突锁定」且 COI 状态置「命中回避」；
     * re_assigned → 分配状态置「已重派」；
     * exempted → 人工豁免，COI 状态置「无冲突」，分配状态不动。
     *
     * @param actionTaken 处置动作
     * @param assignId 分配ID
     */
    private void applyActionToAssign(String actionTaken, Long assignId)
    {
        if (ACTION_LOCKED.equals(actionTaken))
        {
            evalReviewAssignService.syncCoiState(assignId, COI_HIT, ASSIGN_STATUS_COI_LOCKED);
        }
        else if (ACTION_RE_ASSIGNED.equals(actionTaken))
        {
            evalReviewAssignService.syncCoiState(assignId, COI_HIT, ASSIGN_STATUS_RE_ASSIGNED);
        }
        else if (ACTION_EXEMPTED.equals(actionTaken))
        {
            // 豁免后任务必须回到可评分状态：只清 COI 状态不够，
            // 若任务此前被锁定（coi_locked），要一并恢复为「已接收」，
            // 否则专家依旧进不了评分，豁免等于没生效。
            evalReviewAssignService.syncCoiState(assignId, COI_CLEARED, ASSIGN_STATUS_ACCEPTED);
        }
    }

    /**
     * 字典校验
     *
     * @param conflictLog 处置记录
     */
    private void validateDicts(EvalConflictLog conflictLog)
    {
        if (StringUtils.isEmpty(conflictLog.getMatchSource())
                || sztbDictMapper.existsDictValue(SztbDictTypes.COI_SOURCE, conflictLog.getMatchSource()) == null)
        {
            throw new ServiceException(StringUtils.format("命中来源非法：{}", conflictLog.getMatchSource()));
        }
        if (StringUtils.isEmpty(conflictLog.getActionTaken())
                || sztbDictMapper.existsDictValue(SztbDictTypes.CONFLICT_ACTION,
                        conflictLog.getActionTaken()) == null)
        {
            throw new ServiceException(StringUtils.format("处置动作非法：{}", conflictLog.getActionTaken()));
        }
        if (StringUtils.isNotEmpty(conflictLog.getMatchType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.MATCH_TYPE, conflictLog.getMatchType()) == null)
        {
            throw new ServiceException(StringUtils.format("匹配方式非法：{}", conflictLog.getMatchType()));
        }
    }

    /**
     * 拼接审计用的可读业务编码
     *
     * @param conflictLog 处置记录
     * @return 形如 expert=1/major=2/locked
     */
    private String buildBizCode(EvalConflictLog conflictLog)
    {
        if (conflictLog == null)
        {
            return null;
        }
        return StringUtils.format("expert={}/major={}/{}", conflictLog.getExpertId(), conflictLog.getMajorId(),
                conflictLog.getActionTaken());
    }
}
