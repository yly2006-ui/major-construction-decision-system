package com.ruoyi.sztb.imp.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.batch.domain.entity.EvalBatch;
import com.ruoyi.sztb.batch.mapper.EvalBatchMapper;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.imp.domain.create.DqObjectionCreate;
import com.ruoyi.sztb.imp.domain.entity.DqObjection;
import com.ruoyi.sztb.imp.domain.query.DqObjectionQuery;
import com.ruoyi.sztb.imp.domain.update.DqObjectionReply;
import com.ruoyi.sztb.imp.domain.vo.DqObjectionIndicatorOptionVo;
import com.ruoyi.sztb.imp.domain.vo.DqObjectionVo;
import com.ruoyi.sztb.imp.mapper.DqObjectionMapper;
import com.ruoyi.sztb.imp.mapping.DqObjectionMapping;
import com.ruoyi.sztb.imp.service.IDqObjectionService;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.mapper.DimIndicatorMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IBizFileService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import com.ruoyi.sztb.support.util.SztbWorkdayUtil;

/**
 * 口径异议服务实现（模块 03 / T03-5、BR-DQ-05）
 *
 * <b>一、异议不改数据。</b>
 * 本类只有两种写入：新增异议、核复异议。**没有任何代码碰 imp_row_data 或快照表** ——
 * 这是 BR-DQ-05「异议不改动已定格快照」的落点。采纳之后的重算由教务处按流程人工推进，
 * 数据侧修正仍走 imp_batch 的「驳回 + 重传」，本表只负责留痕。
 *
 * <b>二、时限按工作日算。</b>
 * 需求原文是「教务处 5 个工作日核复」，5 这个数走参数 slaHours.objectionReplyWorkdays
 * （共享库中已有该行），换算成日期时跳过周六周日（SztbWorkdayUtil，法定节假日未建模）。
 *
 * <b>三、submission_id 已有逻辑外键校验（2026-09-29 补）。</b>
 * 它指向模块 04 填报的 eval_submission（实体
 * {@code com.ruoyi.sztb.fill.domain.entity.EvalSubmission}）。字段可空，填了就要过两道：
 * 「册子存在」与「属同一专业」—— 后者防的是「拿别专业的册子编号给自己的异议当依据」。
 * 与其他表的 T01-8 逻辑外键口径一致（全库不建物理外键）。
 *
 * <b>四、先校验、再落库。</b>
 * 所有会 return R.fail 的校验都排在第一次写库之前（同 ImpBatchServiceImpl 的纪律）：
 * {@code @Transactional} 只对异常回滚，中途 return 会把已写入的行提交掉。
 *
 * @author ocy
 */
@Service
public class DqObjectionServiceImpl implements IDqObjectionService
{
    private static final Logger log = LoggerFactory.getLogger(DqObjectionServiceImpl.class);

    /** 状态：待核复 */
    private static final String STATUS_PENDING = "pending";

    /** 状态：采纳 */
    private static final String STATUS_ACCEPTED = "accepted";

    /** 状态：不采纳 */
    private static final String STATUS_REJECTED = "rejected";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_OBJECTION = "dq_objection";

    /** 核复时限的兜底值（工作日），库中未配参数时使用 */
    private static final BigDecimal DEFAULT_REPLY_WORKDAYS = new BigDecimal("5");

    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    /** org_major / dim_indicator 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 指标编码长度上限（dq_objection.indicator_code varchar(48)） */
    private static final int INDICATOR_CODE_MAX_LENGTH = 48;

    /** 指标归属图 code → 中文名（异议下拉分组 label；与 DimIndicatorCreate 的 pageCode 语义一致） */
    private static final Map<String, String> PAGE_CODE_NAME = Map.of(
            "P05", "产业图",
            "P06", "岗位图",
            "P07", "招生图",
            "P08", "就业图",
            "P09", "能力表",
            "P10", "决策单",
            "P11", "评审任务",
            "P11a", "批次管理");

    /** 分组展示顺序：招生图/就业图置顶（异议主要针对导入数据），其余按首次出现顺序 */
    private static final List<String> GROUP_FIRST = List.of("P07", "P08");

    @Autowired
    private DqObjectionMapper objectionMapper;

    @Autowired
    private EvalBatchMapper evalBatchMapper;

