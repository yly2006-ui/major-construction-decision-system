package com.ruoyi.sztb.output.service.impl;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.pagehelper.Page;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.output.domain.entity.DecisionTask;
import com.ruoyi.sztb.output.domain.entity.DecisionTaskLog;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskOwnerOptionVo;
import com.ruoyi.sztb.output.domain.vo.DecisionTaskVo;
import com.ruoyi.sztb.output.mapper.DecisionOrderMapper;
import com.ruoyi.sztb.output.mapper.DecisionTaskLogMapper;
import com.ruoyi.sztb.output.mapper.DecisionTaskMapper;
import com.ruoyi.sztb.output.service.IDecisionTaskService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 行动任务台账服务实现（模块 07）
 *
 * <p><b>任务进度</b>：由专业主任自填进度、自己勾完成，院长与教务处可查看但不强制审核。
 * 因此这里不校验「是否真完成」、不在进度到 100 时自动置 done，
 * 也不支持跨学年续办（{@code origin_task_id} / {@code round_no} 仅建表预留，当前不消费）。
 * 新增、进度更新、复盘正文、佐证上传均写一条 {@code decision_task_log} 留痕（只追加），
 * 供专业主任复盘与院系/教务处追溯。
 *
 * <p><b>2026-10-13 口径修订（完成时间 / 终态 / 逾期 / 留痕动作）：</b>
 * <ul>
 *   <li><b>完成时间</b>：状态<b>跃迁到</b> {@code done} 时记当前时间（已是 done 的重复提交不刷新，
 *       避免只补一条复盘正文就把完成时间推后）；回退到未完成态（{@code pending} / {@code in_progress}）清空；</li>
 *   <li><b>人工终态（已归档 / 已取消）属收尾、不是回退</b>：完成时间<b>保留</b>。
 *       此前一律按「目标状态 ≠ done」清空，导致「完成 → 归档」抹掉完成时间、列表「完成时间」列变空；
 *       而驾驶舱「按期完成」的分子本就是 {@code task_status IN ('done','closed')}，两处口径自相矛盾；</li>
 *   <li><b>{@code overdue} 是只读派生值</b>：字典里有这个值，但全项目没有任何写入口。列表按该值筛选时
 *       被翻译成「过截止日且未完成」（见 {@link #selectList}），与 {@code DashboardMapper} 的逾期口径同源；</li>
 *   <li><b>留痕与审计动作分开记</b>：归档记 {@code archive} / {@code task.archive}，取消记
 *       {@code cancel} / {@code task.cancel}，不再落成 {@code progress}（复盘时会被误读成「又报了一次进度」）。</li>
 * </ul>
 *
 * <p><b>并发</b>：进度更新用「原进度 + 原状态」条件更新做幂等，不用 {@code lock_version} 版本号比对——
 * 表里虽有该列，但三级复核场景下「进度」本就是多人协作的连续值，条件更新已能挡住重复提交与覆盖写。
 *
 * @author yly
 */
@Service
@Slf4j
public class DecisionTaskServiceImpl implements IDecisionTaskService
{
    /** 任务状态：待启动 */
    private static final String STATUS_PENDING = "pending";

    /** 任务状态：进行中 */
    private static final String STATUS_IN_PROGRESS = "in_progress";

    /** 任务状态：已完成 */
    private static final String STATUS_DONE = "done";

    /** 任务状态：逾期（**只读派生值**：字典里有这个值，但全项目没有任何写入口，判据是「过截止且未完成」） */
    private static final String STATUS_OVERDUE = "overdue";

    /** 任务状态：已归档（人工终态，前端操作列「归档」写入） */
    private static final String STATUS_CLOSED = "closed";

    /** 任务状态：已取消（人工终态，前端操作列「取消」写入） */
    private static final String STATUS_CANCELLED = "cancelled";

    /**
     * 人工终态集合（已归档 / 已取消）：任务的**收尾**动作，不是回退。
     *
     * <p>与「回退到未完成态」的关键区别在完成时间的去留：收尾**保留** {@code finish_time}，
     * 回退才清空。归档既被驾驶舱算作「按期完成」（分子 {@code task_status IN ('done','closed')}），
     * 就必须留着完成时间，否则会出现「完成了却查不到完成时间」的自相矛盾。
     */
    private static final Set<String> STATUS_FINAL = new HashSet<>(
            java.util.Arrays.asList(STATUS_CLOSED, STATUS_CANCELLED));

    /** 责任主体：专业（责任人为该专业绑定的专业负责人） */
    private static final String OWNER_TYPE_MAJOR = "major";

    /** 责任主体：学院（责任人为该学院院长） */
    private static final String OWNER_TYPE_COLLEGE = "college";

    /** 责任主体合法值（会议 L80「谁负责=专业主任或院长」：执行责任人只有学院/专业两层；office 是下发方不落 owner，leader 字典保留） */
    private static final Set<String> OWNER_TYPES_ALLOWED = new HashSet<>(java.util.Arrays.asList(OWNER_TYPE_COLLEGE, OWNER_TYPE_MAJOR));

    /** 专业层责任人对应的角色标识：专业负责人（sys_role.role_key） */
    private static final String ROLE_KEY_MAJOR_LEADER = "major_leader";

    /** 学院层责任人对应的角色标识：院长 / 学院管理员（sys_role.role_key） */
    private static final String ROLE_KEY_COLLEGE_ADMIN = "college_admin";

    /** 进度上限 */
    private static final int PROGRESS_MAX = 100;

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE = "decision_task";

    @Autowired
    private DecisionTaskMapper taskMapper;

    @Autowired
    private DecisionTaskLogMapper taskLogMapper;

    @Autowired
    private DecisionOrderMapper orderMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    /** 行级可见范围判定（模块 07）：学院管理员＝本院，专业负责人＝本专业（或自己名下） */
    @Autowired
    private TaskPermissionSupport taskPermissionSupport;

    @Override
    public List<DecisionTask> selectList(DecisionTask query)
    {
        DecisionTask c = query == null ? new DecisionTask() : query;
        LambdaQueryWrapper<DecisionTask> lqw = Wrappers.<DecisionTask>lambdaQuery()
                .eq(c.getOrderId() != null, DecisionTask::getOrderId, c.getOrderId())
                .eq(c.getMajorId() != null, DecisionTask::getMajorId, c.getMajorId())
                .eq(c.getCollegeId() != null, DecisionTask::getCollegeId, c.getCollegeId())
                .eq(StringUtils.isNotEmpty(c.getOwnerType()), DecisionTask::getOwnerType, c.getOwnerType())
                .eq(StringUtils.isNotEmpty(c.getTaskCategory()), DecisionTask::getTaskCategory, c.getTaskCategory())
                .like(StringUtils.isNotEmpty(c.getTaskCode()), DecisionTask::getTaskCode, c.getTaskCode());
        // 状态筛选（2026-10-13）：`overdue` 是**只读派生值** —— 字典里有这个值，但库里没有任何一列存它
        // （全项目无写入口，判据是「过截止且未完成」）。此前走列等值，用户在前端点「逾期」永远查不到行。
        // 这里翻译成与驾驶舱同一口径的判定：
        //   due_at < now AND task_status NOT IN ('done','closed','cancelled')
        // 两个细节：① `due_at < now` 本身就把 due_at 为 null 的行排除掉了（SQL 三值逻辑），
        // 没定截止日的任务没有「逾期」一说；② 终态（已归档 / 已取消）虽未完成，但已收尾，
        // 不该再进「逾期」清单 —— 与 DashboardMapper 的逾期口径同源。
        String statusFilter = c.getTaskStatus();
        if (STATUS_OVERDUE.equals(statusFilter))
        {
            lqw.lt(DecisionTask::getDueAt, DateUtils.getNowDate())
                    .notIn(DecisionTask::getTaskStatus, STATUS_DONE, STATUS_CLOSED, STATUS_CANCELLED);
        }
        else
        {
            lqw.eq(StringUtils.isNotEmpty(statusFilter), DecisionTask::getTaskStatus, statusFilter);
        }
        // 分页参数先摘下：applyScope 内部要查两次库（用户→专业 / 用户→学院），
        // 会顶替列表查询吃掉 PageHelper 的 ThreadLocal，导致翻页数据恒定
        Page<?> pendingPage = PageSupport.detachPendingPage();
        // 行级收窄（2026-10-12）：学院管理员只看本院任务、专业负责人只看本专业任务，
        // 教务处 / 校领导 / 超管不受限。收窄条件用 and(...) 裹住，不能把上面的筛选短路掉。
        taskPermissionSupport.applyScope(lqw);
        PageSupport.rearm(pendingPage);
        lqw.orderByDesc(DecisionTask::getTaskId);
        return taskMapper.selectList(lqw);
    }

    @Override
    public DecisionTask selectById(Long taskId)
    {
        return taskId == null ? null : taskMapper.selectById(taskId);
    }

    @Override
    public DecisionTask selectVisibleById(Long taskId)
    {
        return requireVisible(taskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertTask(DecisionTask task)
    {
        if (task == null || task.getOrderId() == null)
        {
            throw new ServiceException("决策单ID不能为空");
        }
        if (StringUtils.isEmpty(task.getTitle()))
        {
            throw new ServiceException("任务标题不能为空");
        }
        // 会议口径：任务必须有截止日——「我要求你三个月内给干掉，那我就截止一个三个月后的一个日期」。
        // 没有截止日，甘特图时间条没有终点，逾期统计也无从谈起。
        if (task.getDueAt() == null)
        {
            throw new ServiceException("截止时间不能为空：每条任务都必须有明确的时间节点");
        }
        DecisionOrder order = orderMapper.selectById(task.getOrderId());
        if (order == null)
        {
            throw new ServiceException("决策单不存在，无法挂载任务");
        }
        // 冗余字段从决策单带出，避免调用方漏传
        if (task.getMajorId() == null)
        {
            task.setMajorId(order.getMajorId());
        }
        if (task.getCollegeId() == null)
        {
            task.setCollegeId(order.getCollegeId());
        }
        // 传了就必须与决策单一致：任务挂在决策单下，专业 / 学院本就是决策单的冗余副本，
        // 二者不一致的行会让「按专业筛任务」漏掉它、「按决策单筛」又把它算进去，
        // 事后无从分辨哪个是对的。库上无外键、无 CHECK，只能在这里拦。
        // 判据用 fail-closed：冲突就报错，让调用方知道该把这两个字段留空（前端表单里它们是只读回显）。
        if (task.getMajorId() != null && !task.getMajorId().equals(order.getMajorId()))
        {
            throw new ServiceException(StringUtils.format(
                    "专业ID与决策单不一致：决策单上的专业是 {}，传入了 {}。这两个字段由决策单带出，请留空",
                    order.getMajorId(), task.getMajorId()));
        }
        if (task.getCollegeId() != null && !task.getCollegeId().equals(order.getCollegeId()))
        {
            throw new ServiceException(StringUtils.format(
                    "学院ID与决策单不一致：决策单上的学院是 {}，传入了 {}。这两个字段由决策单带出，请留空",
                    order.getCollegeId(), task.getCollegeId()));
        }
        if (StringUtils.isEmpty(task.getTaskCode()))
        {
            task.setTaskCode(buildTaskCode(task.getGenYearId() != null ? task.getGenYearId() : order.getYearId()));
        }
        if (task.getProgress() == null)
        {
            task.setProgress(0);
        }
        if (StringUtils.isEmpty(task.getTaskStatus()))
        {
            task.setTaskStatus(STATUS_PENDING);
        }
        // 任务状态必须是字典 eval_task_status 的合法值：否则任意字符串都能落库，
        // 驾驶舱按 task_status 统计时会漏算，且事后无从察觉
        if (sztbDictMapper.existsDictValue(SztbDictTypes.TASK_STATUS, task.getTaskStatus()) == null)
        {
            throw new ServiceException(StringUtils.format("任务状态非法：{}（dict: eval_task_status）",
                    task.getTaskStatus()));
        }
        // 执行责任人只有「专业主任 / 院长」两层；教务处是任务下发方而非执行方，不落 owner。
        // 空值按设计稿默认取 major。
        if (StringUtils.isEmpty(task.getOwnerType()))
        {
            task.setOwnerType(OWNER_TYPE_MAJOR);
        }
        if (!OWNER_TYPES_ALLOWED.contains(task.getOwnerType()))
        {
            throw new ServiceException(StringUtils.format(
                    "责任主体非法：{}（执行责任人只能是学院或专业，教务处为下发方）", task.getOwnerType()));
        }
        if (task.getGenYearId() == null)
        {
            task.setGenYearId(order.getYearId());
        }
        if (task.getRoundNo() == null)
        {
            task.setRoundNo(1);
        }
        if (task.getEscalateLevel() == null)
        {
            task.setEscalateLevel(0);
        }
        if (task.getSelfConfirm() == null)
        {
            task.setSelfConfirm("0");
        }
        if (STATUS_DONE.equals(task.getTaskStatus()) && task.getFinishTime() == null)
        {
            task.setFinishTime(DateUtils.getNowDate());
        }
        int rows = taskMapper.insert(task);

        bizAuditService.recordChange(SztbAuditModule.DECISION, SztbAuditAction.TASK_ADD, BIZ_TYPE,
                task.getTaskId(), task.getTaskCode(), null, task, false);
        // 留痕：create（只追加）
        insertLog(task, "create", null, task.getProgress(), null, task.getEvidenceFileId());
        log.info("行动任务已创建：taskId={}, code={}, orderId={}", task.getTaskId(), task.getTaskCode(),
                task.getOrderId());
        return rows;
    }

    @Override
    public List<DecisionTaskOwnerOptionVo> ownerOptions(String ownerType, Long majorId, Long collegeId)
    {
        if (StringUtils.isEmpty(ownerType))
        {
            throw new ServiceException("责任主体不能为空（只能是学院或专业）");
        }
        // 与 insertTask 同一口径：教务处是任务下发方、不是执行方，不提供「教务处的人」当责任人
        if (!OWNER_TYPES_ALLOWED.contains(ownerType))
        {
            throw new ServiceException(StringUtils.format(
                    "责任主体非法：{}（执行责任人只能是学院或专业，教务处为下发方）", ownerType));
        }
        boolean byMajor = OWNER_TYPE_MAJOR.equals(ownerType);
        // 缺定位ID就报错，不退化成「全校账号名单」：专业层没 majorId 会让全部专业负责人涌进下拉，
        // 学院层没 collegeId 同理，用户根本没法从中挑出对的那个人。
        if (byMajor && majorId == null)
        {
            throw new ServiceException("按专业取责任人必须传专业ID");
        }
        if (!byMajor && collegeId == null)
        {
            throw new ServiceException("按学院取责任人必须传学院ID");
        }
        // 分支互斥：只传命中那一层的ID，另一层传 null，让 SQL 的 <if> 各自跳过
        return taskMapper.selectOwnerOptions(byMajor ? ROLE_KEY_MAJOR_LEADER : ROLE_KEY_COLLEGE_ADMIN,
                byMajor ? majorId : null, byMajor ? null : collegeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateProgress(Long taskId, Integer progress, Long evidenceFileId, String taskStatus, String note)
    {
        // 行级复核：责任人只能改自己可见范围内的任务进度（学院管理员＝本院、专业负责人＝本专业）
        DecisionTask existing = requireVisible(taskId);
        if (progress != null && (progress < 0 || progress > PROGRESS_MAX))
        {
            throw new ServiceException("进度必须是 0~100 之间的整数");
        }
        // 四个可选字段全空时无可更新内容：若不拦，条件更新的 <set> 里只剩 update_time，
        // UPDATE 仍会命中并返回成功，条件更新形同空转，还会白写一条 update_time。
        if (progress == null && evidenceFileId == null && StringUtils.isEmpty(taskStatus)
                && StringUtils.isEmpty(note))
        {
            throw new ServiceException("进度、佐证附件、任务状态、复盘正文至少需要填写一项");
        }

        Integer newProgress = (progress != null) ? progress : null;
        String newStatus = null;
        Date newFinishTime = null;
        boolean clearFinishTime = false;
        if (StringUtils.isNotEmpty(taskStatus))
        {
            // 与 insertTask 同理，状态必须取字典合法值
            if (sztbDictMapper.existsDictValue(SztbDictTypes.TASK_STATUS, taskStatus) == null)
            {
                throw new ServiceException(StringUtils.format("任务状态非法：{}（dict: eval_task_status）",
                        taskStatus));
            }
            // 完成与否由专业主任自己勾选，不按进度自动推导
            newStatus = taskStatus;
            if (STATUS_DONE.equals(taskStatus))
            {
                // 完成时间 = **状态跃迁到 done 那一刻的保存时间**（2026-10-13 口径修订）。
                // 原实现是「原来为空才补记」，二次完成不刷新；用户口径是「拖到 100% 那次保存的时间
                // 就是完成时间」。故改为按跃迁判断：
                //   已是 done 且完成时间已有 → 不刷新（避免只补一条复盘正文就把完成时间推后）；
                //   从非 done 转 done / 原为空（历史脏行） → 记当前时间。
                if (!STATUS_DONE.equals(existing.getTaskStatus()) || existing.getFinishTime() == null)
                {
                    newFinishTime = DateUtils.getNowDate();
                }
            }
            else if (STATUS_FINAL.contains(taskStatus))
            {
                // 已归档 / 已取消＝**收尾**动作，不是回退：完成时间保留（2026-10-13 修复）。
                // 此前一律按「目标状态 ≠ done」清空，于是「完成 → 归档」把完成时间抹掉、
                // 列表「完成时间」列变空；而驾驶舱的「按期完成」分子恰是 task_status IN ('done','closed')，
                // 两处口径自相矛盾。收尾动作必须留着完成时间。
                clearFinishTime = false;
            }
            else
            {
                // 回退到未完成态（待启动 / 进行中）：清空完成时间。
                // 不清会留下「状态是进行中、却挂着完成时间」的行，列表与驾驶舱上表现为
                // 「进行中 + 完成时间」并存，事后无从判断哪个才是真的。
                clearFinishTime = existing.getFinishTime() != null;
            }
        }
        else if (progress != null)
        {
            // 仅填进度时状态维持原值
            newStatus = existing.getTaskStatus();
        }

        // 只填复盘正文、不动主表数据时：主表没有 note 列，条件更新会空转，
        // 直接写一条留痕返回。
        if (progress == null && evidenceFileId == null && StringUtils.isEmpty(taskStatus))
        {
            insertLog(existing, "progress", existing.getProgress(), existing.getProgress(), note, null);
            log.info("任务复盘正文已记录：taskId={}", taskId);
            return 1;
        }

        // 并发幂等：条件更新（预期「读到的原进度 + 原状态」），抢不到说明已被他人更新。
        // 不用 updateById：专业负责人 / 学院 / 教务处都会更新同一任务，
        // 先读后写在并发下会让 progress 终值不确定、finish_time 被后写覆盖。
        int rows = taskMapper.updateProgressIfMatch(taskId, newProgress, newStatus, newFinishTime,
                clearFinishTime, evidenceFileId, existing.getProgress(), existing.getTaskStatus());
        if (rows == 0)
        {
            throw new ServiceException("任务进度或状态已被他人变更，请刷新后重试");
        }
        // 留痕动作（2026-10-13 扩充）：勾完成记 finish、归档记 archive、取消记 cancel，
        // 动了进度记 progress，只传佐证记 update。归档 / 取消此前落成 progress / update，
        // 复盘时会被误读成「又报了一次进度」（审计流水里就有一条 progress=100→100 的归档动作）。
        String logAction;
        if (STATUS_DONE.equals(newStatus))
        {
            logAction = "finish";
        }
        else if (STATUS_CLOSED.equals(newStatus))
        {
            logAction = "archive";
        }
        else if (STATUS_CANCELLED.equals(newStatus))
        {
            logAction = "cancel";
        }
        else
        {
            logAction = newProgress != null ? "progress" : "update";
        }
        insertLog(existing, logAction, existing.getProgress(),
                newProgress != null ? newProgress : existing.getProgress(), note, evidenceFileId);
        // 审计动作与留痕对齐：归档 / 取消各记一条独立动作，翻日志时不必再从 progress=X→X 反推
        String auditAction = STATUS_CLOSED.equals(newStatus) ? SztbAuditAction.TASK_ARCHIVE
                : (STATUS_CANCELLED.equals(newStatus) ? SztbAuditAction.TASK_CANCEL
                        : SztbAuditAction.TASK_PROGRESS);
        bizAuditService.recordChange(SztbAuditModule.DECISION, auditAction, BIZ_TYPE, taskId,
                existing.getTaskCode() + " progress=" + existing.getProgress() + "→"
                        + (newProgress != null ? newProgress : existing.getProgress()),
                existing, taskMapper.selectById(taskId), false);
        log.info("任务进度已更新：taskId={}, progress={}", taskId, newProgress);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int addTaskLog(Long taskId, String action, String content, Long evidenceFileId)
    {
        // 行级复核：与进度更新同一口径
        DecisionTask task = requireVisible(taskId);
        if (StringUtils.isEmpty(action))
        {
            throw new ServiceException("留痕动作不能为空");
        }
        // 动作必须取字典合法值：留痕是复盘与追溯的唯一依据，动作口径乱了大表也救不回来
        if (sztbDictMapper.existsDictValue(SztbDictTypes.TASK_ACTION, action) == null)
        {
            throw new ServiceException(StringUtils.format("留痕动作非法：{}（dict: eval_task_action）", action));
        }
        insertLog(task, action, null, null, content, evidenceFileId);
        log.info("任务留痕已记录：taskId={}, action={}", taskId, action);
        return 1;
    }

    @Override
    public List<DecisionTaskLog> selectLogs(Long taskId)
    {
        // 按 ID 直取：先复核归属，否则换个 taskId 就能读到别学院任务的复盘留痕
        requireVisible(taskId);
        List<DecisionTaskLog> rows = taskLogMapper.selectList(Wrappers.<DecisionTaskLog>lambdaQuery()
                .eq(DecisionTaskLog::getTaskId, taskId)
                .orderByDesc(DecisionTaskLog::getOperateTime)
                .orderByDesc(DecisionTaskLog::getId));
        fillLogDisplayNames(rows);
        return rows;
    }

    /**
     * 取任务并复核当前登录人的行级可见范围（模块 07）
     *
     * <p>供「按 taskId 直取」的接口共用（进度更新 / 留痕新增 / 留痕查询）：这类接口没有列表条件
     * 可加，只能在取到对象之后复核一次，否则改一下 URL 里的 ID 就能看、甚至能改别学院的任务。
     *
     * <p>与模块 03 的 {@code ImpPermissionSupport#ticketError} 同一做法：归属复核排在业务校验之前，
     * 报错文案只与归属有关、不随任务状态变化。
     *
     * @param taskId 任务ID
     * @return 任务实体（已确认当前用户可见）
     */
    private DecisionTask requireVisible(Long taskId)
    {
        DecisionTask task = selectById(taskId);
        if (task == null)
        {
            throw new ServiceException("任务不存在");
        }
        String error = taskPermissionSupport.taskError(task);
        if (error != null)
        {
            throw new ServiceException(error);
        }
        return task;
    }

    /**
     * 批量回填留痕的操作人姓名（{@code operatorUserId} → {@code operatorUserName}）。
     *
     * <p>库里只存用户ID，不补名前端只能显示「用户 #1」。用现成的 {@code IOrgNameService.userNames()}
     * 一次批量查询覆盖整页，不在循环里逐条查（与 {@link #fillDisplayNames} 同一套做法）。
     *
     * <p>查不到姓名（用户被删 / ID 为脏数据）时保持为 null，由前端自行决定怎么显示，
     * 这里不臆造占位文案。
     *
     * @param rows 留痕列表（原地回填）
     */
    private void fillLogDisplayNames(List<DecisionTaskLog> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> userIds = new HashSet<>();
        for (DecisionTaskLog row : rows)
        {
            if (row.getOperatorUserId() != null)
            {
                userIds.add(row.getOperatorUserId());
            }
        }
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        for (DecisionTaskLog row : rows)
        {
            row.setOperatorUserName(userNames.get(row.getOperatorUserId()));
        }
    }

    @Override
    public List<DecisionTask> ganttByOrder(Long orderId)
    {
        if (orderId == null)
        {
            throw new ServiceException("决策单ID不能为空");
        }
        LambdaQueryWrapper<DecisionTask> lqw = Wrappers.<DecisionTask>lambdaQuery()
                .eq(DecisionTask::getOrderId, orderId);
        // 甘特同样收窄：甘特是按决策单ID直取的，不加这一层的话，
        // 换个 orderId 就能把别学院决策单下的任务全列出来（与列表同一套口径）
        taskPermissionSupport.applyScope(lqw);
        lqw.orderByAsc(DecisionTask::getDueAt);
        List<DecisionTask> list = taskMapper.selectList(lqw);
        // MySQL 升序会把 NULL 排最前：没定截止日的任务沉到列表尾部，时间条才有意义
        List<DecisionTask> dated = new ArrayList<>();
        List<DecisionTask> undated = new ArrayList<>();
        for (DecisionTask t : list)
        {
            (t.getDueAt() != null ? dated : undated).add(t);
        }
        dated.addAll(undated);
        return dated;
    }

    /**
     * 写一条进度/复盘留痕（只追加）。
     *
     * <p>操作人取当前登录用户；操作角色沿用任务的责任主体（专业 / 学院），
     * 不做身份二次判断——留痕是「谁在什么角色下动了这条任务」，不是鉴权点。
     *
     * @param task 任务（取责任主体作为操作角色）
     * @param action 动作，字典 eval_task_action
     * @param progressFrom 原进度（可为空）
     * @param progressTo 新进度（可为空）
     * @param content 说明/复盘正文（可为空）
     * @param evidenceFileId 佐证附件ID（可为空）
     */
    private void insertLog(DecisionTask task, String action, Integer progressFrom, Integer progressTo,
            String content, Long evidenceFileId)
    {
        DecisionTaskLog row = new DecisionTaskLog();
        row.setTaskId(task.getTaskId());
        row.setAction(action);
        row.setProgressFrom(progressFrom);
        row.setProgressTo(progressTo);
        row.setContent(content);
        row.setEvidenceFileId(evidenceFileId);
        row.setOperatorUserId(SecurityUtils.getUserId());
        row.setOperatorRole(task.getOwnerType());
        row.setOperateTime(DateUtils.getNowDate());
        taskLogMapper.insert(row);
    }

    @Override
    public void fillDisplayNames(List<DecisionTaskVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> majorIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        Set<Long> yearIds = new HashSet<>();
        for (DecisionTaskVo row : rows)
        {
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
            if (row.getCollegeId() != null)
            {
                collegeIds.add(row.getCollegeId());
            }
            if (row.getOwnerUserId() != null)
            {
                userIds.add(row.getOwnerUserId());
            }
            // 生成学年与续办学年同走一张 eval_school_year，合到一个集合里查一次
            if (row.getGenYearId() != null)
            {
                yearIds.add(row.getGenYearId());
            }
            if (row.getContinueYearId() != null)
            {
                yearIds.add(row.getContinueYearId());
            }
        }
        // 四次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> collegeNames = orgNameService.collegeNames(collegeIds);
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        Map<Long, String> yearNames = orgNameService.yearNames(yearIds);
        for (DecisionTaskVo row : rows)
        {
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setCollegeName(collegeNames.get(row.getCollegeId()));
            row.setOwnerName(userNames.get(row.getOwnerUserId()));
            row.setGenYearName(yearNames.get(row.getGenYearId()));
            row.setContinueYearName(yearNames.get(row.getContinueYearId()));
        }
    }

    /**
     * 任务编码：DT-{学年年份}-{3位序号}，与库中既有编码（DT-2026-001）保持同一形态。
     *
     * <p>并发说明：序号按「本学年前缀下已有多大序号」推导，两名用户同时新增时可能算出同一个号。
     * 这里不尝试用锁消除竞态——唯一键 uk_dt_code 是最终屏障，调用方触达主键冲突时由
     * Controller 侧兜底重试/报错，代价远小于在服务层引入分布式锁。
     * 序号取「当前最大值 + 1」而非「行数 + 1」：后者在存在删除/补录时必然撞号。
     *
     * @param yearId 生成学年ID
     * @return 任务编码
     */
    private String buildTaskCode(Long yearId)
    {
        String prefix = "DT-" + yearOfYearId(yearId) + "-";
        DecisionTask last = taskMapper.selectOne(Wrappers.<DecisionTask>lambdaQuery()
                .likeRight(DecisionTask::getTaskCode, prefix)
                .orderByDesc(DecisionTask::getTaskCode)
                .last("LIMIT 1"));
        long seq = 1L;
        if (last != null && StringUtils.isNotEmpty(last.getTaskCode()))
        {
            String tail = last.getTaskCode().substring(prefix.length());
            try
            {
                seq = Long.parseLong(tail) + 1L;
            }
            catch (NumberFormatException ignored)
            {
                // 历史脏编码（如 DT-2026-A01）不参与序号推导，退回按前缀总量递增
                Long cnt = taskMapper.selectCount(Wrappers.<DecisionTask>lambdaQuery()
                        .likeRight(DecisionTask::getTaskCode, prefix));
                seq = (cnt == null ? 0L : cnt) + 1L;
            }
        }
        return String.format("%s%03d", prefix, seq);
    }

    /**
     * 学年ID → 年份数字（用于编码前缀）。学年表不在本模块，这里按「学年ID 无法解析时取当前年」兜底，
     * 避免为拼一个编码去跨模块查 A 线的 eval_school_year。
     *
     * @param yearId 学年ID
     * @return 年份，如 2026
     */
    private String yearOfYearId(Long yearId)
    {
        String nowYear = DateUtils.dateTimeNow("yyyy");
        if (yearId == null)
        {
            return nowYear;
        }
        // 学年ID 若形如 20262027 / 2026 这类纯数字年份可直接取前四位，否则回退当前年
        String s = String.valueOf(yearId);
        if (s.length() >= 4)
        {
            String head = s.substring(0, 4);
            try
            {
                int y = Integer.parseInt(head);
                if (y >= 2000 && y <= 2999)
                {
                    return head;
                }
            }
            catch (NumberFormatException ignored)
            {
                // 落回当前年
            }
        }
        return nowYear;
    }
}
