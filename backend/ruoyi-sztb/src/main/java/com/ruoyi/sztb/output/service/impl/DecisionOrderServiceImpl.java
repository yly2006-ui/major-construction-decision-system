package com.ruoyi.sztb.output.service.impl;

import java.math.BigDecimal;
import java.util.HashMap;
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
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderOptionVo;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderVo;
import com.ruoyi.sztb.output.mapper.DecisionOrderMapper;
import com.ruoyi.sztb.output.service.IDecisionOrderService;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 决策单服务实现（模块 07）
 *
 * <p>生成规则：一个审定记录对应一张决策单（已存在则直接返回既有记录）；决策单号 DO-{学年年份}-{4位序号}。
 * 上学年决策单通过 prev_order_id 串成跨学年链路。
 *
 * <p>结论处置只允许教务处「采纳原类别」或「调整为新类别」，不记录调整后的分数值——
 * 分数由专家评分与系统加权决定，教务处改的是分类，不是分。
 *
 * @author yly
 */
@Service
@Slf4j
public class DecisionOrderServiceImpl implements IDecisionOrderService
{
    /** 决策单状态：执行中 */
    private static final String STATUS_ACTIVE = "active";

    /** 决策单状态：已闭环 */
    private static final String STATUS_CLOSED = "closed";

    /** 类别：重点强化 */
    private static final String CAT_FOCUS = "focus";

    /** 类别：结构调整 */
    private static final String CAT_RESTRUCTURE = "restructure";

    /** 类别：交叉融合 */
    private static final String CAT_CROSS = "cross";

    /** 默认复盘频率：季度 */
    private static final String FREQ_QUARTERLY = "quarterly";

    /** 下拉候选的取数上界：候选 = 专业数 × 学年度数，全校量级下也就几十到几百行 */
    private static final int OPTION_LIMIT = 500;

    /** 下拉标签里各段的分隔符 */
    private static final String LABEL_SEPARATOR = " · ";

    /** 审计业务对象类型 */
    private static final String BIZ_TYPE = "decision_order";

    @Autowired
    private DecisionOrderMapper orderMapper;

    @Autowired
    private EvalVerdictMapper evalVerdictMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    /** 行级可见范围判定（模块 07）：学院管理员＝本院，专业负责人＝本专业 */
    @Autowired
    private DecisionOrderPermissionSupport decisionOrderPermissionSupport;

    @Override
    public List<DecisionOrder> selectList(DecisionOrder query)
    {
        DecisionOrder c = query == null ? new DecisionOrder() : query;
        LambdaQueryWrapper<DecisionOrder> lqw = Wrappers.<DecisionOrder>lambdaQuery()
                .eq(c.getBatchId() != null, DecisionOrder::getBatchId, c.getBatchId())
                .eq(c.getYearId() != null, DecisionOrder::getYearId, c.getYearId())
                .eq(c.getMajorId() != null, DecisionOrder::getMajorId, c.getMajorId())
                .eq(c.getCollegeId() != null, DecisionOrder::getCollegeId, c.getCollegeId())
                .eq(StringUtils.isNotEmpty(c.getCategory()), DecisionOrder::getCategory, c.getCategory())
                .eq(StringUtils.isNotEmpty(c.getOrderStatus()), DecisionOrder::getOrderStatus, c.getOrderStatus())
                .like(StringUtils.isNotEmpty(c.getOrderCode()), DecisionOrder::getOrderCode, c.getOrderCode());
        // 分页参数先摘下：applyScope 内部要查两次库（用户→专业 / 用户→学院），
        // 会顶替列表查询吃掉 PageHelper 的 ThreadLocal，导致翻页数据恒定
        Page<?> pendingPage = PageSupport.detachPendingPage();
        // 行级收窄（2026-10-12）：学院管理员只看本院决策单、专业负责人只看本专业决策单，
        // 教务处 / 校领导 / 超管不受限。
        decisionOrderPermissionSupport.applyScope(lqw);
        PageSupport.rearm(pendingPage);
        lqw.orderByDesc(DecisionOrder::getOrderId);
        return orderMapper.selectList(lqw);
    }