    @Autowired
    private OrgMajorMapper orgMajorMapper;

    @Autowired
    private DimIndicatorMapper dimIndicatorMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizFileService bizFileService;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Autowired
    private ImpPermissionSupport permissionSupport;

    @Autowired
    private EvalSubmissionMapper evalSubmissionMapper;

    @Override
    public TableDataInfo<DqObjectionVo> pageQuery(DqObjectionQuery query) {
        DqObjectionQuery condition = query == null ? new DqObjectionQuery() : query;
        Date now = DateUtils.getNowDate();

        LambdaQueryWrapper<DqObjection> lqw = new LambdaQueryWrapper<>();
        lqw.eq(condition.getBatchId() != null, DqObjection::getBatchId, condition.getBatchId());
        lqw.eq(condition.getMajorId() != null, DqObjection::getMajorId, condition.getMajorId());
        lqw.eq(condition.getSubmissionId() != null, DqObjection::getSubmissionId,
                condition.getSubmissionId());
        lqw.eq(StringUtils.isNotEmpty(condition.getIndicatorCode()), DqObjection::getIndicatorCode,
                condition.getIndicatorCode());
        lqw.eq(condition.getApplyUserId() != null, DqObjection::getApplyUserId,
                condition.getApplyUserId());
        lqw.eq(StringUtils.isNotEmpty(condition.getReplyStatus()), DqObjection::getReplyStatus,
                condition.getReplyStatus());
        // 只看超时：仍待核复 + 时限已过（sla_due_at 为空视为没定过时限，不计入）
        if (FLAG_YES.equals(condition.getOverdueFlag()))
        {
            lqw.eq(DqObjection::getReplyStatus, STATUS_PENDING);
            lqw.isNotNull(DqObjection::getSlaDueAt);
            lqw.lt(DqObjection::getSlaDueAt, now);
        }
        // 行级收窄：专业负责人只看本专业的异议，学院管理员看本院，教务处 / 校领导 / 超管不受限
        permissionSupport.applyObjectionScope(lqw);
        // 最早提的排最前：逾期待办要先看到最老的
        lqw.orderByAsc(DqObjection::getObjectionId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DqObjection> list = objectionMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DqObjectionVo> rows = DqObjectionMapping.INSTANCE.to(list);
        fillDisplay(rows, now);
        return new TableDataInfo<>(rows, total);
    }

    @Override
    public R<DqObjectionVo> detail(Long objectionId) {
        if (objectionId == null)return R.fail("查询失败，异议ID不能为空");
        DqObjection objection = objectionMapper.selectById(objectionId);
        if (objection == null)return R.fail("查询失败，没有此异议");
        // 按 ID 直取后必须复核归属 —— 否则改一下 URL 里的 objectionId 就能看别专业的异议
        String denied = permissionSupport.objectionError(objection);
        if (denied != null)return R.fail("查询失败，" + denied);
        List<DqObjectionVo> rows = new ArrayList<>();
        rows.add(DqObjectionMapping.INSTANCE.to(objection));
        fillDisplay(rows, DateUtils.getNowDate());
        return R.ok(rows.get(0));
    }

    @Override
    public List<DqObjectionIndicatorOptionVo> indicatorOptions() {
        // 只取未删除指标，按归属图 + 编码排序；与发起校验口径一致（不过滤 status）
        LambdaQueryWrapper<DimIndicator> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimIndicator::getDelFlag, DEL_FLAG_NORMAL);
        lqw.orderByAsc(DimIndicator::getPageCode);
        lqw.orderByAsc(DimIndicator::getIndicatorCode);
        List<DimIndicator> indicators = dimIndicatorMapper.selectList(lqw);

        // 按归属图分组（LinkedHashMap 保持首次出现顺序），空 pageCode 归「其他」
        Map<String, List<DimIndicator>> byPage = new LinkedHashMap<>();
        for (DimIndicator ind : indicators)
        {
            String key = StringUtils.isEmpty(ind.getPageCode()) ? "other" : ind.getPageCode();
            byPage.computeIfAbsent(key, k -> new ArrayList<>()).add(ind);
        }

        // 分组顺序：招生图 P07 / 就业图 P08 置顶，其余按首次出现顺序
        List<String> orderedKeys = new ArrayList<>();
        for (String first : GROUP_FIRST)
        {
            if (byPage.containsKey(first))orderedKeys.add(first);
        }
        for (String key : byPage.keySet())
        {
            if (!orderedKeys.contains(key))orderedKeys.add(key);
        }

        List<DqObjectionIndicatorOptionVo> result = new ArrayList<>();
        for (String key : orderedKeys)
        {
            String groupName = PAGE_CODE_NAME.getOrDefault(key, "其他");
            for (DimIndicator ind : byPage.get(key))
            {
                result.add(new DqObjectionIndicatorOptionVo(
                        ind.getIndicatorCode(), ind.getIndicatorName(), groupName));
            }
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<DqObjectionVo> create(DqObjectionCreate create) {
        // ---------- 第一阶段：全部是只读校验，任何一条不过都还没写库 ----------

        if (create == null || create.getBatchId() == null)
            return R.fail("发起失败，评审批次不能为空");

        EvalBatch batch = evalBatchMapper.selectById(create.getBatchId());
        if (batch == null)
            return R.fail(StringUtils.format("发起失败，评审批次不存在：{}", create.getBatchId()));

        OrgMajor major = orgMajorMapper.selectById(create.getMajorId());
        if (major == null || !DEL_FLAG_NORMAL.equals(major.getDelFlag()))
            return R.fail(StringUtils.format("发起失败，专业不存在或已删除：{}", create.getMajorId()));

        // 代别专业发起要拦在写库之前：入参里的 majorId 必须是本人范围内的专业
        String denied = permissionSupport.majorError(create.getMajorId());
        if (denied != null)return R.fail("发起失败，" + denied);

        // 提报册可选，填了就必须存在、且属同一专业（逻辑外键，全库不建物理外键）
        if (create.getSubmissionId() != null)
        {
            EvalSubmission submission = evalSubmissionMapper.selectById(create.getSubmissionId());
            if (submission == null)
                return R.fail(StringUtils.format("发起失败，提报册不存在：{}",
                        create.getSubmissionId()));
            if (!create.getMajorId().equals(submission.getMajorId()))
                return R.fail(StringUtils.format("发起失败，提报册 {} 属于专业 {}，与本次异议的专业 {} 不一致",
                        create.getSubmissionId(), submission.getMajorId(), create.getMajorId()));
        }

        // 指标编码可选，填了就必须能在指标字典里找到（逻辑外键，全库不建物理外键）
        if (StringUtils.isNotEmpty(create.getIndicatorCode()))
        {
            if (create.getIndicatorCode().length() > INDICATOR_CODE_MAX_LENGTH)
                return R.fail(StringUtils.format("发起失败，指标编码长度不能超过 {} 个字符",
                        INDICATOR_CODE_MAX_LENGTH));
            LambdaQueryWrapper<DimIndicator> indicatorLqw = new LambdaQueryWrapper<>();
            indicatorLqw.eq(DimIndicator::getIndicatorCode, create.getIndicatorCode());
            indicatorLqw.eq(DimIndicator::getDelFlag, DEL_FLAG_NORMAL);
            if (dimIndicatorMapper.selectCount(indicatorLqw) <= 0)
                return R.fail(StringUtils.format("发起失败，指标编码在指标字典中不存在：{}",
                        create.getIndicatorCode()));
        }

        // 佐证附件可选，传了就必须是真的（附件是逻辑删除的，取不到等于不存在）
        if (create.getFileId() != null
                && bizFileService.selectBizFileById(create.getFileId()) == null)
            return R.fail(StringUtils.format("发起失败，佐证附件不存在：{}", create.getFileId()));

        // 同一（批次, 专业, 指标）只允许一条待核复的异议：待核复期间重复发起，
        // 5 个工作日的时限与逾期清单就失去意义了
        if (countPending(create) > 0)
            return R.fail("发起失败，该专业对同一指标已有一条待核复的异议，请等待教务处核复"
                    + "（如需补充依据，可先联系教务处）");

        // ---------- 第二阶段：落库，从这里起只可能成功或整笔回滚 ----------

        Date now = DateUtils.getNowDate();
        int workdays = resolveReplyWorkdays();

        DqObjection objection = new DqObjection();
        objection.setBatchId(create.getBatchId());
        objection.setMajorId(create.getMajorId());
        objection.setSubmissionId(create.getSubmissionId());
        objection.setIndicatorCode(emptyToNull(create.getIndicatorCode()));
        objection.setContent(create.getContent());
        objection.setFileId(create.getFileId());
        // 发起人取当前登录用户，不接受前端传入 —— 留痕字段让别人代填，留痕就失去意义
        objection.setApplyUserId(SecurityUtils.getUserId());
        objection.setApplyTime(now);
        objection.setSlaDueAt(SztbWorkdayUtil.plusWorkdays(now, workdays));
        objection.setReplyStatus(STATUS_PENDING);
        objection.setRemark(create.getRemark());

        if (objectionMapper.insert(objection) <= 0)
            throw new ServiceException("发起异议失败，写入异常");

        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.OBJECTION_APPLY,
                BIZ_TYPE_OBJECTION, objection.getObjectionId(), bizKey(objection), null, objection,
                false);
        log.info("口径异议已发起：objectionId={}, batchId={}, majorId={}, indicatorCode={}, 核复时限={}",
                objection.getObjectionId(), create.getBatchId(), create.getMajorId(),
                create.getIndicatorCode(), objection.getSlaDueAt());

        List<DqObjectionVo> rows = new ArrayList<>();
        rows.add(DqObjectionMapping.INSTANCE.to(objection));
        fillDisplay(rows, now);
        return R.ok(rows.get(0), StringUtils.format("发起成功，教务处应在 {} 前核复（{} 个工作日）",
                DateUtils.parseDateToStr(DateUtils.YYYY_MM_DD, objection.getSlaDueAt()), workdays));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> reply(Long objectionId, DqObjectionReply reply) {
        if (objectionId == null)return R.fail("核复失败，异议ID不能为空");
        DqObjection existing = objectionMapper.selectById(objectionId);
        if (existing == null)return R.fail("核复失败，没有此异议");
        // 归属复核排在状态校验之前：核复本来就只授给教务处（不受限），这道检查是防着
        // 以后把权限下放给学院管理员时漏配收窄，属于提前埋好的那道关
        String denied = permissionSupport.objectionError(existing);
        if (denied != null)return R.fail("核复失败，" + denied);

        // 进入事务后复核状态：重复点击的第二次会走到这里被拦下
        if (!STATUS_PENDING.equals(existing.getReplyStatus()))
            return R.fail(StringUtils.format("核复失败，该异议已核复（当前状态 {}），请勿重复核复",
                    existing.getReplyStatus()));

        String target = reply == null ? null : reply.getReplyStatus();
        if (!STATUS_ACCEPTED.equals(target) && !STATUS_REJECTED.equals(target))
            return R.fail(StringUtils.format(
                    "核复失败，核复结论只能是 {} 或 {}（不接受改回待核复），实际传入：{}",
                    STATUS_ACCEPTED, STATUS_REJECTED, target));
        // 结论值必须还在字典里，否则前端拿不到中文标签
        if (sztbDictMapper.existsDictValue(SztbDictTypes.OBJECTION_STATUS, target) == null)
            return R.fail(StringUtils.format("核复失败，核复结论不在字典 eval_objection_status 中：{}",
                    target));

        DqObjection update = new DqObjection();
        update.setObjectionId(objectionId);
        update.setReplyStatus(target);
        update.setReplyContent(reply.getReplyContent());
        update.setReplyUserId(SecurityUtils.getUserId());
        update.setReplyTime(DateUtils.getNowDate());
        if (objectionMapper.updateById(update) <= 0)
            throw new ServiceException("核复异议失败");

        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.OBJECTION_REPLY,
                BIZ_TYPE_OBJECTION, objectionId, bizKey(existing), existing,
                objectionMapper.selectById(objectionId), false);
        log.info("口径异议已核复：objectionId={}, 结论={}, 核复人={}（不改动任何已定格数据，BR-DQ-05）",
                objectionId, target, update.getReplyUserId());
        return R.ok(null, STATUS_ACCEPTED.equals(target) ? "已采纳" : "已不采纳");
    }

    /**
     * 统计同一（批次, 专业, 指标）下待核复的异议数
     *
     * 指标编码为空时要走 isNull 而不是 eq —— MyBatis-Plus 的 eq(列, null) 会生成
     * {@code = null}，在 SQL 里恒不成立，那样「不针对具体指标的异议」就永远查不出重复。
     *
     * @param create 发起参数
     * @return 条数
     */
    private long countPending(DqObjectionCreate create)
    {
        LambdaQueryWrapper<DqObjection> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DqObjection::getBatchId, create.getBatchId());
        lqw.eq(DqObjection::getMajorId, create.getMajorId());
        lqw.eq(DqObjection::getReplyStatus, STATUS_PENDING);
        if (StringUtils.isEmpty(create.getIndicatorCode()))lqw.isNull(DqObjection::getIndicatorCode);
        else lqw.eq(DqObjection::getIndicatorCode, create.getIndicatorCode());
        return objectionMapper.selectCount(lqw);
    }

