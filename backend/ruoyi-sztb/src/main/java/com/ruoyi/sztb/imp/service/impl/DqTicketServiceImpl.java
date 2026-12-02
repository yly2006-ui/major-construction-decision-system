package com.ruoyi.sztb.imp.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.sztb.imp.domain.create.DqTicketDispatch;
import com.ruoyi.sztb.imp.domain.entity.DqTicket;
import com.ruoyi.sztb.imp.domain.entity.ImpBatch;
import com.ruoyi.sztb.imp.domain.entity.ImpErrorRow;
import com.ruoyi.sztb.imp.domain.query.DqTicketQuery;
import com.ruoyi.sztb.imp.domain.update.DqTicketClose;
import com.ruoyi.sztb.imp.domain.vo.DqTicketImportBatchVo;
import com.ruoyi.sztb.imp.domain.vo.DqTicketStatsVo;
import com.ruoyi.sztb.imp.domain.vo.DqTicketVo;
import com.ruoyi.sztb.imp.mapper.DqTicketMapper;
import com.ruoyi.sztb.imp.mapper.ImpBatchMapper;
import com.ruoyi.sztb.imp.mapper.ImpErrorRowMapper;
import com.ruoyi.sztb.imp.mapping.DqTicketMapping;
import com.ruoyi.sztb.imp.mapping.ImpBatchMapping;
import com.ruoyi.sztb.imp.parse.ImpTemplateColumns;
import com.ruoyi.sztb.imp.service.IDqTicketService;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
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
 * 脏数据工单服务实现（模块 03 / T03-4、BR-DQ-03）
 *
 * <b>一、派单为什么要分组。</b>
 * 一份 Excel 失败几百行是常态，逐行建单会让工单列表被同一类问题淹没，闭环率也失去意义。
 * 分组键取 (专业, 命中规则)：同一专业、同一条校验规则没过的行，本质上是**同一个问题**
 * （如「软件工程的专业编码全部填错」），交给同一个责任人，一句办理说明就能讲清。
 *
 * <b>二、专业ID 从哪里来。</b>
 * imp_error_row 只存 raw_json（原样行内容），没有 major_id 列，所以派单时从
 * raw_json 的「专业编码」列反查 org_major。识别不出来的（多是「专业编码不存在」这类
 * 枚举错误本身）留 null，工单照常派 —— 这类工单按 (null, 规则) 归并，不会散成一行一单。
 *
 * <b>三、先校验、再落库。</b>
 * 所有会 return R.fail 的校验都排在第一次写库之前（同 ImpBatchServiceImpl 的纪律）：
 * {@code @Transactional} 只对异常回滚，中途 return 会把已写入的行提交掉。
 * 落库阶段唯一可能的中途失败是「失败行被并发派给了别的工单」，那种情况抛
 * ServiceException 整笔回滚。
 *
 * <b>四、并发靠条件更新。</b>
 * 回填 imp_error_row.ticket_id 走 {@code where ticket_id is null} 的条件更新，
 * 影响行数与预期不符即回滚。这比「先查后写」可靠：两个教务处同时派同一批行时，
 * 后到的那笔会被拦下，而不是覆盖前一笔。
 *
 * <b>五、升级是人工动作。</b>
 * 1.0 没有定时任务驱动 SLA（eval_sla_task 的调度留到 2.0），超时工单靠
 * overdueFlag 筛选出来由教务处点升级，因此升级接口**只接受已超时未闭环的工单**，
 * 否则升级会失去含义。
 *
 * @author ocy
 */
@Service
public class DqTicketServiceImpl implements IDqTicketService
{
    private static final Logger log = LoggerFactory.getLogger(DqTicketServiceImpl.class);

    /** 状态：待处理 */
    private static final String STATUS_OPEN = "open";

    /** 状态：处理中 */
    private static final String STATUS_PROCESSING = "processing";

    /** 状态：已闭环 */
    private static final String STATUS_CLOSED = "closed";

    /** 状态：已升级 */
    private static final String STATUS_ESCALATED = "escalated";

    /** 未闭环的三种状态（超时筛选口径，与 DqTicketMapper.xml 的 unclosedStatus 保持一致） */
    private static final List<String> UNCLOSED_STATUSES =
            List.of(STATUS_OPEN, STATUS_PROCESSING, STATUS_ESCALATED);

    /** 优先级：中（默认） */
    private static final String PRIORITY_NORMAL = "normal";

    /** 升级层级上限：1（列注释「0正常 1提醒上级」） */
    private static final int ESCALATE_LEVEL_MAX = 1;

    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    /** 导入数据类型：招生 */
    private static final String DATA_TYPE_ENROLL = "enroll";

    /** 导入数据类型：就业 */
    private static final String DATA_TYPE_EMPLOY = "employ";

    /** 导入数据类型：人事基础 */
    private static final String DATA_TYPE_HR = "hr";

    /** 源头部门：招生/就业数据的来源部门 */
    private static final String DEPT_ADMISSION = "招就处";

    /** 源头部门：人事基础数据的来源部门 */
    private static final String DEPT_HR = "人事处";

    /** 源头部门兜底：其余数据类型归教务处 */
    private static final String DEPT_ACADEMIC = "教务处";

    /** 工单编号前缀 */
    private static final String CODE_PREFIX = "DQ-";

