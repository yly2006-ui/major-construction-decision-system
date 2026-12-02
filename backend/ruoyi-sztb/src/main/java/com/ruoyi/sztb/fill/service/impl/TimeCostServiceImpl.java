package com.ruoyi.sztb.fill.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.fill.constant.FillSubmissionStatus;
import com.ruoyi.sztb.fill.domain.create.TimeCostHeartbeat;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.domain.entity.EvalTimeCost;
import com.ruoyi.sztb.fill.domain.vo.BatchTimeCostVo;
import com.ruoyi.sztb.fill.domain.vo.TimeCostReportVo;
import com.ruoyi.sztb.fill.domain.vo.TimeCostVo;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.fill.mapper.EvalTimeCostMapper;
import com.ruoyi.sztb.fill.mapping.TimeCostMapping;
import com.ruoyi.sztb.fill.service.ITimeCostService;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IEvalParamService;

/**
 * 填报耗时埋点服务实现（模块 04 / T04-7）
 *
 * <p>净编辑时长的口径是<b>设计决定</b>（需求文档只给了「剔除 &gt;10 分钟无操作挂起」这句，
 * 没给公式）：本表没有 last_heartbeat 列，服务端无状态可存，故把「算活跃时长」这件事
 * 放在前端编辑器里做——页面可见 + 有焦点 + 距上次输入小于阈值才算活跃——
 * 暂存时把净增量与挂起增量两个数带上来，服务端只负责校验、截断、累加。
 *
 * <p>这个分工的代价是前端可以谎报，而本表<b>没有 create_by，写歪了追不到人</b>。
 * 所以服务端做了两道 clamp（单次上限、总量上限），并把超限记进告警日志——
 * 不是防作弊，是防「前端 bug 导致时长变成一个荒谬的值」把后续的帮扶判定带偏。
 *
 * @author ocy
 */
@Service
public class TimeCostServiceImpl implements ITimeCostService
{
    private static final Logger log = LoggerFactory.getLogger(TimeCostServiceImpl.class);

    /** 可埋点的模块：产业图 / 岗位图 / 能力表。P07 招生图与 P08 就业图的数据来自导入，不由专业填 */
    private static final Set<String> ALLOWED_MODULES = new HashSet<>(
            Arrays.asList("P05", "P06", "P09"));

    /** 单次上报的净时长上限：4 小时。超过基本可以断定是前端计时器写错了 */
    private static final int MAX_SINGLE_DELTA_SECONDS = 4 * 60 * 60;

    /** 单个「册子 × 模块」累计净时长上限：64 小时 */
    private static final int MAX_TOTAL_NET_MINUTES = 64 * 60;

    /** 兜底基准线（分钟）：与 eval_param_def 中 ability.elapsedBaseline 的默认值一致 */
    private static final int DEFAULT_ELAPSED_BASELINE = 480;

    /** 标志位 */
    private static final String FLAG_YES = "1";
    private static final String FLAG_NO = "0";

    private static final String BIZ_TYPE_SUBMISSION = "eval_submission";

    @Autowired
    private EvalTimeCostMapper timeCostMapper;

    @Autowired
    private EvalSubmissionMapper submissionMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalParamService evalParamService;

    /**
     * 行级可见性判定
     *
     * <p>用 {@code FillPermissionSupport} 而不是 {@code ISubmissionService}：后者会重新拉起
     * 「册子服务 ↔ 耗时服务」的循环依赖（Spring Boot 2.6+ 直接启动失败），
     * 参见 {@link FillSubmissionStatus} 的注释。本类只需要「这册子归不归当前用户」这一个判断。
     */
    @Autowired
    private FillPermissionSupport permissionSupport;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> heartbeat(TimeCostHeartbeat heartbeat)
    {
        if (heartbeat == null || heartbeat.getSubmissionId() == null)
        {
            return R.fail("上报失败，册子ID不能为空");
        }
        if (StringUtils.isEmpty(heartbeat.getModuleCode())
                || !ALLOWED_MODULES.contains(heartbeat.getModuleCode()))
        {
            // 报错文案不带页面编码：P05/P06/P09 是内部编码，用户看不懂（同 ChartServiceImpl 的 tips 口径）
            return R.fail(StringUtils.format("上报失败，模块编码非法：{}（只支持产业图 / 岗位图 / 能力表）",
                    heartbeat.getModuleCode()));
        }
        // 只有还在编辑中的册子才需要埋点；已提交/已锁定的册子不接受心跳，
        // 免得提交之后前端还在后台偷偷累加时长
        EvalSubmission submission = submissionMapper.selectById(heartbeat.getSubmissionId());
        if (submission == null)
        {
            return R.fail("上报失败，没有此册子");
        }
        // 先问「能不能碰」，再问「状态允不允许改」——顺序不能反，与 SubmissionServiceImpl.editableError 同一口径：
        // 先报状态会把「这不是你的册子」泄露成「你的册子已锁定」，让人误以为是自己的册子被锁了
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return R.fail("上报失败，" + denied);
        }
        String err = FillSubmissionStatus.editableError(submission.getStatus());
        if (err != null)
        {
            return R.fail("上报失败，" + err);
        }