    /**
     * 解析核复时限（工作日）
     *
     * @return 工作日数；参数取不到时回退 {@link #DEFAULT_REPLY_WORKDAYS}
     */
    private int resolveReplyWorkdays()
    {
        BigDecimal configured = evalParamService.getDecimal(
                SztbParamKeys.SLA_OBJECTION_REPLY_WORKDAYS, DEFAULT_REPLY_WORKDAYS);
        BigDecimal workdays = configured == null ? DEFAULT_REPLY_WORKDAYS : configured;
        int value = workdays.intValue();
        if (value <= 0)
        {
            log.warn("参数 {} 配成了非正数（{}），本次核复时限回退默认值 {} 个工作日",
                    SztbParamKeys.SLA_OBJECTION_REPLY_WORKDAYS, workdays, DEFAULT_REPLY_WORKDAYS);
            return DEFAULT_REPLY_WORKDAYS.intValue();
        }
        return value;
    }

    /**
     * 批量回填展示字段：专业名称 / 发起人姓名 / 核复人姓名 / 是否超时未核复
     *
     * 整页各一次批量查询，与行数无关（不要在循环里逐条查）。
     * 超时标记在内存里按当前时刻算，不额外查库。
     *
     * @param rows 异议行数据（可为 null 或空，此时不做任何事）
     * @param now 当前时刻（超时比对的基准，整页共用一个避免同一页出现两种判断结果）
     */
    private void fillDisplay(List<DqObjectionVo> rows, Date now)
    {
        if (StringUtils.isEmpty(rows))return;

        Set<Long> majorIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (DqObjectionVo vo : rows)
        {
            if (vo.getMajorId() != null)majorIds.add(vo.getMajorId());
            if (vo.getApplyUserId() != null)userIds.add(vo.getApplyUserId());
            if (vo.getReplyUserId() != null)userIds.add(vo.getReplyUserId());
        }

        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> userNames = orgNameService.userNames(userIds);

        for (DqObjectionVo vo : rows)
        {
            vo.setMajorName(majorNames.get(vo.getMajorId()));
            vo.setApplyUserName(userNames.get(vo.getApplyUserId()));
            vo.setReplyUserName(userNames.get(vo.getReplyUserId()));
            vo.setOverdueFlag(isOverdue(vo, now) ? FLAG_YES : "0");
        }
    }