    /** 工单编号日期段格式 */
    private static final String CODE_DATE_PATTERN = "yyyyMMdd";

    /** 工单编号每日序号最多试探次数（当日超过这个数要换编号规则，先抛错让人发现） */
    private static final int CODE_GENERATE_MAX_TRY = 999;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_TICKET = "dq_ticket";

    /** 整改时限的兜底值（工作日），库中未配参数时使用 */
    private static final BigDecimal DEFAULT_TICKET_WORKDAYS = new BigDecimal("5");

    /** 标题长度上限（dq_ticket.title varchar(200)） */
    private static final int TITLE_MAX_LENGTH = 200;

    /** 问题描述的样例行数上限（全量明细仍在 imp_error_row） */
    private static final int CONTENT_SAMPLE_LIMIT = 10;

    /** 问题描述长度上限（dq_ticket.content varchar(1000)） */
    private static final int CONTENT_MAX_LENGTH = 1000;

    /** 闭环率保留位数 */
    private static final int RATE_SCALE = 2;

    /** org_major 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** sys_user 未删除 */
    private static final String SYS_USER_DEL_FLAG_EXIST = "0";

    /** sys_user 正常状态 */
    private static final String SYS_USER_STATUS_NORMAL = "0";

    @Autowired
    private DqTicketMapper ticketMapper;

    @Autowired
    private ImpErrorRowMapper errorRowMapper;

    @Autowired
    private ImpBatchMapper batchMapper;

    @Autowired
    private OrgMajorMapper orgMajorMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private IBizFileService bizFileService;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ImpPermissionSupport permissionSupport;