    @Override
    public DecisionOrder selectById(Long orderId)
    {
        return orderId == null ? null : orderMapper.selectById(orderId);
    }

    @Override
    public DecisionOrder selectVisibleById(Long orderId)
    {
        return requireVisible(orderId);
    }

    @Override
    public List<DecisionOrder> selectByMajorVisible(Long majorId)
    {
        String error = decisionOrderPermissionSupport.majorError(majorId);
        if (error != null)
        {
            throw new ServiceException(error);
        }
        return selectByMajor(majorId);
    }

    /**
     * 取决策单并复核当前登录人的行级可见范围（模块 07）
     *
     * <p>供「按 orderId 直取」的接口共用（详情 / 调整结论 / 闭环）：这类接口没有列表条件可加，
     * 只能在取到对象之后复核一次，否则改一下 URL 里的 ID 就能看、甚至能改别学院决策单的结论。
     *
     * @param orderId 决策单ID
     * @return 决策单实体（已确认当前用户可见）
     */
    private DecisionOrder requireVisible(Long orderId)
    {
        DecisionOrder order = selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("决策单不存在");
        }
        String error = decisionOrderPermissionSupport.orderError(order);
        if (error != null)
        {
            throw new ServiceException(error);
        }
        return order;
    }

    @Override
    public List<DecisionOrder> selectByMajor(Long majorId)
    {
        if (majorId == null)
        {
            return java.util.Collections.emptyList();
        }
        return orderMapper.selectList(Wrappers.<DecisionOrder>lambdaQuery()
                .eq(DecisionOrder::getMajorId, majorId)
                .orderByDesc(DecisionOrder::getYearId));
    }

    @Override
    public List<DecisionOrderOptionVo> orderOptions(Long majorId, Long collegeId, boolean includeClosed)
    {
        // 行级收窄（2026-10-12）：受限账号只出自己范围内的单子 —— 忽略调用方传的定位参数，
        // 强制用登录人的归属；否则下拉标签会把别学院的单号 / 专业 / 学年泄出去。
        DecisionOrderPermissionSupport.Scope scope = decisionOrderPermissionSupport.currentScope();
        if (scope.byMajor())
        {
            // 专业负责人：只出本专业的单子。**collegeId 必须显式置空** ——
            // 专业负责人的 sys_user_ext 里 college_id 通常也有值（他所属的学院），
            // 两个条件一起传会变成「本专业 AND 本院」的交集，而决策单的 college_id 是
            // 审定记录冗余带出的，与专业当前归属不一致时会静默漏单（实测漏过一条）。
            majorId = scope.majorId();
            collegeId = null;
        }
        else if (scope.byCollege())
        {
            majorId = null;
            collegeId = scope.collegeId();
        }
        else if (!scope.unrestricted())
        {
            // 受限但解析不出归属：空候选（fail-closed），不退化成全量
            return List.of();
        }
        List<DecisionOrderOptionVo> rows = orderMapper.selectOrderOptions(majorId, collegeId, !includeClosed,
                OPTION_LIMIT);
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
        for (DecisionOrderOptionVo row : rows)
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
        for (DecisionOrderOptionVo row : rows)
        {
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setYearName(yearNames.get(row.getYearId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setCollegeName(collegeNames.get(row.getCollegeId()));
            row.setLabel(buildLabel(row));
        }
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DecisionOrder generateByVerdict(Long verdictId)
    {
        if (verdictId == null)
        {
            throw new ServiceException("审定记录ID不能为空");
        }
        EvalVerdict verdict = evalVerdictMapper.selectById(verdictId);
        if (verdict == null)
        {
            throw new ServiceException("审定记录不存在");
        }
        if (StringUtils.isEmpty(verdict.getFinalCategory()))
        {
            throw new ServiceException("该审定记录还没有最终结论，不能生成决策单");
        }
        // 幂等：同一审定记录只生成一张决策单
        DecisionOrder existed = orderMapper.selectOne(Wrappers.<DecisionOrder>lambdaQuery()
                .eq(DecisionOrder::getVerdictId, verdictId).last("LIMIT 1"));
        if (existed != null)
        {
            return existed;
        }

        DecisionOrder order = new DecisionOrder();
        order.setOrderCode(buildOrderCode(verdict));
        order.setBatchId(verdict.getBatchId());
        order.setYearId(verdict.getYearId());
        order.setMajorId(verdict.getMajorId());
        order.setCollegeId(verdict.getCollegeId());
        order.setVerdictId(verdictId);
        order.setCategory(verdict.getFinalCategory());
        order.setConclusion(verdict.getSysSuggestReason());
        order.setResourcePolicy(buildResourcePolicy(verdict.getFinalCategory()));
        order.setScore(verdict.getWeightedScore());
        order.setOrderStatus(STATUS_ACTIVE);
        order.setAdjustFlag("0");
        order.setReviewFreq(FREQ_QUARTERLY);
        // 跨学年对比：取该专业上一年度（year_id 小于当前）最近一张决策单，其类别即「与上年对比」的基准。
        // 不取 verdict.prevCategory —— 生成结论时该字段恒为 null，真实生成路径下对比列会永远为空。
        // 上一年度分数（last_year_score）设计稿尚无对应列，暂不提供。
        DecisionOrder prevOrder = null;
        List<DecisionOrder> history = selectByMajor(verdict.getMajorId());
        for (DecisionOrder old : history)
        {
            if (old.getYearId() != null && verdict.getYearId() != null
                    && old.getYearId() < verdict.getYearId())
            {
                prevOrder = old;
                break;
            }
        }
        if (prevOrder != null)
        {
            order.setPrevOrderId(prevOrder.getOrderId());
            // 上年类别优先取上张决策单的实际结论（含教务处 adjust 后的最终类别），审定记录的 prevCategory 兜底
            order.setLastYearCategory(StringUtils.isNotEmpty(prevOrder.getCategory())
                    ? prevOrder.getCategory() : verdict.getPrevCategory());
        }
        else
        {
            order.setLastYearCategory(verdict.getPrevCategory());
        }
        orderMapper.insert(order);
        bizAuditService.recordChange(SztbAuditModule.DECISION, SztbAuditAction.ORDER_GENERATE, BIZ_TYPE,
                order.getOrderId(), order.getOrderCode(), null, order, false);
        log.info("决策单已生成：orderId={}, code={}, majorId={}", order.getOrderId(), order.getOrderCode(),
                order.getMajorId());
        return order;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int adjust(Long orderId, String category, String adjustReason)
    {
        // 先判资源存在性、再判业务入参：否则「不存在的 orderId + 漏填理由」会报「必须填写理由」，
        // 把「记录不存在」这个更根本的事实盖掉，前端也拿不到正确的定位信息。
        DecisionOrder existing = requireVisible(orderId);
        if (StringUtils.isEmpty(adjustReason))
        {
            throw new ServiceException("调整决策单结论必须填写理由（留痕要求）");
        }
        if (sztbDictMapper.existsDictValue(SztbDictTypes.VERDICT_CATEGORY, category) == null)
        {
            throw new ServiceException(StringUtils.format("结论类别非法：{}", category));
        }
        // 未调整（类别与现值相同且已调整过）时不重复写：避免同一结论被反复 adjust 刷出多条留痕
        if (StringUtils.equals(category, existing.getCategory()))
        {
            throw new ServiceException("调整后的类别与当前类别相同，无需调整");
        }
        DecisionOrder update = new DecisionOrder();
        update.setOrderId(orderId);
        update.setCategory(category);
        update.setResourcePolicy(buildResourcePolicy(category));
        update.setAdjustFlag("1");
        update.setAdjustReason(adjustReason);
        // 并发幂等：条件调整（预期「读到的原类别」），抢不到说明已被他人调整。
        // 不用 updateById：先读后写在并发下会让两个请求同时通过上面的校验，
        // 结果是同一决策单留下两条 ORDER_ADJUST 留痕（后写覆盖前写）。
        int rows = orderMapper.adjustIfMatch(orderId, category, buildResourcePolicy(category), adjustReason,
                existing.getCategory());
        if (rows == 0)
        {
            throw new ServiceException("决策单结论已被他人调整，请刷新后重试");
        }
        bizAuditService.recordChange(SztbAuditModule.DECISION, SztbAuditAction.ORDER_ADJUST, BIZ_TYPE, orderId,
                existing.getOrderCode() + " " + existing.getCategory() + "→" + category, existing,
                orderMapper.selectById(orderId), false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int close(Long orderId)
    {
        DecisionOrder existing = requireVisible(orderId);
        if (STATUS_CLOSED.equals(existing.getOrderStatus()))
        {
            throw new ServiceException("决策单已闭环，请勿重复操作");
        }
        // 并发幂等：条件闭环（预期「读到的状态」），抢不到说明已被他人闭环。
        // 不用 updateById：先读后写在并发下会让两个请求都通过上面的校验，
        // 结果是同一决策单留下两条 ORDER_CLOSE 留痕（后写覆盖前写）。
        int rows = orderMapper.closeIfMatch(orderId, existing.getOrderStatus());
        if (rows == 0)
        {
            throw new ServiceException("决策单状态已变更（可能已被他人闭环），请刷新后重试");
        }
        bizAuditService.recordChange(SztbAuditModule.DECISION, SztbAuditAction.ORDER_CLOSE, BIZ_TYPE, orderId,
                existing.getOrderCode(), existing, orderMapper.selectById(orderId), false);
        return rows;
    }

    @Override
    public void fillDisplayNames(List<DecisionOrderVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> batchIds = new HashSet<>();
        Set<Long> yearIds = new HashSet<>();
        Set<Long> majorIds = new HashSet<>();
        Set<Long> collegeIds = new HashSet<>();
        for (DecisionOrderVo row : rows)
        {
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
            if (row.getYearId() != null)
            {
                yearIds.add(row.getYearId());
            }
            if (row.getMajorId() != null)
            {
                majorIds.add(row.getMajorId());
            }
            if (row.getCollegeId() != null)
            {
                collegeIds.add(row.getCollegeId());
            }
        }
        // 四次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> yearNames = orgNameService.yearNames(yearIds);
        Map<Long, String> majorNames = orgNameService.majorNames(majorIds);
        Map<Long, String> collegeNames = orgNameService.collegeNames(collegeIds);
        for (DecisionOrderVo row : rows)
        {
            row.setBatchName(batchNames.get(row.getBatchId()));
            row.setYearName(yearNames.get(row.getYearId()));
            row.setMajorName(majorNames.get(row.getMajorId()));
            row.setCollegeName(collegeNames.get(row.getCollegeId()));
        }
        // 「与上年对比」的分数：从上学年决策单（prev_order_id）带出加权分。
        // 设计稿没有 last_year_score 列，读时补、不落列；批次/名称两列同理批量取、不逐行查。
        Set<Long> prevOrderIds = new HashSet<>();
        for (DecisionOrderVo row : rows)
        {
            if (row.getPrevOrderId() != null)
            {
                prevOrderIds.add(row.getPrevOrderId());
            }
        }
        if (!prevOrderIds.isEmpty())
        {
            Map<Long, BigDecimal> prevScores = new HashMap<>();
            for (DecisionOrder prev : orderMapper.selectBatchIds(prevOrderIds))
            {
                prevScores.put(prev.getOrderId(), prev.getScore());
            }
            for (DecisionOrderVo row : rows)
            {
                if (row.getPrevOrderId() != null)
                {
                    row.setLastYearScore(prevScores.get(row.getPrevOrderId()));
                }
            }
        }
    }

    /**
     * 非空才收集ID，避免把 null 送进名称服务的 IN 查询
     *
     * <p>与 {@code fillDisplayNames} 的逐列判空同一口径，抽出来只是为了让
     * {@code orderOptions} 的四列收集不至于写十六行 if。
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
     * 拼下拉标签：单号在前，后面依次补专业 / 学院 / 学年，缺哪段跳哪段
     *
     * <p>放在服务端拼而不是让前端拼：这条下拉是「选完单子就知道任务会挂到哪个专业 / 学院」的入口，
     * 各段名称都来自名称服务的同一口径，服务端拼能保证不会出现半截标签。
     * 前端仍可以拿 {@code majorName} 等字段另拼，{@code label} 只是默认文案。
     *
     * @param row 已回填名称的下拉项
     * @return 形如 {@code DO-2026-0001 · 软件工程 · 计算机与信息工程学院 · 2026-2027 学年}
     */
    private String buildLabel(DecisionOrderOptionVo row)
    {
        StringBuilder sb = new StringBuilder(StringUtils.isNotEmpty(row.getOrderCode()) ? row.getOrderCode() : "");
        appendLabelPart(sb, row.getMajorName());
        appendLabelPart(sb, row.getCollegeName());
        appendLabelPart(sb, row.getYearName());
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

    /**
     * 决策单号：DO-{批次所属年份}-{4位序号}，与库中既有编码（DO-2026-001）同一形态。
     *
     * <p>并发说明：序号取「本学年已用最大序号 + 1」，两人同时生成同学年决策单时可能撞号，
     * 最终由唯一键 uk_do_code 拦下。
     *
     * <p>年份取自批次的学年（{@code verdict.yearId}）而非服务器当前年：跨年度补录历史批次时，
     * 用 now() 会把 2025-2026 的决策单编成 DO-2026-xxx，与既有编码语义冲突。
     * 学年ID 不在本模块直接可解，这里仅在形如四位年份时取前四位，否则退回当前年。
     *
     * <p>序号按<b>学年</b>取最大值而非按批次计数：编码 DO-{year}-{seq} 的唯一键作用在整条编码上，
     * 同一学年下不同批次若各自从「本批次条数+1」起编，第一批次与第二批次都会编出 -0001。
     * 取已用最大序号还能容忍历史行被删除导致的计数回退。
     *
     * @param verdict 审定记录
     * @return 决策单号
     */
    private String buildOrderCode(EvalVerdict verdict)
    {
        String year = resolveYear(verdict.getYearId());
        String prefix = "DO-" + year + "-";
        List<DecisionOrder> sameYear = orderMapper.selectList(Wrappers.<DecisionOrder>lambdaQuery()
                .likeRight(DecisionOrder::getOrderCode, prefix)
                .select(DecisionOrder::getOrderCode));
        long maxSeq = sameYear.stream()
                .map(DecisionOrder::getOrderCode)
                .filter(StringUtils::isNotEmpty)
                .map(code -> code.substring(prefix.length()))
                .map(suffix ->
                {
                    try
                    {
                        return Long.parseLong(suffix.trim());
                    }
                    catch (NumberFormatException e)
                    {
                        return 0L;
                    }
                })
                .max(Long::compareTo)
                .orElse(0L);
        return String.format("DO-%s-%04d", year, maxSeq + 1L);
    }

    /**
     * 学年ID → 年份数字。学年ID 为纯四位/八位数字年份时取前四位，否则退回服务器当前年。
     *
     * @param yearId 学年ID
     * @return 年份，如 2026
     */
    private String resolveYear(Long yearId)
    {
        String nowYear = DateUtils.dateTimeNow("yyyy");
        if (yearId == null)
        {
            return nowYear;
        }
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

    /**
     * 按结论类别给出资源政策提示文案，不做实际的资源分配计算
     *
     * @param category 结论类别
     * @return 提示文案
     */
    private String buildResourcePolicy(String category)
    {
        if (CAT_FOCUS.equals(category))
        {
            return "重点强化型：生均资源系数上浮，优先支持";
        }
        if (CAT_RESTRUCTURE.equals(category))
        {
            return "结构调整型：控制招生规模，资源随规模同步调整";
        }
        if (CAT_CROSS.equals(category))
        {
            return "交叉融合型：鼓励跨专业共享课程与师资";
        }
        return "常规支持";
    }
}
