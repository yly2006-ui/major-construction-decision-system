package com.ruoyi.sztb.fill.mapper;

import java.util.Date;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.EvalTimeCost;
import org.springframework.stereotype.Repository;

/**
 * 填报耗时埋点 Mapper（模块 04 / T04-7）
 *
 * <p>按「册子 × 模块」记净编辑时长。前端只上报增量，服务端按 (submission_id, module_code)
 * 累加，靠 uk_tc_sub_module 唯一键兜住并发首插。
 *
 * <p><b>BR-FILL-07 明写「不入个人考核」</b>：本 Mapper 不提供任何按人、按专业维度的耗时查询，
 * 汇总只到「模块」这一层（见 {@link #summaryByBatch(Long)}）。
 *
 * 自定义 SQL 见 resources/mapper/fill/EvalTimeCostMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface EvalTimeCostMapper extends BaseMapper<EvalTimeCost>
{
    /**
     * 取某册子某模块的耗时埋点行（打开编辑器时回显已累计时长）
     *
     * @param submissionId 册子ID
     * @param moduleCode 模块，字典 eval_comp_code：P05产业图 / P06岗位图 / P09能力表
     * @return 埋点行，不存在时返回 null
     */
    EvalTimeCost selectBySubmissionAndModule(@Param("submissionId") Long submissionId,
                                             @Param("moduleCode") String moduleCode);

    /**
     * 累加一次暂存的耗时增量（一条 upsert）
     *
     * <p>净时长与挂起时长用累加而非覆盖：前端只报「本次暂存区间内的增量」，
     * 服务端负责 clamp（单次增量上限、总量上限）后再交给本方法。
     * save_count 每次暂存 +1，是「疑难度」的代理指标。
     *
     * <p>open_at / first_save_at / submit_at 是「首次/最后一次」语义，<b>不走本方法</b>——
     * 它们由服务层单独 update，避免 upsert 的时候被顺手覆盖成当前时间。
     *
     * @param submissionId 册子ID
     * @param moduleCode 模块，字典 eval_comp_code
     * @param netDelta 本次净编辑分钟增量
     * @param idleDelta 本次被剔除的挂起分钟增量
     * @param now 服务端当前时间（库中 create_time / update_time 无默认值，必须显式赋值）
     * @return 影响行数（1=新插或更新）
     */
    int accumulate(@Param("submissionId") Long submissionId,
                   @Param("moduleCode") String moduleCode,
                   @Param("netDelta") int netDelta,
                   @Param("idleDelta") int idleDelta,
                   @Param("now") Date now);

    /**
     * 批次维度的耗时汇总（模板优化与帮扶派单的参数校准）
     *
     * <p><b>只出「模块 × 统计量」的汇总，不带专业ID、不带填报人</b>——
     * BR-FILL-07 明写「不入个人考核」，一旦按人或按专业出排行，填报耗时就会变成考核指标，
     * 前端也会跟着填假数据。这是本方法刻意不做的事，改之前请先改需求。
     *
     * <p>每行含 {@code module_code / avg_net / max_net / min_net / cnt}。
     *
     * @param batchId 批次ID
     * @return 按模块分组的汇总行
     */
    List<Map<String, Object>> summaryByBatch(@Param("batchId") Long batchId);
}