    @Override
    public TableDataInfo<DqTicketVo> pageQuery(DqTicketQuery query) {
        DqTicketQuery condition = query == null ? new DqTicketQuery() : query;
        Date now = DateUtils.getNowDate();

        LambdaQueryWrapper<DqTicket> lqw = new LambdaQueryWrapper<>();
        lqw.like(StringUtils.isNotEmpty(condition.getTicketCode()), DqTicket::getTicketCode,
                condition.getTicketCode());
        lqw.eq(condition.getImportId() != null, DqTicket::getImportId, condition.getImportId());
        lqw.eq(condition.getMajorId() != null, DqTicket::getMajorId, condition.getMajorId());
        lqw.eq(StringUtils.isNotEmpty(condition.getRuleCode()), DqTicket::getRuleCode,
                condition.getRuleCode());
        lqw.eq(condition.getOwnerUserId() != null, DqTicket::getOwnerUserId,
                condition.getOwnerUserId());
        lqw.like(StringUtils.isNotEmpty(condition.getOwnerDept()), DqTicket::getOwnerDept,
                condition.getOwnerDept());
        lqw.eq(StringUtils.isNotEmpty(condition.getTicketStatus()), DqTicket::getTicketStatus,
                condition.getTicketStatus());
        lqw.eq(StringUtils.isNotEmpty(condition.getPriority()), DqTicket::getPriority,
                condition.getPriority());
        // 只看超时：未闭环 + 定过时限 + 时限已过（sla_due_at 为空视为没定过时限，不计入）
        if (FLAG_YES.equals(condition.getOverdueFlag()))
        {
            lqw.in(DqTicket::getTicketStatus, UNCLOSED_STATUSES);
            lqw.isNotNull(DqTicket::getSlaDueAt);
            lqw.lt(DqTicket::getSlaDueAt, now);
        }
        // 行级收窄：专业负责人只看本专业**或自己名下**的工单，学院管理员看本院，
        // 教务处 / 校领导 / 超管不受限。必须在排序之前加上。
        permissionSupport.applyTicketScope(lqw);
        // 最近派的排最前
        lqw.orderByDesc(DqTicket::getTicketId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DqTicket> list = ticketMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DqTicketVo> rows = DqTicketMapping.INSTANCE.to(list);
        fillDisplay(rows);
        return new TableDataInfo<>(rows, total);
    }

    @Override
    public R<DqTicketVo> detail(Long ticketId) {
        if (ticketId == null)return R.fail("查询失败，工单ID不能为空");
        DqTicket ticket = ticketMapper.selectById(ticketId);
        if (ticket == null)return R.fail("查询失败，没有此工单");
        // 按 ID 直取后必须复核归属 —— 否则改一下 URL 里的 ticketId 就能看别专业的工单
        String denied = permissionSupport.ticketError(ticket);
        if (denied != null)return R.fail("查询失败，" + denied);
        List<DqTicketVo> rows = new ArrayList<>();
        rows.add(DqTicketMapping.INSTANCE.to(ticket));
        fillDisplay(rows);
        return R.ok(rows.get(0));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<List<DqTicketVo>> dispatch(DqTicketDispatch create) {
        // ---------- 第一阶段：全部是只读校验，任何一条不过都还没写库 ----------

        if (create == null || create.getImportId() == null)
            return R.fail("派单失败，导入批次ID不能为空");

        ImpBatch batch = batchMapper.selectById(create.getImportId());
        if (batch == null)
            return R.fail(StringUtils.format("派单失败，导入批次不存在：{}", create.getImportId()));

        String ownerErr = validateOwner(create.getOwnerUserId());
        if (ownerErr != null)return R.fail("派单失败，" + ownerErr);

        String priority = StringUtils.isEmpty(create.getPriority()) ? PRIORITY_NORMAL
                : create.getPriority();
        if (sztbDictMapper.existsDictValue(SztbDictTypes.TICKET_PRIORITY, priority) == null)
            return R.fail(StringUtils.format("派单失败，优先级非法：{}（字典 eval_priority）", priority));

        if (StringUtils.isNotEmpty(create.getRuleCode())
                && sztbDictMapper.existsDictValue(SztbDictTypes.DQ_RULE, create.getRuleCode()) == null)
            return R.fail(StringUtils.format("派单失败，命中规则非法：{}（字典 eval_dq_rule）",
                    create.getRuleCode()));

        Integer workdays = resolveWorkdays(create.getSlaWorkdays());
        if (workdays == null || workdays <= 0)
            return R.fail("派单失败，整改时限必须是正整数个工作日");

        List<ImpErrorRow> rows = selectDispatchableRows(create);
        if (rows.isEmpty())
            return R.fail(StringUtils.format(
                    "派单失败，批次 {} 下没有可派单的失败行（可能该批次没有失败行，或选中的行都已生成工单）",
                    create.getImportId()));

        // ---------- 第二阶段：落库，从这里起只可能成功或整笔回滚 ----------

        Date now = DateUtils.getNowDate();
        Date slaDueAt = SztbWorkdayUtil.plusWorkdays(now, workdays);
        Map<String, Long> majorIdByCode = loadMajorIdByCode();
        Map<Long, String> majorNameById = loadMajorNameById();
        String ownerDept = StringUtils.isEmpty(create.getOwnerDept())
                ? deriveOwnerDept(batch.getDataType()) : create.getOwnerDept();

        List<DqTicket> createdTickets = new ArrayList<>();
        int boundRows = 0;
        for (Map.Entry<TicketGroup, List<ImpErrorRow>> group : groupByMajorAndRule(rows,
                majorIdByCode).entrySet())
        {
            TicketGroup key = group.getKey();
            List<ImpErrorRow> groupRows = group.getValue();

            DqTicket ticket = assembleTicket(create, key, majorNameById.get(key.majorId),
                    groupRows, priority, ownerDept, slaDueAt, now);
            if (ticketMapper.insert(ticket) <= 0)
                throw new ServiceException("派单失败，写入工单异常");

            bindRows(groupRows, ticket.getTicketId());

            bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.TICKET_DISPATCH,
                    BIZ_TYPE_TICKET, ticket.getTicketId(), ticket.getTicketCode(), null, ticket, false);

            createdTickets.add(ticket);
            boundRows += groupRows.size();
        }

        List<DqTicketVo> created = DqTicketMapping.INSTANCE.to(createdTickets);
        fillDisplay(created);

        log.info("脏数据工单派单完成：importId={}, 工单数={}, 覆盖失败行={}, 责任人={}, 责任部门={}, 时限={}",
                create.getImportId(), created.size(), boundRows, create.getOwnerUserId(), ownerDept,
                slaDueAt);
        return R.ok(created, StringUtils.format("派单成功，生成 {} 张工单，覆盖 {} 条失败行",
                created.size(), boundRows));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> start(Long ticketId) {
        if (ticketId == null)return R.fail("操作失败，工单ID不能为空");
        DqTicket existing = ticketMapper.selectById(ticketId);
        if (existing == null)return R.fail("操作失败，没有此工单");

        // 归属复核排在状态校验**之前**，是有意为之：反过来的话，报错文案会随工单状态变化，
        // 等于让人靠试探摸出「别人这张单是 open 还是 closed」
        String denied = permissionSupport.ticketError(existing);
        if (denied != null)return R.fail("操作失败，" + denied);

        // 进入事务后复核状态：重复点击的第二次会走到这里被拦下
        if (STATUS_CLOSED.equals(existing.getTicketStatus()))
            return R.fail("操作失败，该工单已闭环");
        if (STATUS_PROCESSING.equals(existing.getTicketStatus()))
            return R.fail("操作失败，该工单已在处理中，请勿重复操作");
        if (!STATUS_OPEN.equals(existing.getTicketStatus()))
            return R.fail(StringUtils.format(
                    "操作失败，工单当前状态是 {}。已升级的工单不再回到处理中，办完直接闭环即可",
                    existing.getTicketStatus()));

        DqTicket update = new DqTicket();
        update.setTicketId(ticketId);
        update.setTicketStatus(STATUS_PROCESSING);
        if (ticketMapper.updateById(update) <= 0)throw new ServiceException("工单开始处理失败");

        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.TICKET_HANDLE,
                BIZ_TYPE_TICKET, ticketId, existing.getTicketCode(), existing,
                ticketMapper.selectById(ticketId), false);
        log.info("工单已开始处理：ticketId={}, ticketCode={}", ticketId, existing.getTicketCode());
        return R.ok(null, "已开始处理");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> close(Long ticketId, DqTicketClose close) {
        if (ticketId == null)return R.fail("闭环失败，工单ID不能为空");
        DqTicket existing = ticketMapper.selectById(ticketId);
        if (existing == null)return R.fail("闭环失败，没有此工单");
        // 同上：归属复核先于状态校验
        String denied = permissionSupport.ticketError(existing);
        if (denied != null)return R.fail("闭环失败，" + denied);
        if (STATUS_CLOSED.equals(existing.getTicketStatus()))
            return R.fail("闭环失败，该工单已闭环，请勿重复闭环");

        Long evidenceFileId = close == null ? null : close.getCloseEvidenceFileId();
        if (evidenceFileId != null)
        {
            // 附件是逻辑删除的，取不到等于不存在；佐证可以不传，但传了就必须是真的
            BizFile evidence = bizFileService.selectBizFileById(evidenceFileId);
            if (evidence == null)
                return R.fail(StringUtils.format("闭环失败，佐证附件不存在：{}", evidenceFileId));
        }

        DqTicket update = new DqTicket();
        update.setTicketId(ticketId);
        update.setTicketStatus(STATUS_CLOSED);
        update.setCloseTime(DateUtils.getNowDate());
        update.setCloseEvidenceFileId(evidenceFileId);
        // updateById 忽略 null 字段：不传办理说明时，不会覆盖派单时写下的 remark
        if (close != null)update.setRemark(close.getRemark());
        if (ticketMapper.updateById(update) <= 0)throw new ServiceException("工单闭环失败");

        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.TICKET_CLOSE,
                BIZ_TYPE_TICKET, ticketId, existing.getTicketCode(), existing,
                ticketMapper.selectById(ticketId), false);
        log.info("工单已闭环：ticketId={}, ticketCode={}, 佐证附件={}", ticketId, existing.getTicketCode(),
                evidenceFileId);
        return R.ok(null, "已闭环");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> escalate(Long ticketId) {
        if (ticketId == null)return R.fail("升级失败，工单ID不能为空");
        DqTicket existing = ticketMapper.selectById(ticketId);
        if (existing == null)return R.fail("升级失败，没有此工单");
        // 同上：归属复核先于状态校验
        String denied = permissionSupport.ticketError(existing);
        if (denied != null)return R.fail("升级失败，" + denied);
        if (STATUS_CLOSED.equals(existing.getTicketStatus()))
            return R.fail("升级失败，该工单已闭环，无需升级");

        int level = existing.getEscalateLevel() == null ? 0 : existing.getEscalateLevel();
        if (level >= ESCALATE_LEVEL_MAX)
            return R.fail("升级失败，该工单已升级过（升级层级上限 1），请直接办理并闭环");

        Date now = DateUtils.getNowDate();
        if (existing.getSlaDueAt() == null || !existing.getSlaDueAt().before(now))
            return R.fail(StringUtils.format(
                    "升级失败，该工单尚未超时（时限 {}），1.0 只允许升级已超时未闭环的工单",
                    existing.getSlaDueAt() == null ? "未设置" : DateUtils
                            .parseDateToStr(DateUtils.YYYY_MM_DD_HH_MM_SS, existing.getSlaDueAt())));

        DqTicket update = new DqTicket();
        update.setTicketId(ticketId);
        update.setTicketStatus(STATUS_ESCALATED);
        update.setEscalateLevel(ESCALATE_LEVEL_MAX);
        if (ticketMapper.updateById(update) <= 0)throw new ServiceException("工单升级失败");

        bizAuditService.recordChange(SztbAuditModule.IMPORT, SztbAuditAction.TICKET_ESCALATE,
                BIZ_TYPE_TICKET, ticketId, existing.getTicketCode(), existing,
                ticketMapper.selectById(ticketId), false);
        log.warn("工单已升级（超时未闭环）：ticketId={}, ticketCode={}, 时限={}", ticketId,
                existing.getTicketCode(), existing.getSlaDueAt());
        return R.ok(null, "已升级，请提醒上级关注");
    }

    @Override
    public R<DqTicketStatsVo> stats(Long importId, Long ownerUserId) {
        // 受限账号不能走 countGroupByStatus / countOverdue 那条路 —— 它们只按
        // importId / ownerUserId 过滤，收窄不了行级范围，算出来的闭环率是全校口径。
        // 改为逐状态 count，与列表用同一套收窄规则，避免两处口径漂移。
        ImpPermissionSupport.Scope scope = permissionSupport.currentScope();
        if (!scope.unrestricted())return R.ok(buildScopedStats(importId, ownerUserId, scope));

        DqTicketStatsVo stats = new DqTicketStatsVo();
        stats.setOpen(0);
        stats.setProcessing(0);
        stats.setEscalated(0);
        stats.setClosed(0);

        for (Map<String, Object> row : ticketMapper.countGroupByStatus(importId, ownerUserId))
        {
            int count = toInt(row.get("c"));
            String status = row.get("k") == null ? null : String.valueOf(row.get("k"));
            if (STATUS_OPEN.equals(status))stats.setOpen(count);
            else if (STATUS_PROCESSING.equals(status))stats.setProcessing(count);
            else if (STATUS_ESCALATED.equals(status))stats.setEscalated(count);
            else if (STATUS_CLOSED.equals(status))stats.setClosed(count);
            else log.warn("工单统计遇到未知状态，未计入分项：status={}, count={}", status, count);
        }

        stats.setOverdue(toInt(ticketMapper.countOverdue(importId, ownerUserId)));
        return R.ok(finishStats(stats));
    }

    @Override
    public List<DqTicketImportBatchVo> importBatchOptions()
    {
        // 两步查询，不是 N+1：先去重取「我范围内有工单的批次ID」，再一次性把批次捞回来。
        // 收窄复用列表/统计那套 applyTicketScope —— imp_batch 自身没有 college_id / major_id
        // （见 ImpPermissionSupport 类注释），批次归属只能从工单反查，口径必须与列表同源，
        // 否则下拉里会出现「选得中却查不出」的批次。
        LambdaQueryWrapper<DqTicket> lqw = new LambdaQueryWrapper<>();
        lqw.select(DqTicket::getImportId);
        lqw.isNotNull(DqTicket::getImportId);
        permissionSupport.applyTicketScope(lqw);
        lqw.groupBy(DqTicket::getImportId);

        List<Long> importIds = new ArrayList<>();
        for (DqTicket ticket : ticketMapper.selectList(lqw))
        {
            importIds.add(ticket.getImportId());
        }
        // 受限但两个绑定都解析不出来时，applyTicketScope 加的是恒假条件，这里自然为空 ——
        // fail-closed 由那一处兜，不在本方法再判一次。in 传空集合会拼出 `in ()` 语法错误，故提前挡掉。
        if (importIds.isEmpty())return new ArrayList<>();

        LambdaQueryWrapper<ImpBatch> batchQuery = new LambdaQueryWrapper<>();
        batchQuery.in(ImpBatch::getImportId, importIds);
        // 与 /sztb/imp/import/list 同口径：最近上传的排最前
        batchQuery.orderByDesc(ImpBatch::getImportId);
        return ImpBatchMapping.INSTANCE.toImportBatchOptions(batchMapper.selectList(batchQuery));
    }

    /**
     * 受限账号的统计：逐状态 count，每个 count 都带上同一套行级条件
     *
     * @param importId 导入批次ID，可空
     * @param ownerUserId 责任人ID，可空
     * @param scope 已解析的收窄范围
     * @return 统计结果
     */
    private DqTicketStatsVo buildScopedStats(Long importId, Long ownerUserId,
            ImpPermissionSupport.Scope scope)
    {
        DqTicketStatsVo stats = new DqTicketStatsVo();
        stats.setOpen(scopedCount(importId, ownerUserId, scope, STATUS_OPEN, false));
        stats.setProcessing(scopedCount(importId, ownerUserId, scope, STATUS_PROCESSING, false));
        stats.setEscalated(scopedCount(importId, ownerUserId, scope, STATUS_ESCALATED, false));
        stats.setClosed(scopedCount(importId, ownerUserId, scope, STATUS_CLOSED, false));
        stats.setOverdue(scopedCount(importId, ownerUserId, scope, null, true));
        return finishStats(stats);
    }

    /**
     * 在受限范围内按状态（或按超时口径）统计工单数
     *
     * @param importId 导入批次ID，可空
     * @param ownerUserId 责任人ID，可空
     * @param scope 已解析的收窄范围（复用，不重复解析归属）
     * @param status 目标状态；overdueOnly 为 true 时忽略
     * @param overdueOnly true=统计超时未闭环的工单；false=按 status 统计
     * @return 条数
     */
    private int scopedCount(Long importId, Long ownerUserId, ImpPermissionSupport.Scope scope,
            String status, boolean overdueOnly)
    {
        LambdaQueryWrapper<DqTicket> lqw = new LambdaQueryWrapper<>();
        lqw.eq(importId != null, DqTicket::getImportId, importId);
        lqw.eq(ownerUserId != null, DqTicket::getOwnerUserId, ownerUserId);
        permissionSupport.applyTicketScope(lqw, scope);
        if (overdueOnly)
        {
            // 与 overdueFlag 筛选同一口径：未闭环 + 定过时限 + 时限已过
            lqw.in(DqTicket::getTicketStatus, UNCLOSED_STATUSES);
            lqw.isNotNull(DqTicket::getSlaDueAt);
            lqw.lt(DqTicket::getSlaDueAt, DateUtils.getNowDate());
        }
        else if (status != null)
        {
            lqw.eq(DqTicket::getTicketStatus, status);
        }
        return toInt(ticketMapper.selectCount(lqw));
    }

    /**
     * 补上 total 与闭环率：两条统计路径共用，保证不受限与受限口径一致
     *
     * @param stats 已填好各分项的统计对象
     * @return 同一对象
     */
    private DqTicketStatsVo finishStats(DqTicketStatsVo stats)
    {
        int total = stats.getOpen() + stats.getProcessing() + stats.getEscalated() + stats.getClosed();
        stats.setTotal(total);
        // 一张工单都没有时闭环率返回 null，不返回 0 —— 「没数据」与「一张都没闭环」要能区分
        stats.setCloseRate(total == 0 ? null
                : BigDecimal.valueOf(stats.getClosed())
                        .divide(BigDecimal.valueOf(total), RATE_SCALE, RoundingMode.HALF_UP));
        return stats;
    }

    /**
     * 取本次要派单的失败行（未生成工单的）
     *
     * 精确指定（errorRowIds）优先于规则筛选；两者都不给就是该批次下所有未派单的失败行。
     * **只看 ticket_id 为空的行** —— 已经派过的行不再派，这是「一行最多一张工单」的落点。
     *
     * @param create 派单参数
     * @return 失败行列表，按源文件行号升序
     */
    private List<ImpErrorRow> selectDispatchableRows(DqTicketDispatch create)
    {
        LambdaQueryWrapper<ImpErrorRow> lqw = new LambdaQueryWrapper<>();
        lqw.eq(ImpErrorRow::getImportId, create.getImportId());
        lqw.isNull(ImpErrorRow::getTicketId);
        if (StringUtils.isNotEmpty(create.getErrorRowIds()))
        {
            lqw.in(ImpErrorRow::getId, create.getErrorRowIds());
        }
        else
        {
            lqw.eq(StringUtils.isNotEmpty(create.getRuleCode()), ImpErrorRow::getRuleCode,
                    create.getRuleCode());
        }
        lqw.orderByAsc(ImpErrorRow::getSourceRowNo);
        lqw.orderByAsc(ImpErrorRow::getId);
        return errorRowMapper.selectList(lqw);
    }

    /**
     * 按 (专业, 命中规则) 分组
     *
     * 用 LinkedHashMap 保序：先出现的分组排在前面，生成的工单编号也就按它在 Excel 里的
     * 先后顺序递增，同一份文件每次派单的结果一致。
     *
     * @param rows 待派单的失败行
     * @param majorIdByCode 专业编码 → 专业ID
     * @return 分组结果
     */
    private Map<TicketGroup, List<ImpErrorRow>> groupByMajorAndRule(List<ImpErrorRow> rows,
            Map<String, Long> majorIdByCode)
    {
        Map<TicketGroup, List<ImpErrorRow>> groups = new LinkedHashMap<>();
        for (ImpErrorRow row : rows)
        {
            TicketGroup key = new TicketGroup(resolveMajorId(row, majorIdByCode), row.getRuleCode());
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(row);
        }
        return groups;
    }

    /**
     * 从失败行的 raw_json 里反查专业ID
     *
     * raw_json 是解析时的整行原始内容（列名 → 单元格文本），专业编码在「专业编码」列。
     * 取不到、解析不动、或编码在专业档案里查不到，一律返回 null，由调用方按「专业未识别」处理；
     * 这里不报错 —— 失败行本来就可能有脏值，不能因为一行脏就派不了单。
     *
     * @param row 失败行
     * @param majorIdByCode 专业编码 → 专业ID
     * @return 专业ID，识别不出返回 null
     */
    private Long resolveMajorId(ImpErrorRow row, Map<String, Long> majorIdByCode)
    {
        if (StringUtils.isEmpty(row.getRawJson()))return null;
        try
        {
            JsonNode node = objectMapper.readTree(row.getRawJson());
            JsonNode codeNode = node.get(ImpTemplateColumns.MAJOR_CODE);
            if (codeNode == null || codeNode.isNull())return null;
            String majorCode = codeNode.asText();
            return StringUtils.isEmpty(majorCode) ? null : majorIdByCode.get(majorCode);
        }
        catch (Exception e)
        {
            log.warn("失败行的 raw_json 解析不出专业编码，工单按「专业未识别」派发：errorRowId={}",
                    row.getId());
            return null;
        }
    }

    /**
     * 组装一张待落库的工单
     *
     * 标题与问题描述由服务端生成：分组之后一张工单对应一组行，
     * 前端自拟的标题没法覆盖到组（见 DqTicketDispatch 的说明）。
     *
     * @param create 派单参数
     * @param key 分组键（专业 + 命中规则）
     * @param majorName 涉及专业名称，可空
     * @param groupRows 本组的失败行
     * @param priority 优先级
     * @param ownerDept 责任部门
     * @param slaDueAt 时限
     * @param now 当前时刻
     * @return 待插入的工单
     */
    private DqTicket assembleTicket(DqTicketDispatch create, TicketGroup key, String majorName,
            List<ImpErrorRow> groupRows, String priority, String ownerDept, Date slaDueAt, Date now)
    {
        String ruleLabel = sztbDictMapper.selectDictLabel(SztbDictTypes.DQ_RULE, key.ruleCode);
        String majorLabel = StringUtils.isEmpty(majorName)
                ? (key.majorId == null ? "专业未识别" : String.valueOf(key.majorId)) : majorName;

        DqTicket ticket = new DqTicket();
        ticket.setTicketCode(generateTicketCode(now));
        ticket.setImportId(create.getImportId());
        ticket.setMajorId(key.majorId);
        ticket.setRuleCode(key.ruleCode);
        ticket.setTitle(StringUtils.substring(
                StringUtils.format("{} · {} 校验失败 {} 行", majorLabel,
                        StringUtils.isEmpty(ruleLabel) ? key.ruleCode : ruleLabel, groupRows.size()),
                0, TITLE_MAX_LENGTH));
        ticket.setContent(buildContent(groupRows));
        ticket.setOwnerDept(ownerDept);
        ticket.setOwnerUserId(create.getOwnerUserId());
        ticket.setPriority(priority);
        ticket.setSlaDueAt(slaDueAt);
        ticket.setTicketStatus(STATUS_OPEN);
        ticket.setEscalateLevel(0);
        ticket.setRemark(create.getRemark());
        return ticket;
    }

    /**
     * 拼问题描述（组内失败行的错误说明）
     *
     * 只放前 {@link #CONTENT_SAMPLE_LIMIT} 条 —— 全量明细在 imp_error_row，
     * 工单要的是「一眼看懂是什么问题」，不是把几百条错误说明搬进来。
     *
     * @param groupRows 本组的失败行
     * @return 问题描述，超长截断到 1000 字
     */
    private String buildContent(List<ImpErrorRow> groupRows)
    {
        StringBuilder builder = new StringBuilder();
        int count = 0;
        for (ImpErrorRow row : groupRows)
        {
            if (count >= CONTENT_SAMPLE_LIMIT)
            {
                builder.append("…共 ").append(groupRows.size()).append(" 行");
                break;
            }
            if (count > 0)builder.append("；");
            builder.append(StringUtils.format("第 {} 行：{}", row.getSourceRowNo(),
                    StringUtils.isEmpty(row.getErrorMsg()) ? "未通过校验" : row.getErrorMsg()));
            count++;
        }
        return StringUtils.substring(builder.toString(), 0, CONTENT_MAX_LENGTH);
    }

    /**
     * 回填失败行的工单ID（一行最多一张工单）
     *
     * 条件更新而不是先查后写：并发下两个教务处派同一批行时，
     * 后到的那笔影响行数会小于预期，由调用方整笔回滚。
     *
     * @param groupRows 本组的失败行
     * @param ticketId 工单ID
     * @throws ServiceException 有行被并发派单占用
     */
    private void bindRows(List<ImpErrorRow> groupRows, Long ticketId)
    {
        List<Long> rowIds = new ArrayList<>();
        for (ImpErrorRow row : groupRows)
        {
            rowIds.add(row.getId());
        }

        int bound = errorRowMapper.update(null, Wrappers.<ImpErrorRow>lambdaUpdate()
                .set(ImpErrorRow::getTicketId, ticketId)
                .in(ImpErrorRow::getId, rowIds)
                .isNull(ImpErrorRow::getTicketId));
        if (bound != rowIds.size())
            throw new ServiceException(StringUtils.format(
                    "派单失败，有 {} 条失败行已被其它工单占用（实际绑定 {} 条），请刷新后重试",
                    rowIds.size() - bound, bound));
    }

    /**
     * 生成工单编号：DQ-yyyyMMdd-序号
     *
     * 逐号试探而不是取当日最大号加一：并发派单时后者会撞 uk_ticket_code。
     * 单次派单里先插入的工单在同一事务内可见，所以同一批多张工单不会重号。
     *
     * @param now 当前时刻（决定日期段）
     * @return 未被占用的工单编号
     * @throws ServiceException 当日序号用尽
     */
    private String generateTicketCode(Date now)
    {
        String prefix = CODE_PREFIX + DateUtils.parseDateToStr(CODE_DATE_PATTERN, now) + "-";
        for (int i = 1; i <= CODE_GENERATE_MAX_TRY; i++)
        {
            String candidate = prefix + String.format("%03d", i);
            if (ticketMapper.countByCode(candidate) == 0)return candidate;
        }
        throw new ServiceException(StringUtils.format("工单编号当日已用尽（上限 {} 张），请联系管理员处理",
                CODE_GENERATE_MAX_TRY));
    }

    /**
     * 按导入数据类型推导责任部门
     *
     * 招就处出招生/就业数据、人事处出人事基础数据，其余数据类型按教务处归口。
     * 派单参数里显式指定 ownerDept 时以参数为准，本方法只是「不填时的默认值」。
     *
     * @param dataType 导入数据类型（eval_imp_data_type）
     * @return 责任部门名称
     */
    private String deriveOwnerDept(String dataType)
    {
        if (DATA_TYPE_ENROLL.equals(dataType) || DATA_TYPE_EMPLOY.equals(dataType))
            return DEPT_ADMISSION;
        if (DATA_TYPE_HR.equals(dataType))return DEPT_HR;
        return DEPT_ACADEMIC;
    }

    /**
     * 解析整改时限（工作日）
     *
     * @param fromRequest 派单参数里传的时限，可空
     * @return 工作日数；未传时读参数，参数也没有则回退 {@link #DEFAULT_TICKET_WORKDAYS}
     */
    private Integer resolveWorkdays(Integer fromRequest)
    {
        if (fromRequest != null)return fromRequest;
        BigDecimal configured = evalParamService.getDecimal(SztbParamKeys.SLA_DQ_TICKET_WORKDAYS,
                DEFAULT_TICKET_WORKDAYS);
        return (configured == null ? DEFAULT_TICKET_WORKDAYS : configured).intValue();
    }

    /**
     * 校验责任人可用
     *
     * 库中 dq_ticket.owner_user_id 是裸 bigint、**没有外键**，只校验非空的话
     * 任意数字都能落库，工单列表会出现「查无此人」的责任人，
     * 而这套系统的卖点之一就是留痕可追溯。
     *
     * 注意 ISysUserService#selectUserById 的 SQL 只有 where user_id = ?，
     * **不过滤 del_flag**，软删用户照样查得出来，必须自己判。
     *
     * @param userId 责任人用户ID
     * @return 不可用的原因，可用返回 null
     */
    private String validateOwner(Long userId)
    {
        if (userId == null)return "责任人不能为空";
        SysUser owner = sysUserService.selectUserById(userId);
        if (owner == null || !SYS_USER_DEL_FLAG_EXIST.equals(owner.getDelFlag()))
            return StringUtils.format("责任人不存在：{}", userId);
        if (!SYS_USER_STATUS_NORMAL.equals(owner.getStatus()))
            return StringUtils.format("责任人已停用：{}（{}）", userId, owner.getUserName());
        return null;
    }

    /**
     * 预取专业编码 → 专业ID（避免逐行查库）
     *
     * @return 专业编码 → 专业ID
     */
    private Map<String, Long> loadMajorIdByCode()
    {
        Map<String, Long> map = new HashMap<>();
        for (OrgMajor major : selectAllMajors())
        {
            map.putIfAbsent(major.getMajorCode(), major.getMajorId());
        }
        return map;
    }

    /**
     * 预取专业ID → 专业名称（工单标题与列表展示用）
     *
     * @return 专业ID → 专业名称
     */
    private Map<Long, String> loadMajorNameById()
    {
        Map<Long, String> map = new HashMap<>();
        for (OrgMajor major : selectAllMajors())
        {
            map.putIfAbsent(major.getMajorId(), major.getMajorName());
        }
        return map;
    }

    /**
     * 取全部未删除的专业档案
     *
     * @return 专业列表
     */
    private List<OrgMajor> selectAllMajors()
    {
        LambdaQueryWrapper<OrgMajor> lqw = new LambdaQueryWrapper<>();
        lqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        return orgMajorMapper.selectList(lqw);
    }

    /**
     * 批量回填展示字段：专业名称 / 责任人姓名 / 涉及失败行数
     *
     * 整页各一次批量查询，与行数无关（不要在循环里逐条查）。
     *
     * @param rows 工单行数据（可为 null 或空，此时不做任何事）
     */
    private void fillDisplay(List<DqTicketVo> rows)
    {
        if (StringUtils.isEmpty(rows))return;

        Set<Long> majorIds = new HashSet<>();
        Set<Long> ownerIds = new HashSet<>();
        List<Long> ticketIds = new ArrayList<>();
        for (DqTicketVo vo : rows)
        {
            if (vo.getMajorId() != null)majorIds.add(vo.getMajorId());
            if (vo.getOwnerUserId() != null)ownerIds.add(vo.getOwnerUserId());
            ticketIds.add(vo.getTicketId());
        }

        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> ownerNames = orgNameService.userNames(ownerIds);
        Map<Long, Integer> rowCounts = loadRowCounts(ticketIds);

        for (DqTicketVo vo : rows)
        {
            vo.setMajorName(majorNames.get(vo.getMajorId()));
            vo.setOwnerName(ownerNames.get(vo.getOwnerUserId()));
            vo.setRowCount(rowCounts.getOrDefault(vo.getTicketId(), 0));
        }
    }

    /**
     * 批量取「工单挂住的失败行数」
     *
     * @param ticketIds 工单ID集合（可空）
     * @return 工单ID → 行数；空入参返回空 Map
     */
    private Map<Long, Integer> loadRowCounts(Collection<Long> ticketIds)
    {
        Map<Long, Integer> map = new HashMap<>();
        if (StringUtils.isEmpty(ticketIds))return map;
        for (Map<String, Object> row : ticketMapper.countRowsByTicketIds(new ArrayList<>(ticketIds)))
        {
            Object id = row.get("ticketId");
            if (id == null)continue;
            map.put(Long.valueOf(String.valueOf(id)), toInt(row.get("rowCount")));
        }
        return map;
    }

    /**
     * 把 SQL 聚合结果里的数值转成 int
     *
     * count(1) 在 MySQL 驱动下回来的类型不定（Long / BigInteger / BigDecimal），
     * 直接强转会 ClassCastException，故统一走 Number 转换。
     *
     * @param value 聚合值
     * @return int 值，null 或不可解析返回 0
     */
    private int toInt(Object value)
    {
        if (value == null)return 0;
        if (value instanceof Number)return ((Number) value).intValue();
        try
        {
            return new BigDecimal(String.valueOf(value)).intValue();
        }
        catch (NumberFormatException e)
        {
            log.warn("工单统计结果无法转成数字：{}", value);
            return 0;
        }
    }

    /**
     * 派单分组键：涉及专业 + 命中规则
     *
     * 单独建一个类而不是拼字符串，是为了让「专业识别不出来时 majorId 为 null」
     * 也能正常做分组键（拼串方案里 null 会退化成空串，与真实空值分不开）。
     *
     * @author ocy
     */
    private static final class TicketGroup
    {
        /** 涉及专业ID，可空（失败行里的专业编码识别不出来） */
        private final Long majorId;

        /** 命中规则 dict: eval_dq_rule，可空（极端脏数据） */
        private final String ruleCode;

        private TicketGroup(Long majorId, String ruleCode)
        {
            this.majorId = majorId;
            this.ruleCode = ruleCode;
        }

        @Override
        public boolean equals(Object obj)
        {
            if (this == obj)return true;
            if (!(obj instanceof TicketGroup))return false;
            TicketGroup other = (TicketGroup) obj;
            return Objects.equals(majorId, other.majorId) && Objects.equals(ruleCode, other.ruleCode);
        }

        @Override
        public int hashCode()
        {
            return Objects.hash(majorId, ruleCode);
        }
    }
}