        Long submissionId = heartbeat.getSubmissionId();
        String moduleCode = heartbeat.getModuleCode();
        Date now = DateUtils.getNowDate();

        EvalTimeCost existing = timeCostMapper.selectBySubmissionAndModule(submissionId, moduleCode);

        // 增量先各自 clamp，再夹总量——顺序不能反：先夹总量会让「本次该记多少」失去参照
        int netDelta = clampSingleDelta(heartbeat.getElapsedSeconds(), submissionId, moduleCode, "净编辑");
        int idleDelta = clampSingleDelta(heartbeat.getIdleSeconds(), submissionId, moduleCode, "挂起");

        // 把秒折成分钟。不足一分钟的增量按 0 计，宁可少记也不四舍五入——
        // 高频心跳下每 30 秒进位一次，一天能凭空多出好几分钟
        int netMinutes = netDelta / 60;
        int idleMinutes = idleDelta / 60;

        if (netMinutes > 0 || idleMinutes > 0)
        {
            int already = existing == null || existing.getNetMinutes() == null ? 0 : existing.getNetMinutes();
            if (already + netMinutes > MAX_TOTAL_NET_MINUTES)
            {
                int allowed = Math.max(0, MAX_TOTAL_NET_MINUTES - already);
                log.warn("填报耗时累计触及上限，本次截断：submissionId={}, moduleCode={}, 已累计={}分钟, 本次={}分钟, 实记={}分钟",
                        submissionId, moduleCode, already, netMinutes, allowed);
                netMinutes = allowed;
            }
            if (netMinutes == 0 && idleMinutes == 0)
            {
                return R.ok(null, "已累计时长达到上限，本次不再累加");
            }
            timeCostMapper.accumulate(submissionId, moduleCode, netMinutes, idleMinutes, now);
        }
        else if (existing == null)
        {
            // 增量为 0 且还没有行：仍然建行，否则 open_at 永远记不上，
            // 「打开了但一直没动」这种疑难度信号就丢了
            timeCostMapper.accumulate(submissionId, moduleCode, 0, 0, now);
        }

