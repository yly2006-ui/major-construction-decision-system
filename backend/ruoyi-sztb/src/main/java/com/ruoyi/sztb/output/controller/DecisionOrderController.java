package com.ruoyi.sztb.output.controller;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.output.service.IDecisionOrderService;
import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.output.domain.dto.DecisionOrderQueryDto;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderOptionVo;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderVo;
import com.ruoyi.sztb.output.convert.DecisionOrderConvert;
/**
 * 决策单（模块 07 输出与决策执行）
 *
 * @author yly
 */
@Tag(name = "决策单", description = "审定通过后按专业生成的决策单：结论类别、与上年对比、资源政策；下挂行动任务，跨学年滚动")
@RestController
@RequestMapping("/sztb/output/order")
public class DecisionOrderController extends BaseController
{
    @Autowired
    private DecisionOrderConvert decisionOrderConvert;

    @Autowired
    private IDecisionOrderService decisionOrderService;

    /**
     * 查询决策单列表
     *
     * @return 结果
     */
    // 角色：教务处/学院管理员/专业负责人 —— sztb:order:list；超管直通
    // 行级：收窄 —— 学院管理员＝本院决策单，专业负责人＝本专业决策单，
    //       教务处/校领导/超管不受限（DecisionOrderPermissionSupport，2026-10-12 补）
    @Operation(summary = "查询决策单列表", description = "按批次 / 学年 / 专业 / 学院 / 状态筛选，"
            + "一行一个专业的决策单；响应带 batchName / yearName / majorName / collegeName 展示名。"
            + "**结果已按登录人身份收窄**：学院管理员只看本院、专业负责人只看本专业，"
            + "教务处 / 校领导 / 超管才看得到全校")
    @PreAuthorize("@ss.hasPermi('sztb:order:list')")
    @GetMapping("/list")
    public R<PageResult<DecisionOrderVo>> list(DecisionOrderQueryDto query)
    {
        DecisionOrder condition = decisionOrderConvert.toQueryEntity(query);
        startPage();
        List<DecisionOrder> list = decisionOrderService.selectList(condition);
        List<DecisionOrderVo> rows = decisionOrderConvert.toVoList(list);
        // 批量补展示名称：四次查库覆盖整页，与行数无关
        decisionOrderService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 按决策单ID查询
     *
     * @return 结果
     */
    // 角色：教务处/学院管理员/专业负责人 —— sztb:order:query；超管直通
    // 行级：收窄 —— 按 ID 直取后复核归属，改 URL 里的 orderId 也看不到别学院/别专业的决策单
    @Operation(summary = "查询决策单详情", description = "按 orderId 查一条：结论类别、加权分、"
            + "上学年类别与上年决策单、资源政策提示，以及教务处是否调整过（adjustFlag / adjustReason）。"
            + "**按登录人身份复核归属**：不在自己可见范围内的决策单返回业务错误，不是静默返回空")
    @PreAuthorize("@ss.hasPermi('sztb:order:query')")
    @GetMapping("/{orderId}")
    public R<DecisionOrderVo> getInfo(@Parameter(description = "orderId") @PathVariable Long orderId)
    {
        // 内含行级复核：查不到、或不在当前登录人可见范围内，都抛业务异常
        DecisionOrder order = decisionOrderService.selectVisibleById(orderId);
        DecisionOrderVo vo = decisionOrderConvert.toVo(order);
        decisionOrderService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 按专业查跨学年决策单链路
     *
     * @return 结果
     */
    // 行级：收窄 —— majorId 是路径参数，不复核就能拿任意专业ID读出它逐年的类别与分数
    @Operation(summary = "查询某专业的决策单历史", description = "按专业返回其历年决策单（跨学年滚动链路 BR-ACAD-07），"
            + "用来看这个专业逐年被定成哪一类、是在往上走还是往下滑。"
            + "**限自己可见范围内的专业**，越权返回业务错误")
    @PreAuthorize("@ss.hasPermi('sztb:order:query')")
    @GetMapping("/byMajor/{majorId}")
    public R<List<DecisionOrderVo>> byMajor(@Parameter(description = "majorId") @PathVariable Long majorId)
    {
        List<DecisionOrderVo> rows = decisionOrderConvert.toVoList(
                decisionOrderService.selectByMajorVisible(majorId));
        decisionOrderService.fillDisplayNames(rows);
        return R.ok(rows);
    }

    /**
     * 决策单下拉选项
     *
     * @param majorId 专业ID（可选）
     * @param collegeId 学院ID（可选）
     * @param includeClosed 是否包含已闭环的决策单（默认否）
     * @return 结果
     */
    @Operation(summary = "决策单下拉选项", description = "给「新增行动任务」表单的决策单ID选择器用，台账筛选栏亦可复用。"
            + "**默认只出未闭环的单子**（滤掉 closed）—— 已闭环的决策单不再作为执行中的单子跟踪，"
            + "往里挂新任务只会挂出孤儿行；需要看历史闭环单时传 includeClosed=true。"
            + "响应带 batchName / yearName / majorName / collegeName 与服务端拼好的 label，"
            + "**选完单子前端就能回显专业 / 学院 / 学年 —— 专业ID 与学院ID 不必让用户另选**："
            + "新增任务的入参里这两项留空即可，服务端会从决策单冗余带出（让用户另选反而能造出不一致行）。"
            + "最多 500 条，量大请先用 majorId / collegeId 收窄。"
            + "路径 /options/order 段数为 2，与下面的 /{orderId}（1 段）不会互相抢匹配")
    @PreAuthorize("@ss.hasPermi('sztb:order:list')")
    @GetMapping("/options/order")
    public R<List<DecisionOrderOptionVo>> orderOptions(
            @Parameter(description = "专业ID（可选，传了只出该专业的单子）")
            @RequestParam(value = "majorId", required = false) Long majorId,
            @Parameter(description = "学院ID（可选，传了只出该学院各专业的单子）")
            @RequestParam(value = "collegeId", required = false) Long collegeId,
            @Parameter(description = "是否包含已闭环的决策单，默认 false")
            @RequestParam(value = "includeClosed", required = false, defaultValue = "false") boolean includeClosed)
    {
        return R.ok(decisionOrderService.orderOptions(majorId, collegeId, includeClosed));
    }

    /**
     * 按审定记录生成决策单（已有则返回既有记录）
     *
     * @return 结果
     */
    @Operation(summary = "按审定记录生成决策单", description = "**决策单的起点**：前置为该审定记录已存在。"
            + "一个专业一个批次只建一条，已生成过则直接返回既有记录（幂等，不会重复建单）。"
            + "生成时带上该专业上学年类别与上年决策单 ID，串起跨学年链路")
    @PreAuthorize("@ss.hasPermi('sztb:order:generate')")
    @Log(title = "决策单", businessType = BusinessType.INSERT)
    @PostMapping("/generate/{verdictId}")
    public R<DecisionOrderVo> generate(@Parameter(description = "verdictId") @PathVariable Long verdictId)
    {
        DecisionOrderVo vo = decisionOrderConvert.toVo(decisionOrderService.generateByVerdict(verdictId));
        decisionOrderService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 调整决策单结论类别
     *
     * <p>{@code category} 与 {@code adjustReason} 均必填：类别取字典 eval_verdict_category，
     * 理由为留痕强制项。用查询参数而非请求体承载，前端拼接时需对理由做 URL 编码。
     *
     * @param orderId 决策单ID
     * @param category 新类别，字典 eval_verdict_category
     * @param adjustReason 调整理由（必填，留痕）
     * @return 结果
     */
    // 行级：收窄 —— 按 orderId 直取后复核归属（与详情同一套口径）
    @Operation(summary = "教务处调整结论类别",
            description = "改决策单的最终类别（字典 eval_verdict_category）。category 与 adjustReason 均必填"
                    + "——调整必须留理由，落 adjustFlag=1 与理由文本。"
                    + "⚠️ 两个入参走查询参数而非请求体，前端需对理由做 URL 编码")
    @PreAuthorize("@ss.hasPermi('sztb:order:adjust')")
    @Log(title = "决策单", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderId}/adjust")
    public R<Void> adjust(@Parameter(description = "orderId") @PathVariable Long orderId, @Parameter(description = "category") @RequestParam(required = false) String category, @Parameter(description = "adjustReason") @RequestParam(required = false) String adjustReason)
    {
        decisionOrderService.adjust(orderId, category, adjustReason);
        return R.ok(null, "调整成功");
    }

    /**
     * 决策单闭环
     *
     * @return 结果
     */
    // 行级：收窄 —— 与调整结论同一口径
    @Operation(summary = "决策单闭环", description = "**决策单的终点**：这个专业的行动任务办完了，"
            + "把决策单置为闭环（closed）收尾，之后不再作为执行中的单子跟踪")
    @PreAuthorize("@ss.hasPermi('sztb:order:close')")
    @Log(title = "决策单", businessType = BusinessType.UPDATE)
    @PutMapping("/{orderId}/close")
    public R<Void> close(@Parameter(description = "orderId") @PathVariable Long orderId)
    {
        decisionOrderService.close(orderId);
        return R.ok(null, "闭环成功");
    }
}