    /**
     * 是否已超时未核复
     *
     * 只有仍待核复的异议才谈得上超时 —— 事后补核复的不算逾期，
     * 否则逾期清单会与「教务处 5 个工作日内核复」的考核口径打架。
     *
     * @param vo 异议行
     * @param now 当前时刻
     * @return true 表示已超时未核复
     */
    private boolean isOverdue(DqObjectionVo vo, Date now)
    {
        return STATUS_PENDING.equals(vo.getReplyStatus()) && vo.getSlaDueAt() != null
                && vo.getSlaDueAt().before(now);
    }

    /**
     * 空串转 null（库里文本列的惯例是「未赋值存 null」）
     *
     * @param text 文本
     * @return 空串返回 null，否则原样返回
     */
    private String emptyToNull(String text)
    {
        return StringUtils.isEmpty(text) ? null : text;
    }

    /**
     * 审计日志里的业务标识：专业 + 指标编码（认不出指标时退回批次）
     *
     * @param objection 异议
     * @return 业务标识
     */
    private String bizKey(DqObjection objection)
    {
        return StringUtils.format("major:{}/{}", objection.getMajorId(),
                StringUtils.isEmpty(objection.getIndicatorCode()) ? "批次 " + objection.getBatchId()
                        : objection.getIndicatorCode());
    }
}
