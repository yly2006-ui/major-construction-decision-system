package com.ruoyi.sztb.fill.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.fill.domain.create.TimeCostHeartbeat;
import com.ruoyi.sztb.fill.domain.vo.BatchTimeCostVo;
import com.ruoyi.sztb.fill.domain.vo.TimeCostReportVo;

/**
 * 填报耗时埋点服务（模块 04 / T04-7）
 *
 * <p>按「册子 × 模块」记净编辑时长，用于模板优化与帮扶派单。
 * <b>BR-FILL-07 明写「不入个人考核」</b>，因此本服务刻意不提供任何按人、按专业的排行口径，
 * 批次级只出分位数与均值。
 *
 * <p><b>口径是设计决定（需求文档未定义公式）</b>：{@code eval_time_cost} 没有
 * last_heartbeat 之类的时间戳列，服务端无状态可存，所以采用「前端累加、上报增量」：
 * 编辑器内判定活跃秒数（页面可见 + 有焦点 + 距上次输入小于阈值）与挂起秒数，
 * 暂存时把两个增量带上来，服务端按 {@code (submission_id, module_code)} 累加。
 * 挂起阈值走参数 {@code ability.idleMinutes}（默认 10），由服务端随填报详情下发，
 * 前端不得硬编码——可空。
 *
 * <p><b>防刷</b>：本表没有 create_by，写歪了追不到人，所以服务端对单次增量与
 * 累计总量都做 clamp，超出部分截断并告警。
 *
 * @author ocy
 */
public interface ITimeCostService
{
    /**
     * 上报一次编辑耗时增量
     *
     * <p>按 {@code (submission_id, module_code)} 累加：首次自动写 open_at，
     * 首次携带暂存增量时写 first_save_at，每次调用 save_count + 1。
     *
     * <p>增量会被 clamp：单次 ≤ 4 小时、累计 net_minutes ≤ 64 小时，超出即截断并告警。
     *
     * @param heartbeat 心跳入参（秒）
     * @return 操作结果
     */
    R<?> heartbeat(TimeCostHeartbeat heartbeat);

    /**
     * 某册子的耗时分解报告
     *
     * @param submissionId 册子ID
     * @return 三模块（产业图 / 岗位图 / 能力表）的净时长、挂起时长、暂存次数与基准线对比
     */
    R<TimeCostReportVo> report(Long submissionId);

    /**
     * 某批次的耗时汇总（<b>只出统计量，不出排行</b>，BR-FILL-07「不入个人考核」）
     *
     * <p>返回按模块分组的均值 / 最大 / 最小 / 样本数，供教务处看「哪张表最费时间」，
     * 而不是看「哪个专业填得最慢」。
     *
     * @param batchId 批次ID
     * @return 按模块的汇总统计
     */
    R<List<BatchTimeCostVo>> batchSummary(Long batchId);

    /**
     * 把册子内三模块的净时长汇总回 {@code eval_submission.elapsed_minutes}
     *
     * <p>提交时调用。同时按参数 {@code ability.elapsedBaseline} 判定是否超基准线并置
     * {@code help_flag}（BR-FILL-08）。
     *
     * @param submissionId 册子ID
     */
    void settleOnSubmit(Long submissionId);
}
