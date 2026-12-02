package com.ruoyi.sztb.fill.controller;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.fill.domain.create.TimeCostHeartbeat;
import com.ruoyi.sztb.fill.domain.vo.BatchTimeCostVo;
import com.ruoyi.sztb.fill.domain.vo.TimeCostReportVo;
import com.ruoyi.sztb.fill.service.ITimeCostService;

/**
 * 填报耗时埋点（模块 04 / T04-7）
 *
 * 按「册子 × 模块」记净编辑时长，用于模板优化与帮扶派单。
 * **BR-FILL-07 明写「不入个人考核」**，因此本模块刻意不提供任何按人、按专业的排行口径，
 * 批次级只出分位数与均值。
 *
 * **口径是设计决定（需求文档未定义公式）**：eval_time_cost 没有 last_heartbeat 之类的时间戳列，
 * 服务端无状态可存，所以采用「前端累加、上报增量」：编辑器内判定活跃秒数（页面可见 + 有焦点 +
 * 距上次输入小于阈值）与挂起秒数，暂存时把两个增量带上来，服务端按
 * (submission_id, module_code) 累加。挂起阈值走参数 ability.idleMinutes（默认 10），
 * 由服务端随填报详情下发，**前端不得硬编码**。
 *
 * **防刷**：本表没有 create_by，写歪了追不到人，所以服务端对单次增量与累计总量都做 clamp
 * （单次 ≤ 4 小时、累计净时长 ≤ 64 小时），超出部分截断并告警。
 *
 * @author ocy
 */
@Tag(name = "填报耗时", description = "填报耗时埋点：按册子×模块记净编辑时长，只用于模板优化与帮扶派单（BR-FILL-07/08，不入个人考核）")
@RestController
@RequestMapping("/sztb/fill/timeCost")
public class TimeCostController extends BaseController {

    @Autowired
    private ITimeCostService iTimeCostService;

    // 角色：**仅专业负责人**（sztb:timeCost:add 只授给了 major_leader）；教务处/学院管理员/校领导都没有
    // 行级：visibleError + editableError 双重守卫 —— 须本专业册子，且册子仍在可编辑状态（已锁定不接受心跳）
    @Operation(summary = "上报编辑耗时增量", description = "前端在暂存时上报**增量**（不是总量）：净编辑秒数与挂起秒数。服务端按 (submission_id, module_code) 累加，首次自动写 open_at，首次携带暂存增量时写 first_save_at，每次调用 save_count + 1。异常数据会被 clamp（单次 ≤ 4 小时、累计净时长 ≤ 64 小时）而非报错——埋点数据不值得为了它打断用户的暂存动作。埋点缺失时由「耗时补录」按钮走同一接口补数" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:timeCost:add')")
    @Log(title = "填报耗时", businessType = BusinessType.INSERT)
    @PostMapping("/heartbeat")
    public R<?> heartbeat(@RequestBody @Validated TimeCostHeartbeat heartbeat){
        return iTimeCostService.heartbeat(heartbeat);
    }

    // 角色：专业负责人/教务处/校领导 —— **学院管理员(college_admin)没有 sztb:timeCost:query**，看不到耗时报告
    // 行级：visibleError —— 按册子收窄，改 URL 里的 ID 看不到别专业的耗时分解
    @Operation(summary = "查询某册子的耗时分解报告", description = "返回三模块（产业图 / 岗位图 / 能力表）的净编辑时长、挂起时长、暂存次数与基准线对比（基准线取参数 ability.elapsedBaseline）。**抄送口径**：本报告是给专业负责人自己和帮扶老师看「卡在哪张表」，不具备考核效力（BR-FILL-07）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:timeCost:query')")
    @GetMapping("/report/{submissionId}")
    public R<TimeCostReportVo> report(@Parameter(description = "册子ID") @PathVariable Long submissionId){
        return iTimeCostService.report(submissionId);
    }

    // 角色：同 /report/{submissionId} —— 专业负责人/教务处/校领导，学院管理员无此串
    // 行级：**刻意不收窄**（与上面那个 report 不同）。只出批次级分布量，没有任何可按专业/按人定位的字段，
    //    看不出「谁填得慢」，故没有可落的行级条件；代价是拿到 timeCost:query 的人都能看批次级聚合
    @Operation(summary = "查询某批次的耗时汇总", description = "按模块分组返回均值 / 最大 / 最小 / 样本数，供教务处看「哪张表最费时间」，而不是看「哪个专业填得慢」。**只出统计量，不出个人或专业排行**——BR-FILL-07「不入个人考核」是硬口径，本接口刻意不提供任何可按专业、按人排序的字段；批次下无埋点数据时返回空列表，不返回 0 值行" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:timeCost:query')")
    @GetMapping("/report/batch/{batchId}")
    public R<List<BatchTimeCostVo>> batchReport(@Parameter(description = "批次ID") @PathVariable Long batchId){
        return iTimeCostService.batchSummary(batchId);
    }
}
