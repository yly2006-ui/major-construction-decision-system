package com.ruoyi.sztb.batch.service.impl;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.sztb.batch.domain.create.EvalBatchCreate;
import com.ruoyi.sztb.batch.domain.create.EvalBatchStageApplyCreate;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchStageApply;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchStageLog;
import com.ruoyi.sztb.batch.domain.entity.EvalSchoolYear;
import com.ruoyi.sztb.batch.domain.query.EvalBatchQuery;
import com.ruoyi.sztb.batch.domain.query.EvalBatchStageLogQuery;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageApplyAudit;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageApplyBatchAudit;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageChange;
import com.ruoyi.sztb.batch.domain.update.EvalBatchUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageApplyVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageLogVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchVo;
import com.ruoyi.sztb.batch.mapper.EvalBatchMapper;
import com.ruoyi.sztb.batch.mapper.EvalBatchSnapshotRefMapper;
import com.ruoyi.sztb.batch.mapper.EvalBatchStageApplyMapper;
import com.ruoyi.sztb.batch.mapper.EvalBatchStageLogMapper;
import com.ruoyi.sztb.batch.mapper.EvalSchoolYearMapper;
import com.ruoyi.sztb.batch.mapping.EvalBatchMapping;
import com.ruoyi.sztb.batch.mapping.EvalBatchStageApplyMapping;
import com.ruoyi.sztb.batch.mapping.EvalBatchStageLogMapping;
import com.ruoyi.sztb.batch.service.IEvalBatchService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbBatchStages;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamService;

/**
 * 评审批次服务实现（模块 02，T02-2、T02-3、T02-4）
 *
 * 阶段状态机是本类的核心：序位判定全部委托 SztbBatchStages，本类只负责
 * 「顺向必须恰好下一阶段」「逆向必须带二级审批人与理由」「二级审批人必须是可用用户」
 * 「二级审批人不能是申请人本人（提交与审批双侧拦截）」
 * 四条业务约束，以及把迁移与留痕放进同一个事务。
 *
 * @author ocy
 */
@Service
public class EvalBatchServiceImpl implements IEvalBatchService {

    private static final Logger log = LoggerFactory.getLogger(EvalBatchServiceImpl.class);

    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    /** 是否标记：否 */
    private static final String FLAG_NO = "0";

    /** 若依用户删除标志：未删除（sys_user.del_flag） */
    private static final String SYS_USER_DEL_FLAG_EXIST = "0";

    /** 若依用户状态：正常（sys_user.status） */
    private static final String SYS_USER_STATUS_NORMAL = "0";

    /** 默认批次类型：年度评审 */
    private static final String BATCH_TYPE_ANNUAL = "annual";

    /** 默认每专业评委数（BR-REV-01） */
    private static final int DEFAULT_EXPERT_QUOTA = 3;

    /** 默认产业专家占比下限（BR-REV-01：产业专家占比≥1/3） */
    private static final BigDecimal DEFAULT_INDUSTRY_EXPERT_RATIO = new BigDecimal("0.3333");

    /** 快照定格日兜底值（BR-ACAD-05：默认 11-30，参数 snapshot.date 可配） */
    private static final String DEFAULT_SNAPSHOT_MMDD = "11-30";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_BATCH = "eval_batch";

    /** 审计里的逆向迁移申请单业务对象类型 */
    private static final String BIZ_TYPE_STAGE_APPLY = "eval_batch_stage_apply";

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 顺向迁移动作名 */
    private static final String ACTION_STAGE_FORWARD = "阶段迁移";

    /** 逆向迁移动作名 */
    private static final String ACTION_STAGE_REVERSE = "阶段逆向迁移";

    @Autowired
    private EvalBatchMapper batchMapper;

    /** 批次最新快照版本号只读查询（跨线只读 B 线 eval_snapshot，见该 Mapper 注释） */
    @Autowired
    private EvalBatchSnapshotRefMapper snapshotRefMapper;

    @Autowired
    private EvalBatchStageLogMapper stageLogMapper;

    @Autowired
    private EvalBatchStageApplyMapper stageApplyMapper;

    @Autowired
    private EvalSchoolYearMapper schoolYearMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private ISysUserService sysUserService;