        // open_at / first_save_at 是「首次」语义，刻意不在 upsert 里写（那样每次都会被刷成 now）
        if (existing == null)
        {
            markTimestamp(submissionId, moduleCode, true);
        }
        else if (existing.getFirstSaveAt() == null)
        {
            markTimestamp(submissionId, moduleCode, false);
        }
        return R.ok(null, "已记录");
    }

    @Override
    public R<TimeCostReportVo> report(Long submissionId)
    {
        EvalSubmission submission = submissionId == null ? null : submissionMapper.selectById(submissionId);
        if (submission == null)
        {
            return R.fail("查询失败，没有此册子");
        }
        // 按 ID 直取的接口没有列表条件可加，只能在取到对象后复核一次可见性——
        // 否则改一下 URL 里的 ID 就能看到别专业的耗时分解（与产业图/岗位图明细接口同一处理）
        String denied = permissionSupport.visibleError(submission);
        if (denied != null)
        {
            return R.fail(denied);
        }
        List<EvalTimeCost> rows = timeCostMapper.selectList(new LambdaQueryWrapper<EvalTimeCost>()
                .eq(EvalTimeCost::getSubmissionId, submissionId)
                .orderByAsc(EvalTimeCost::getModuleCode));

        TimeCostReportVo vo = new TimeCostReportVo();
        vo.setSubmissionId(submissionId);
        vo.setModules(toVoList(rows));

        int totalNet = rows.stream()
                .mapToInt(r -> r.getNetMinutes() == null ? 0 : r.getNetMinutes()).sum();
        int totalIdle = rows.stream()
                .mapToInt(r -> r.getIdleMinutes() == null ? 0 : r.getIdleMinutes()).sum();
        int totalSave = rows.stream()
                .mapToInt(r -> r.getSaveCount() == null ? 0 : r.getSaveCount()).sum();
        vo.setTotalNetMinutes(totalNet);
        vo.setTotalIdleMinutes(totalIdle);
        vo.setTotalSaveCount(totalSave);

        int baseline = intParam(SztbParamKeys.FILL_ELAPSED_BASELINE, DEFAULT_ELAPSED_BASELINE);
        vo.setElapsedBaseline(baseline);
        vo.setHelpFlag(totalNet > baseline ? FLAG_YES : FLAG_NO);
        return R.ok(vo);
    }

    /**
     * 批次维度的耗时汇总（只出统计量，不做行级收窄）
     *
     * <p><b>刻意不加 {@code permissionSupport} 收窄</b>，与 {@link #report(Long)} 不同：
     * 本方法按 BR-FILL-07「不入个人考核」只返回<b>批次级分布量</b>——每模块的均值/最大/最小/样本数，
     * 没有任何可按专业、按人定位的字段，看不出「哪个专业填得慢」。
     * 行级收窄在这里没有可落的条件（它压根不按册子取数），强行加只会让它退化成
     * 「专业负责人看不到任何东西」，而它本来就是给教务处看「哪张表最费时间」的。
     *
     * <p>代价是：拿到 {@code sztb:timeCost:query} 的人都能看到批次级分布量。
     * 这是知情后的取舍，不是漏加守卫——若日后甲方要求连聚合量也按学院隔离，
     * 要改的是 SQL 的分组口径（按 college_id 拆），不是往这里塞一个 visibleError。
     */
    @Override
    public R<List<BatchTimeCostVo>> batchSummary(Long batchId)
    {
        if (batchId == null)
        {
            return R.fail("查询失败，批次ID不能为空");
        }
        List<Map<String, Object>> rows = timeCostMapper.summaryByBatch(batchId);
        List<BatchTimeCostVo> vos = new ArrayList<>();
        if (rows != null)
        {
            for (Map<String, Object> row : rows)
            {
                BatchTimeCostVo vo = new BatchTimeCostVo();
                vo.setModuleCode(str(row, "module_code", "moduleCode"));
                vo.setAvgNet(decimal(row, "avg_net", "avgNet"));
                vo.setMaxNet(intVal(row, "max_net", "maxNet"));
                vo.setMinNet(intVal(row, "min_net", "minNet"));
                vo.setCnt(longVal(row, "cnt"));
                vo.setModuleLabel(moduleLabel(vo.getModuleCode()));
                vos.add(vo);
            }
        }
        return R.ok(vos);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void settleOnSubmit(Long submissionId)
    {
        if (submissionId == null)
        {
            return;
        }
        Date now = DateUtils.getNowDate();
        // 三模块的提交时刻一次写掉，供「从暂存到提交隔了多久」这类分析用
        timeCostMapper.update(null, new LambdaUpdateWrapper<EvalTimeCost>()
                .eq(EvalTimeCost::getSubmissionId, submissionId)
                .isNull(EvalTimeCost::getSubmitAt)
                .set(EvalTimeCost::getSubmitAt, now)
                .set(EvalTimeCost::getUpdateTime, now));

        List<EvalTimeCost> rows = timeCostMapper.selectList(new LambdaQueryWrapper<EvalTimeCost>()
                .eq(EvalTimeCost::getSubmissionId, submissionId));
        int totalNet = rows.stream()
                .mapToInt(r -> r.getNetMinutes() == null ? 0 : r.getNetMinutes()).sum();

        // BR-FILL-08：超基准线置帮扶标记。1.0 只落标记、不真的派工单
        // （dq_ticket 是数据导入口径，语义不符，没有可落的表，详见 package-info）
        int baseline = intParam(SztbParamKeys.FILL_ELAPSED_BASELINE, DEFAULT_ELAPSED_BASELINE);
        String helpFlag = totalNet > baseline ? FLAG_YES : FLAG_NO;

        EvalSubmission update = new EvalSubmission();
        update.setSubmissionId(submissionId);
        update.setElapsedMinutes(totalNet);
        update.setHelpFlag(helpFlag);
        submissionMapper.updateById(update);

        if (FLAG_YES.equals(helpFlag))
        {
            log.info("填报耗时超基准线，已置帮扶标记：submissionId={}, 净时长={}分钟, 基准线={}分钟",
                    submissionId, totalNet, baseline);
        }
    }

    /**
     * 单次增量截断
     *
     * @param seconds 前端上报的秒数，可空
     * @param submissionId 册子ID（仅用于告警日志）
     * @param moduleCode 模块编码（仅用于告警日志）
     * @param label 中文标签（仅用于告警日志）
     * @return 截断后的秒数，负数按 0 处理
     */
    private int clampSingleDelta(Integer seconds, Long submissionId, String moduleCode, String label)
    {
        if (seconds == null || seconds <= 0)
        {
            return 0;
        }
        if (seconds > MAX_SINGLE_DELTA_SECONDS)
        {
            log.warn("填报耗时单次上报超限，已截断：submissionId={}, moduleCode={}, {}上报={}秒, 上限={}秒",
                    submissionId, moduleCode, label, seconds, MAX_SINGLE_DELTA_SECONDS);
            return MAX_SINGLE_DELTA_SECONDS;
        }
        return seconds;
    }

    /** 补写 open_at / first_save_at（「首次」语义，只在缺失时写一次） */
    private void markTimestamp(Long submissionId, String moduleCode, boolean isFirstOpen)
    {
        Date now = DateUtils.getNowDate();
        LambdaUpdateWrapper<EvalTimeCost> uw = new LambdaUpdateWrapper<EvalTimeCost>()
                .eq(EvalTimeCost::getSubmissionId, submissionId)
                .eq(EvalTimeCost::getModuleCode, moduleCode)
                .set(isFirstOpen, EvalTimeCost::getOpenAt, now)
                .set(EvalTimeCost::getFirstSaveAt, now)
                .set(EvalTimeCost::getUpdateTime, now);
        timeCostMapper.update(null, uw);
    }

    private List<TimeCostVo> toVoList(List<EvalTimeCost> rows)
    {
        List<TimeCostVo> vos = TimeCostMapping.INSTANCE.toVoList(rows);
        for (TimeCostVo vo : vos)
        {
            vo.setModuleLabel(moduleLabel(vo.getModuleCode()));
        }
        return vos;
    }

    private String moduleLabel(String moduleCode)
    {
        if (StringUtils.isEmpty(moduleCode))
        {
            return moduleCode;
        }
        String label = sztbDictMapper.selectDictLabel(SztbDictTypes.COMP_CODE, moduleCode);
        return StringUtils.isEmpty(label) ? moduleCode : label;
    }

    private int intParam(String key, int defaultValue)
    {
        BigDecimal value = evalParamService.getDecimal(key, BigDecimal.valueOf(defaultValue));
        return value == null ? defaultValue : value.intValue();
    }

    // ---- Map 取值兜底：resultType="map" 时列别名可能被驼峰化，两种键名都试 ----

    private String str(Map<String, Object> row, String... keys)
    {
        Object v = pick(row, keys);
        return v == null ? null : v.toString();
    }

    private BigDecimal decimal(Map<String, Object> row, String... keys)
    {
        Object v = pick(row, keys);
        if (v == null)
        {
            return null;
        }
        return v instanceof BigDecimal ? (BigDecimal) v : new BigDecimal(v.toString());
    }

    private Integer intVal(Map<String, Object> row, String... keys)
    {
        Object v = pick(row, keys);
        return v instanceof Number ? ((Number) v).intValue() : null;
    }

    private Long longVal(Map<String, Object> row, String... keys)
    {
        Object v = pick(row, keys);
        return v instanceof Number ? ((Number) v).longValue() : null;
    }

    private Object pick(Map<String, Object> row, String... keys)
    {
        for (String key : keys)
        {
            Object v = row.get(key);
            if (v != null)
            {
                return v;
            }
        }
        return null;
    }
}