    /**
     * 自身代理（@Lazy 打破循环依赖）：批量审批逐单复用 {@link #auditStageApply} 时，
     * 同类内直调不会走 Spring 代理、单条上的 @Transactional 会失效，
     * 必须经代理调用才能保证每单独立事务（部分成功语义的前提）。
     */
    @Autowired
    @Lazy
    private IEvalBatchService self;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<EvalBatchVo> pageQuery(EvalBatchQuery query) {
        EvalBatchQuery condition = query == null ? new EvalBatchQuery() : query;
        LambdaQueryWrapper<EvalBatch> lqw = new LambdaQueryWrapper<>();
        lqw.like(StringUtils.isNotEmpty(condition.getBatchCode()), EvalBatch::getBatchCode, condition.getBatchCode());
        lqw.like(StringUtils.isNotEmpty(condition.getBatchName()), EvalBatch::getBatchName, condition.getBatchName());
        lqw.eq(condition.getYearId() != null, EvalBatch::getYearId, condition.getYearId());
        lqw.eq(StringUtils.isNotEmpty(condition.getBatchType()), EvalBatch::getBatchType, condition.getBatchType());
        lqw.eq(StringUtils.isNotEmpty(condition.getStage()), EvalBatch::getStage, condition.getStage());
        lqw.orderByDesc(EvalBatch::getYearId);
        lqw.orderByDesc(EvalBatch::getBatchId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<EvalBatch> list = batchMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<EvalBatchVo> evalBatchVos = EvalBatchMapping.INSTANCE.to(list);
        fillSnapshotVersions(evalBatchVos);
        TableDataInfo<EvalBatchVo> table = new TableDataInfo<>(evalBatchVos, total);
        return table;
    }

    @Override
    public R<EvalBatchVo> detail(Long batchId) {
        if (batchId == null)return R.fail("查询失败，批次ID不能为空");
        EvalBatch batch = selectExisting(batchId);
        if (batch == null)return R.fail("查询失败，没有此批次");
        EvalBatchVo vo = EvalBatchMapping.INSTANCE.to(batch);
        fillSnapshotVersions(List.of(vo));
        return R.ok(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(EvalBatchCreate create) {
        EvalBatch batch = EvalBatchMapping.INSTANCE.to(create);
        batch.setBatchId(null);
        batch.setBatchCode(StringUtils.trim(batch.getBatchCode()));
        batch.setBatchName(StringUtils.trim(batch.getBatchName()));
        if (StringUtils.isEmpty(batch.getBatchType()))batch.setBatchType(BATCH_TYPE_ANNUAL);

        // 批次类型必须命中字典 eval_batch_type
        if (sztbDictMapper.existsDictValue(SztbDictTypes.BATCH_TYPE, batch.getBatchType()) == null)
            return R.fail("新增失败，批次类型非法：" + batch.getBatchType());

        // 学年必须已存在
        EvalSchoolYear schoolYear = schoolYearMapper.selectById(batch.getYearId());
        if (schoolYear == null)
            return R.fail(StringUtils.format("新增失败，学年不存在：{}", batch.getYearId()));

        // 批次号唯一（uk_batch_code，唯一键不区分任何标志）
        if (batchMapper.countByCode(batch.getBatchCode()) > 0)
            return R.fail(StringUtils.format("新增失败，批次号已存在：{}", batch.getBatchCode()));

        // BR-ACAD-03：每学年同类型批次仅可存在一个进行中实例（已归档的不占名额）。
        // 2026-10-25 起改为参数开关 batch.parallelEnabled 控制：置 1 时允许同学年同类型并行，
        // 默认 0 保持原语义。校验仍为代码层软校验，库里无唯一约束兜底（并发下仍有漏洞）。
        if (!parallelEnabled() && batchMapper.countInProgressByYearType(batch.getYearId(), batch.getBatchType()) > 0)
            return R.fail(StringUtils.format("新增失败，学年 {} 已有进行中的{}批次",
                    schoolYear.getYearCode(), batch.getBatchType()));

        // 阶段出生即 prepare，不接受前端传入；进入阶段时间为当前时刻
        batch.setStage(SztbBatchStages.PREPARE);
        batch.setStageEnteredAt(new Date());
        // BR-ACAD-05：快照定格日默认 11-30，参数 snapshot.date（月-日）可覆盖
        batch.setSnapshotDate(resolveSnapshotDate(schoolYear, create.getSnapshotDate()));
        if (batch.getExpertQuota() == null)batch.setExpertQuota(DEFAULT_EXPERT_QUOTA);
        if (batch.getIndustryExpertRatio() == null)
            batch.setIndustryExpertRatio(DEFAULT_INDUSTRY_EXPERT_RATIO);
        batch.setCreatorUserId(SecurityUtils.getUserId());

        String invalid = validatePeriod(batch);
        if (invalid != null)return R.fail("新增失败，" + invalid);

        boolean save = batchMapper.insert(batch) > 0;
        if (!save)throw new ServiceException("新增批次失败");

        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_ADD, BIZ_TYPE_BATCH,
                batch.getBatchId(), batch.getBatchCode(), null, batch, false);
        log.info("批次已新增：batchId={}, batchCode={}, yearId={}, stage={}", batch.getBatchId(),
                batch.getBatchCode(), batch.getYearId(), batch.getStage());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateBatch(EvalBatchUpdate update) {
        EvalBatch existing = selectExisting(update.getBatchId());
        if (existing == null)return R.fail("编辑失败，没有此批次");

        if (StringUtils.isNotEmpty(update.getBatchType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.BATCH_TYPE, update.getBatchType()) == null)
            return R.fail("编辑失败，批次类型非法：" + update.getBatchType());

        EvalBatch batch = EvalBatchMapping.INSTANCE.to(update);
        // 未传的字段沿用原值，避免部分更新把必填字段冲成 null
        if (StringUtils.isEmpty(batch.getBatchName()))batch.setBatchName(existing.getBatchName());
        if (StringUtils.isEmpty(batch.getBatchType()))batch.setBatchType(existing.getBatchType());
        if (batch.getExpertQuota() == null)batch.setExpertQuota(existing.getExpertQuota());
        if (batch.getIndustryExpertRatio() == null)
            batch.setIndustryExpertRatio(existing.getIndustryExpertRatio());
        // 时间点也要回填后再校验，否则「只改结束时间」这类部分更新会绕过先后关系检查
        if (batch.getFillDeadline() == null)batch.setFillDeadline(existing.getFillDeadline());
        if (batch.getReviewStartAt() == null)batch.setReviewStartAt(existing.getReviewStartAt());
        if (batch.getReviewEndAt() == null)batch.setReviewEndAt(existing.getReviewEndAt());

        // BR-ACAD-03 补漏：create 时的查重只覆盖新建，改 batchType 同样能造出两个进行中批次。
        // 目标阶段是 archived 的批次本来就不占名额，无需检查。
        if (!parallelEnabled()
                && !batch.getBatchType().equals(existing.getBatchType())
                && !SztbBatchStages.ARCHIVED.equals(existing.getStage())
                && countOtherInProgress(existing.getYearId(), batch.getBatchType(), update.getBatchId()) > 0)
            return R.fail(StringUtils.format("编辑失败，学年 {} 已有进行中的{}批次",
                    existing.getYearId(), batch.getBatchType()));

        String invalid = validatePeriod(batch);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        boolean edit = batchMapper.updateById(batch) > 0;
        if (!edit)throw new ServiceException("编辑批次失败");

        EvalBatch updated = selectExisting(update.getBatchId());
        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_EDIT, BIZ_TYPE_BATCH,
                update.getBatchId(), existing.getBatchCode(), existing, updated, false);
        log.info("批次已编辑：batchId={}, batchCode={}", update.getBatchId(), existing.getBatchCode());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> changeStage(Long batchId, EvalBatchStageChange change) {
        if (batchId == null)return R.fail("迁移失败，批次ID不能为空");
        EvalBatch existing = selectExisting(batchId);
        if (existing == null)return R.fail("迁移失败，没有此批次");

        String fromStage = existing.getStage();
        String toStage = change.getToStage();

        // 目标阶段必须命中字典 eval_batch_stage
        if (sztbDictMapper.existsDictValue(SztbDictTypes.BATCH_STAGE, toStage) == null)
            return R.fail("迁移失败，目标阶段非法：" + toStage);
        // 还要命中状态机序列：字典可以在「字典管理」里被改，而 MySQL 的 *_ci 排序规则
        // 大小写不敏感（'Filling' 能过字典关但 ordinal 返回 -1），只查字典不足以防住脏阶段，
        // 一旦写进去这个批次后续所有迁移都会卡死。
        if (!SztbBatchStages.isValid(toStage))
            return R.fail(StringUtils.format("迁移失败，目标阶段不在状态机序列内：{}（合法取值见 SztbBatchStages）", toStage));
        if (!SztbBatchStages.isValid(fromStage))
            return R.fail("迁移失败，批次当前阶段非法，请检查库中数据：" + fromStage);
        if (fromStage.equals(toStage))
            return R.fail(StringUtils.format("迁移失败，批次已处于 {} 阶段", toStage));

        // 逆向迁移改走审批流：本接口只承接顺向，逆向一律引导到 applyStageReverse 提交申请。
        if (!SztbBatchStages.isForward(fromStage, toStage))
            return R.fail(StringUtils.format(
                    "迁移失败，逆向迁移须提交二级审批申请（POST /sztb/batch/batch/stage/apply/{}），审批通过后再生效：{} → {}",
                    batchId, fromStage, toStage));

        // BR-ACAD-04：顺向只能逐级推进，不能跳级
        String nextStage = SztbBatchStages.next(fromStage);
        if (!toStage.equals(nextStage))
            return R.fail(StringUtils.format("迁移失败，阶段只能顺推不能跳级：{} → {}（下一步只能是 {}）",
                    fromStage, toStage, nextStage));

        // 快照守卫（2026-09-30，前端提案/跃神拍板）：进入评审期前，参评范围内所有册子必须已定格快照。
        // 评审期一开始专家评的就是定格后的数据，漏定格的册子既没法定版也没法生成审定，
        // 与其让错误流到下游，不如在阶段门口拦下并点名未定格的专业。
        if (SztbBatchStages.SNAPSHOT.equals(fromStage) && SztbBatchStages.REVIEWING.equals(toStage)) {
            java.util.List<String> unfrozen = batchMapper.selectUnfrozenMajorNames(batchId);
            if (unfrozen != null && !unfrozen.isEmpty())
                return R.fail(StringUtils.format(
                        "迁移失败，还有 {} 个参评专业未定格快照：{}。请先完成快照定格再进入评审期",
                        unfrozen.size(), String.join("、", unfrozen)));
        }

        // 顺向：操作人即时生效，无需二级审批人（留痕里 second_approve_by 保持 null）
        return doApplyStageTransition(existing, toStage, change.getReason(),
                SecurityUtils.getUserId(), null, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> applyStageReverse(Long batchId, EvalBatchStageApplyCreate create) {
        if (batchId == null)return R.fail("申请失败，批次ID不能为空");
        EvalBatch existing = selectExisting(batchId);
        if (existing == null)return R.fail("申请失败，没有此批次");

        String fromStage = existing.getStage();
        String toStage = create.getToStage();

        // 目标阶段必须命中字典 eval_batch_stage
        if (sztbDictMapper.existsDictValue(SztbDictTypes.BATCH_STAGE, toStage) == null)
            return R.fail("申请失败，目标阶段非法：" + toStage);
        if (!SztbBatchStages.isValid(toStage))
            return R.fail(StringUtils.format("申请失败，目标阶段不在状态机序列内：{}（合法取值见 SztbBatchStages）", toStage));
        if (!SztbBatchStages.isValid(fromStage))
            return R.fail("申请失败，批次当前阶段非法，请检查库中数据：" + fromStage);
        if (fromStage.equals(toStage))
            return R.fail(StringUtils.format("申请失败，批次已处于 {} 阶段", toStage));

        // 只承接逆向；顺向无需审批，走 changeStage 即时迁移
        if (SztbBatchStages.isForward(fromStage, toStage))
            return R.fail(StringUtils.format("申请失败，{} → {} 是顺向迁移，请走阶段迁移接口（无需审批）", fromStage, toStage));

        // BR-ACAD-04：二级审批人必须可用（存在/未软删/未停用）
        String approverInvalid = validateSecondApprover(create.getSecondApproveBy());
        if (approverInvalid != null)
            return R.fail(StringUtils.format("申请失败，{}：{} → {}", approverInvalid, fromStage, toStage));

        // 二级审批 ≠ 同一角色审批两次：审批人不能是申请人本人（2026-10-10 实测踩过：
        // 吴敏提交、吴敏审批通过，apply 2/6/8/9 四笔自审自批）。放在可用性校验之后，
        // 报错口径先「人不行」再「是自己」，与下方 reason 校验同级。
        if (create.getSecondApproveBy().equals(SecurityUtils.getUserId()))
            return R.fail(StringUtils.format("申请失败，二级审批人不能是申请人本人，请指定其他审批人：{} → {}",
                    fromStage, toStage));
        if (StringUtils.isEmpty(create.getReason()))
            return R.fail(StringUtils.format("申请失败，逆向迁移必须填写迁移理由：{} → {}", fromStage, toStage));

        // BR-ACAD-03 补漏预校验：归档迁回撞进行中批次，提交时就拦下，别让审批人白批一次
        String restoreInvalid = validateArchivedRestore(existing, toStage);
        if (restoreInvalid != null)
            return R.fail("申请失败，" + restoreInvalid);

        EvalBatchStageApply apply = new EvalBatchStageApply();
        apply.setBatchId(batchId);
        apply.setFromStage(fromStage);
        apply.setToStage(toStage);
        apply.setReason(create.getReason());
        apply.setApplyUserId(SecurityUtils.getUserId());
        apply.setApproveUserId(create.getSecondApproveBy());
        apply.setStatus(EvalBatchStageApply.STATUS_PENDING);
        apply.setApplyTime(new Date());
        boolean saved = stageApplyMapper.insert(apply) > 0;
        if (!saved)throw new ServiceException("逆向迁移申请提交失败");

        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_STAGE_APPLY,
                BIZ_TYPE_STAGE_APPLY, apply.getApplyId(), existing.getBatchCode(), null, apply, true);
        log.info("逆向迁移申请已提交：applyId={}, batchId={}, {} → {}, approveUserId={}",
                apply.getApplyId(), batchId, fromStage, toStage, apply.getApproveUserId());
        return R.to(saved, null, "逆向迁移申请已提交");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> auditStageApply(Long applyId, EvalBatchStageApplyAudit audit) {
        if (applyId == null)return R.fail("审批失败，申请单ID不能为空");
        EvalBatchStageApply apply = stageApplyMapper.selectById(applyId);
        if (apply == null)return R.fail("审批失败，没有此申请单");

        // 行级收窄：仅指定的二级审批人可审（不是「有 sztb:batch:stage 权限的人都能审」）。
        // 刻意放在状态校验之前：非审批人即使探到一个 pending 单，也只得到「不是审批人」，
        // 不会通过报错文案泄露申请单状态（归属复核排在状态校验之前，与模块 03/04 口径一致）。
        Long currentUserId = SecurityUtils.getUserId();
        if (apply.getApproveUserId() == null || !apply.getApproveUserId().equals(currentUserId))
            return R.fail("审批失败，只有指定的二级审批人可审批此申请");

        // 双保险：申请人本人不能审批自己的申请。提交入口已拦（applyStageReverse），
        // 这里兜住存量 pending 自审单和绕过入口直写库的脏数据。
        if (apply.getApplyUserId() != null && apply.getApplyUserId().equals(currentUserId))
            return R.fail("审批失败，不能审批本人提交的申请，请申请时指定其他审批人");

        // 幂等：仅 pending 可审
        if (!EvalBatchStageApply.STATUS_PENDING.equals(apply.getStatus()))
            return R.fail(StringUtils.format("审批失败，该申请已{}，不可重复审批", statusText(apply.getStatus())));

        if (audit == null || audit.getApproved() == null)
            return R.fail("审批失败，审批结论不能为空");

        Date now = new Date();

        if (Boolean.TRUE.equals(audit.getApproved())) {
            // 通过：先复核批次当前阶段是否仍等于申请时的 fromStage，避免基于过期阶段迁移
            EvalBatch existing = selectExisting(apply.getBatchId());
            if (existing == null) {
                apply.setStatus(EvalBatchStageApply.STATUS_INVALIDATED);
                apply.setApproveRemark("审批时批次已不存在");
                apply.setApproveTime(now);
                stageApplyMapper.updateById(apply);
                return R.fail("审批失败，批次已不存在，申请已置失效");
            }
            if (!existing.getStage().equals(apply.getFromStage())) {
                apply.setStatus(EvalBatchStageApply.STATUS_INVALIDATED);
                apply.setApproveRemark(StringUtils.format("审批时批次阶段已变为 {}，与申请时不一致", existing.getStage()));
                apply.setApproveTime(now);
                stageApplyMapper.updateById(apply);
                return R.fail("审批失败，批次阶段已变更，申请已置失效");
            }
            // BR-ACAD-03 补漏正式校验：申请到审批之间有窗口期，此处再拦一次
            String restoreInvalid = validateArchivedRestore(existing, apply.getToStage());
            if (restoreInvalid != null) {
                apply.setStatus(EvalBatchStageApply.STATUS_INVALIDATED);
                apply.setApproveRemark("审批时业务校验不通过：" + restoreInvalid);
                apply.setApproveTime(now);
                stageApplyMapper.updateById(apply);
                return R.fail("审批失败，" + restoreInvalid + "，申请已置失效");
            }

            // 真正执行逆向迁移：留痕 operator = 申请人（不是审批人），secondApproveBy = 审批人
            R<?> result = doApplyStageTransition(existing, apply.getToStage(), apply.getReason(),
                    apply.getApplyUserId(), apply.getApproveUserId(), false);

            apply.setStatus(EvalBatchStageApply.STATUS_APPROVED);
            apply.setApproveRemark(audit.getApproveRemark());
            apply.setApproveTime(now);
            stageApplyMapper.updateById(apply);

            bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_STAGE_APPLY_AUDIT,
                    BIZ_TYPE_STAGE_APPLY, apply.getApplyId(), existing.getBatchCode(), null, apply, true);
            log.info("逆向迁移申请已通过：applyId={}, batchId={}, {} → {}", applyId, apply.getBatchId(),
                    apply.getFromStage(), apply.getToStage());
            return result;
        }

        // 驳回：理由必填
        if (StringUtils.isEmpty(audit.getApproveRemark()))
            return R.fail("审批失败，驳回必须填写审批意见");

        apply.setStatus(EvalBatchStageApply.STATUS_REJECTED);
        apply.setApproveRemark(audit.getApproveRemark());
        apply.setApproveTime(now);
        boolean updated = stageApplyMapper.updateById(apply) > 0;
        if (!updated)throw new ServiceException("逆向迁移申请驳回失败");

        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.BATCH_STAGE_APPLY_AUDIT,
                BIZ_TYPE_STAGE_APPLY, apply.getApplyId(), String.valueOf(apply.getBatchId()), null, apply, true);
        log.info("逆向迁移申请已驳回：applyId={}, batchId={}", applyId, apply.getBatchId());
        return R.ok(null, "已驳回");
    }

    /**
     * 批量审批逆向迁移申请：逐单独立事务、允许部分成功
     *
     * <p>每单复用 {@link #auditStageApply} 的全套校验与审计（经 {@code self} 代理调用，
     * 保证单条 @Transactional 生效），某单失败只记失败原因，不影响其余单据。
     * 批量入口本身不加事务：整批一个事务会把「部分成功」语义变成「一损俱损」。
     *
     * @param batchAudit 批量审批参数
     * @return 逐单结果明细与成功/失败计数
     */
    @Override
    public R<?> auditStageApplyBatch(EvalBatchStageApplyBatchAudit batchAudit) {
        if (batchAudit == null || batchAudit.getItems() == null || batchAudit.getItems().isEmpty())
            return R.fail("批量审批失败，审批明细不能为空");
        if (batchAudit.getItems().size() > EvalBatchStageApplyBatchAudit.MAX_BATCH_SIZE)
            return R.fail(StringUtils.format("批量审批失败，单批最多 {} 条，当前 {} 条",
                    EvalBatchStageApplyBatchAudit.MAX_BATCH_SIZE, batchAudit.getItems().size()));

        // 参数预检：缺 applyId / 缺审批结论的明细直接判失败，不进循环（进循环也会被单条校验拦，但提前拦更省事务开销）
        List<Map<String, Object>> results = new ArrayList<>();
        int successCount = 0;
        int failCount = 0;

        for (EvalBatchStageApplyBatchAudit.EvalBatchStageApplyBatchAuditItem item : batchAudit.getItems()) {
            Long applyId = item == null ? null : item.getApplyId();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("applyId", applyId);
            if (applyId == null) {
                row.put("success", false);
                row.put("message", "申请单ID不能为空");
                failCount++;
                results.add(row);
                continue;
            }
            if (item.getApproved() == null) {
                row.put("success", false);
                row.put("message", "审批结论不能为空");
                failCount++;
                results.add(row);
                continue;
            }

            EvalBatchStageApplyAudit audit = new EvalBatchStageApplyAudit();
            audit.setApproved(item.getApproved());
            audit.setApproveRemark(item.getApproveRemark());
            try {
                // 经代理调用：单条独立事务，R.fail 不抛异常、靠 code 区分成败
                R<?> one = self.auditStageApply(applyId, audit);
                boolean ok = one.getCode() == R.SUCCESS;
                row.put("success", ok);
                row.put("message", one.getMsg());
                if (ok) successCount++; else failCount++;
            } catch (Exception e) {
                // 单条异常（如库级冲突）也只影响本单：事务已在代理层回滚，这里继续下一单
                log.warn("批量审批单条异常：applyId={}", applyId, e);
                row.put("success", false);
                row.put("message", "审批异常：" + e.getMessage());
                failCount++;
            }
            results.add(row);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", batchAudit.getItems().size());
        data.put("successCount", successCount);
        data.put("failCount", failCount);
        data.put("results", results);
        log.info("逆向迁移申请批量审批完成：total={}, success={}, fail={}",
                batchAudit.getItems().size(), successCount, failCount);
        return R.ok(data, StringUtils.format("批量审批完成：成功 {} 单，失败 {} 单", successCount, failCount));
    }

    @Override
    public TableDataInfo<EvalBatchStageApplyVo> stageApplyTodo() {
        LambdaQueryWrapper<EvalBatchStageApply> lqw = new LambdaQueryWrapper<>();
        lqw.eq(EvalBatchStageApply::getApproveUserId, SecurityUtils.getUserId());
        lqw.eq(EvalBatchStageApply::getStatus, EvalBatchStageApply.STATUS_PENDING);
        lqw.orderByDesc(EvalBatchStageApply::getApplyTime);
        lqw.orderByDesc(EvalBatchStageApply::getApplyId);

        List<EvalBatchStageApply> list = stageApplyMapper.selectList(lqw);
        List<EvalBatchStageApplyVo> vos = EvalBatchStageApplyMapping.INSTANCE.to(list);
        fillApplyDisplay(vos);
        return new TableDataInfo<>(vos, vos.size());
    }

    /**
     * 执行阶段迁移的写库、回滚、留痕与审计（BR-ACAD-04 顺向/逆向共用）
     *
     * <p>本方法只做「落库」，不做任何业务校验 —— 校验由调用方（changeStage 顺向 /
     * auditStageApply 审批通过）在调用前完成，保证顺向即时生效、逆向审批通过后生效。
     *
     * @param existing 迁移前的批次（含 batchCode，供审计 bizCode）
     * @param toStage 目标阶段
     * @param reason 迁移理由（顺向可空）
     * @param operatorUserId 留痕操作人：顺向 = 当前登录用户；逆向 = 申请人
     * @param secondApproveBy 二级审批人：顺向 = null；逆向 = 审批人
     * @param forward 是否顺向（决定审计动作与 sensitive 标记）
     * @return 操作结果
     */
    private R<?> doApplyStageTransition(EvalBatch existing, String toStage, String reason,
            Long operatorUserId, Long secondApproveBy, boolean forward) {
        Long batchId = existing.getBatchId();
        String fromStage = existing.getStage();

        Date now = new Date();
        EvalBatch batch = new EvalBatch();
        batch.setBatchId(batchId);
        batch.setStage(toStage);
        batch.setStageEnteredAt(now);
        // 两个阶段带有自己的实际发生时刻，进入时点即写入
        if (SztbBatchStages.SNAPSHOT.equals(toStage))batch.setFrozenAt(now);
        if (SztbBatchStages.LIST_LOCK.equals(toStage))batch.setLockedAt(now);

        boolean edit = batchMapper.updateById(batch) > 0;
        if (!edit)throw new ServiceException("批次阶段迁移失败");

        // 逆向迁出时把对应时刻一并回滚（顺向迁出则保留：迁出 snapshot 意味着评审期开始，
        // 「曾在某时刻定格过」是已经发生的历史事实，不该抹掉）。
        // 不回滚会留下自相矛盾的数据，且前端会照着展示：
        // 实锤 2026-10-08 批次 10 被 snapshot → filling 回退后仍带着 frozen_at=14:30:25，
        // 表现为「填报期却显示已定格」；批次 11 落到 verdict 时同样残留 locked_at。
        // MP 的 updateById 忽略 null（字段策略 NOT_NULL），要置空只能走显式 set。
        if (!forward)
        {
            boolean leftSnapshot = SztbBatchStages.SNAPSHOT.equals(fromStage);
            boolean leftListLock = SztbBatchStages.LIST_LOCK.equals(fromStage);
            if (leftSnapshot || leftListLock)
            {
                LambdaUpdateWrapper<EvalBatch> rollback = new LambdaUpdateWrapper<>();
                rollback.eq(EvalBatch::getBatchId, batchId);
                if (leftSnapshot) rollback.set(EvalBatch::getFrozenAt, null);
                if (leftListLock) rollback.set(EvalBatch::getLockedAt, null);
                batchMapper.update(null, rollback);
            }
        }

        EvalBatchStageLog stageLog = new EvalBatchStageLog();
        stageLog.setBatchId(batchId);
        stageLog.setFromStage(fromStage);
        stageLog.setToStage(toStage);
        stageLog.setForwardFlag(forward ? FLAG_YES : FLAG_NO);
        // 顺向不记二级审批人；逆向记审批人
        stageLog.setSecondApproveBy(secondApproveBy);
        stageLog.setOperatorUserId(operatorUserId);
        stageLog.setOperateTime(now);
        stageLog.setReason(reason);
        boolean logged = stageLogMapper.insert(stageLog) > 0;
        if (!logged)throw new ServiceException("批次阶段迁移留痕失败");

        EvalBatch updated = selectExisting(batchId);
        // BR-SYS-04：批次逆向迁移属敏感操作，审计打 sensitive 标记
        bizAuditService.recordChange(SztbAuditModule.BATCH,
                forward ? SztbAuditAction.BATCH_STAGE_CHANGE : SztbAuditAction.BATCH_STAGE_REVERSE,
                BIZ_TYPE_BATCH, batchId, existing.getBatchCode(), existing, updated, !forward);
        log.info("批次阶段已迁移：batchId={}, batchCode={}, {} → {}, forward={}, operatorUserId={}, secondApproveBy={}",
                batchId, existing.getBatchCode(), fromStage, toStage, forward, operatorUserId, secondApproveBy);
        return R.to(edit, null, forward ? ACTION_STAGE_FORWARD : ACTION_STAGE_REVERSE);
    }

    /**
     * 校验归档迁回是否撞进行中批次（BR-ACAD-03 补漏）
     *
     * 归档是「让出名额」的阶段，从 archived 逆向迁回等于重新占用名额，若这段时间已有
     * 同类型新批次在跑，就会同时存在两个进行中批次。create 时的检查只管新建，这里补上。
     *
     * @param existing 当前批次
     * @param toStage 目标阶段
     * @return 不合法的原因，合法返回 null
     */
    private String validateArchivedRestore(EvalBatch existing, String toStage) {
        if (!parallelEnabled()
                && SztbBatchStages.ARCHIVED.equals(existing.getStage()) && !SztbBatchStages.ARCHIVED.equals(toStage)
                && countOtherInProgress(existing.getYearId(), existing.getBatchType(), existing.getBatchId()) > 0)
            return StringUtils.format("学年 {} 已有其它进行中的{}批次，请先将其归档再迁回本批次",
                    existing.getYearId(), existing.getBatchType());
        return null;
    }

    /**
     * 回填申请单展示字段（批次号、学年名、申请人/审批人姓名）
     *
     * 待办列表通常个位数，名称回填走批量 selectBatchIds + 逐 userId 查，避免逐行 N+1。
     *
     * @param rows 申请单 VO 列表（原地回填）
     */
    private void fillApplyDisplay(List<EvalBatchStageApplyVo> rows) {
        if (rows == null || rows.isEmpty())return;

        Map<Long, String> batchCodeById = new HashMap<>();
        Map<Long, Long> yearIdByBatch = new HashMap<>();
        Set<Long> batchIds = new HashSet<>();
        for (EvalBatchStageApplyVo row : rows) {
            if (row.getBatchId() != null)batchIds.add(row.getBatchId());
        }
        if (!batchIds.isEmpty()) {
            for (EvalBatch b : batchMapper.selectBatchIds(batchIds)) {
                if (b != null) {
                    batchCodeById.put(b.getBatchId(), b.getBatchCode());
                    yearIdByBatch.put(b.getBatchId(), b.getYearId());
                }
            }
        }

        Map<Long, String> yearNameById = new HashMap<>();
        Set<Long> yearIds = new HashSet<>(yearIdByBatch.values());
        yearIds.remove(null);
        if (!yearIds.isEmpty()) {
            for (EvalSchoolYear y : schoolYearMapper.selectBatchIds(yearIds)) {
                if (y != null)yearNameById.put(y.getYearId(), y.getYearName());
            }
        }

        Map<Long, String> userNameById = new HashMap<>();
        Set<Long> userIds = new HashSet<>();
        for (EvalBatchStageApplyVo row : rows) {
            if (row.getApplyUserId() != null)userIds.add(row.getApplyUserId());
            if (row.getApproveUserId() != null)userIds.add(row.getApproveUserId());
        }
        for (Long uid : userIds) {
            SysUser u = sysUserService.selectUserById(uid);
            userNameById.put(uid, u == null ? null : u.getUserName());
        }

        for (EvalBatchStageApplyVo row : rows) {
            row.setBatchCode(batchCodeById.get(row.getBatchId()));
            Long yearId = yearIdByBatch.get(row.getBatchId());
            row.setYearName(yearId == null ? null : yearNameById.get(yearId));
            row.setApplyUserName(userNameById.get(row.getApplyUserId()));
            row.setApproveUserName(userNameById.get(row.getApproveUserId()));
        }
    }

    /**
     * 申请单状态的中文文案（供报错信息）
     *
     * @param status 状态值
     * @return 中文文案
     */
    private String statusText(String status) {
        if (EvalBatchStageApply.STATUS_APPROVED.equals(status))return "通过";
        if (EvalBatchStageApply.STATUS_REJECTED.equals(status))return "驳回";
        if (EvalBatchStageApply.STATUS_INVALIDATED.equals(status))return "失效";
        return status;
    }

    @Override
    public TableDataInfo<EvalBatchStageLogVo> stageLogPage(EvalBatchStageLogQuery query) {
        EvalBatchStageLogQuery condition = query == null ? new EvalBatchStageLogQuery() : query;
        LambdaQueryWrapper<EvalBatchStageLog> lqw = new LambdaQueryWrapper<>();
        lqw.eq(condition.getBatchId() != null, EvalBatchStageLog::getBatchId, condition.getBatchId());
        lqw.eq(StringUtils.isNotEmpty(condition.getFromStage()), EvalBatchStageLog::getFromStage,
                condition.getFromStage());
        lqw.eq(StringUtils.isNotEmpty(condition.getToStage()), EvalBatchStageLog::getToStage, condition.getToStage());
        lqw.eq(StringUtils.isNotEmpty(condition.getForwardFlag()), EvalBatchStageLog::getForwardFlag,
                condition.getForwardFlag());
        // 最近的迁移排最前
        lqw.orderByDesc(EvalBatchStageLog::getOperateTime);
        lqw.orderByDesc(EvalBatchStageLog::getLogId);

        List<EvalBatchStageLog> list = stageLogMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<EvalBatchStageLogVo> evalBatchStageLogVos = EvalBatchStageLogMapping.INSTANCE.to(list);
        TableDataInfo<EvalBatchStageLogVo> table = new TableDataInfo<>(evalBatchStageLogVos, total);
        return table;
    }

    /**
     * 按ID取批次（本表无 del_flag，故无需过滤删除标志）
     *
     * @param batchId 批次ID
     * @return 批次，不存在返回 null
     */
    private EvalBatch selectExisting(Long batchId) {
        if (batchId == null)return null;
        LambdaQueryWrapper<EvalBatch> lqw = new LambdaQueryWrapper<>();
        lqw.eq(EvalBatch::getBatchId, batchId);
        lqw.last("limit 1");
        return batchMapper.selectOne(lqw);
    }

    /**
     * 补批次快照版本号（展示层兜底）
     *
     * {@code eval_batch.snapshot_version} 这一列在库里恒为空：冻结快照（模块 06，B 线）
     * 只写 {@code eval_snapshot} 并回填 {@code eval_submission.snapshot_id}，
     * 边界约定不允许它回写 A 线表；A 线自己也造不出这个值（版本号 =
     * {@code v + 年份 + 参数 snapshot.date}，只有冻结那一刻才知道）。前端批次列表的
     * 「快照版本」列因此全是「—」。这里改为按 batchId 批量取回该批次最新一条快照的
     * 版本号补齐，详见 {@link EvalBatchSnapshotRefMapper}。
     *
     * <p><b>只在原值为空时回填</b>：本列是批次自己的字段，种子数据里有手工灌的值
     * （{@code sql/sztb-seed-a-line-m02-batch-demo.sql} 的 v20261130），那是显式表达，
     * 不该被查询结果覆盖。
     *
     * <p><b>批次没有快照时保持为空</b>，前端落到「—」，这与「该批次确实没定格过」一致，
     * 不是数据缺失。
     *
     * @param rows 批次 VO 列表（原地回填，可为 null 或空）
     */
    private void fillSnapshotVersions(List<EvalBatchVo> rows) {
        if (rows == null || rows.isEmpty())return;

        Set<Long> batchIds = new HashSet<>();
        for (EvalBatchVo row : rows) {
            // 已有值的不查，省一次无谓的跨线读取
            if (StringUtils.isEmpty(row.getSnapshotVersion()) && row.getBatchId() != null)
                batchIds.add(row.getBatchId());
        }
        if (batchIds.isEmpty())return;

        // 一次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> versionByBatchId = new HashMap<>();
        for (Map<String, Object> row : snapshotRefMapper.selectLatestSnapshotVersions(batchIds)) {
            Object id = row.get("id");
            Object name = row.get("name");
            if (id instanceof Number && name != null)
                versionByBatchId.put(((Number) id).longValue(), name.toString());
        }
        for (EvalBatchVo row : rows) {
            if (StringUtils.isEmpty(row.getSnapshotVersion()))
                row.setSnapshotVersion(versionByBatchId.get(row.getBatchId()));
        }
    }

    /**
     * 统计同学年同类型**其它**进行中批次数（BR-ACAD-03 的通用校验）
     *
     * 进行中 = stage &lt;&gt; 'archived'。create 用 Mapper 的同名 SQL 做首检，
     * 本方法供「改类型」与「从归档迁回」两条会改变进行中集合的路径复用。
     *
     * @param yearId 学年ID
     * @param batchType 批次类型
     * @param excludeBatchId 要排除的批次ID（校验自身时传入），可为 null 表示不排除
     * @return 其它进行中批次数，>0 表示会违反 BR-ACAD-03
     */
    private long countOtherInProgress(Long yearId, String batchType, Long excludeBatchId) {
        LambdaQueryWrapper<EvalBatch> lqw = new LambdaQueryWrapper<>();
        lqw.eq(EvalBatch::getYearId, yearId);
        lqw.eq(EvalBatch::getBatchType, batchType);
        lqw.ne(EvalBatch::getStage, SztbBatchStages.ARCHIVED);
        lqw.ne(excludeBatchId != null, EvalBatch::getBatchId, excludeBatchId);
        return batchMapper.selectCount(lqw);
    }

    /**
     * 是否允许同一学年存在多个同类型进行中批次（BR-ACAD-03 开关）
     *
     * <p>读参数 {@code batch.parallelEnabled}（{@link SztbParamKeys#BATCH_PARALLEL_ENABLED}）：
     * <ul>
     *   <li>为 {@code 1/true/Y} —— 放开并行，BR-ACAD-03 的三处校验全部跳过；</li>
     *   <li>其它值或库中无此参数行 —— 回退 {@code false}，维持「同学年同类型至多一个进行中」。</li>
     * </ul>
     * 每次校验现读现判，参数在「参数管理」改完立即生效，无需重启、无需发版。
     *
     * @return true 表示允许并行
     */
    private boolean parallelEnabled() {
        boolean enabled = evalParamService.getBool(SztbParamKeys.BATCH_PARALLEL_ENABLED, false);
        if (enabled)log.debug("BR-ACAD-03 已由参数 {} 放开：允许同学年同类型批次并行",
                SztbParamKeys.BATCH_PARALLEL_ENABLED);
        return enabled;
    }

    /**
     * 校验二级审批人可用（BR-ACAD-04）
     *
     * 库里 eval_batch_stage_log.second_approve_by 是裸 bigint、**没有外键**
     * （见 sql/sztb-schema-m02-batch-ref.sql），只校验非空的话任意数字都能落库，
     * 留痕页会出现「查无此人」的审批记录，而这套系统的卖点之一就是留痕可追溯。
     *
     * 注意两点：
     * 1. ISysUserService#selectUserById 的 SQL 只有 where user_id = ?，**不过滤 del_flag**
     *    （ruoyi-system 的 SysUserMapper.xml），软删用户照样能被查出来，必须自己判；
     * 2. 这里**不要求审批人与操作人不同** —— BR-ACAD-04 原文只说「缺此人则拒绝」，
     *    且演示数据（sztb-seed-a-line-m02-batch-demo.sql 的 log 3005）审批人与操作人同为 admin。
     *    四眼原则会让单账号演示路径走不通，留作 2.0 待办。
     *
     * @param userId 二级审批人用户ID
     * @return 不可用的原因，可用返回 null
     */
    private String validateSecondApprover(Long userId) {
        if (userId == null)return "逆向迁移必须提供二级审批人";

        SysUser approver = sysUserService.selectUserById(userId);
        if (approver == null || !SYS_USER_DEL_FLAG_EXIST.equals(approver.getDelFlag()))
            return StringUtils.format("二级审批人不存在：{}", userId);
        if (!SYS_USER_STATUS_NORMAL.equals(approver.getStatus()))
            return StringUtils.format("二级审批人已停用：{}（{}）", userId, approver.getUserName());
        return null;
    }

    /**
     * 解析快照定格日（BR-ACAD-05）
     *
     * 前端传了就用前端的；没传则读参数 snapshot.date（月-日，如 11-30），
     * 年份取学年的起始年（year_code 形如 2026-2027 → 2026）。参数也没配时兜底 11-30。
     * 参数值格式不对时记警告并留空，不阻断建批次。
     *
     * @param schoolYear 批次所属学年
     * @param given 前端传入的快照定格日，可为 null
     * @return 快照定格日，无法解析返回 null
     */
    private Date resolveSnapshotDate(EvalSchoolYear schoolYear, Date given) {
        if (given != null)return given;
        String mmdd = evalParamService.getValue(SztbParamKeys.SNAPSHOT_DATE);
        if (StringUtils.isEmpty(mmdd))mmdd = DEFAULT_SNAPSHOT_MMDD;
        String yearCode = schoolYear.getYearCode();
        if (StringUtils.isEmpty(yearCode) || yearCode.length() < 4)return null;
        try {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
            format.setLenient(false);
            return format.parse(yearCode.substring(0, 4) + "-" + mmdd.trim());
        }
        catch (Exception e) {
            log.warn("快照定格日参数无法解析，本次留空：snapshot.date={}, yearCode={}", mmdd, yearCode, e);
            return null;
        }
    }

    /**
     * 校验批次各阶段时间点的先后关系
     *
     * 只有填了的才比对，允许先建批次、后补时间。
     *
     * @param batch 批次
     * @return 不合法的原因，合法返回 null
     */
    private String validatePeriod(EvalBatch batch) {
        if (batch.getFillDeadline() != null && batch.getReviewStartAt() != null
                && batch.getFillDeadline().after(batch.getReviewStartAt()))
            return "填报截止时间不能晚于评审期开始";
        if (batch.getReviewStartAt() != null && batch.getReviewEndAt() != null
                && !batch.getReviewStartAt().before(batch.getReviewEndAt()))
            return "评审期开始必须早于评审期结束";
        return null;
    }
}
