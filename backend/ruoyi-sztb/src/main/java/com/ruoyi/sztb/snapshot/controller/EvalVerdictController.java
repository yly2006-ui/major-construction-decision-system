package com.ruoyi.sztb.snapshot.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.snapshot.domain.entity.EvalRuleScore;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.domain.entity.WfVerdictAudit;
import com.ruoyi.sztb.snapshot.domain.dto.EvalRuleScoreQueryDto;
import com.ruoyi.sztb.snapshot.domain.dto.EvalVerdictQueryDto;
import com.ruoyi.sztb.snapshot.domain.dto.WfVerdictAuditBatchBo;
import com.ruoyi.sztb.snapshot.domain.dto.WfVerdictAuditBo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalRuleScoreVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictOptionVo;
import com.ruoyi.sztb.snapshot.domain.vo.EvalVerdictVo;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditBatchResultVo;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditVo;
import com.ruoyi.sztb.snapshot.convert.EvalRuleScoreConvert;
import com.ruoyi.sztb.snapshot.convert.EvalVerdictConvert;
import com.ruoyi.sztb.snapshot.convert.WfVerdictAuditConvert;
import com.ruoyi.sztb.snapshot.service.IEvalVerdictService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 规则分与审定（模块 06）
 *
 * 流程：冻结快照 → 计算规则分 → 生成审定（加权分划三类）→ 双闸门审核 → 教务处审定通过。
 *
 * @author yly
 */
@Tag(name = "规则分与审定", description = "加权汇总、按加权分划三类、双闸门审核与审定")
@RestController
@RequestMapping("/sztb/verdict")
public class EvalVerdictController extends BaseController
{
    /** 规则分映射（eval_rule_score）：只读聚合，无 toEntity(Bo) */
    @Autowired
    private EvalRuleScoreConvert evalRuleScoreConvert;

    /** 审定结论映射（eval_verdict） */
    @Autowired
    private EvalVerdictConvert evalVerdictConvert;

    /** 闸门审核留痕映射（wf_verdict_audit） */
    @Autowired
    private WfVerdictAuditConvert wfVerdictAuditConvert;

    @Autowired
    private IEvalVerdictService evalVerdictService;

    /**
     * 计算规则分
     *
     * @param submissionId 提报册ID
     * @return 规则分记录
     */
    @Operation(summary = "计算规则分", description = "以最新快照为输入，五维档位取**专业负责人能力表自评**（fill_ability_self，五维必须齐全），"
            + "按 weights.*Dim 参数加权重得规则分；专家评分只进专家均分，两路输入分离，故本接口不依赖专家是否已评分。"
            + "一册只保留一条计算留痕。属教务处动作（教务处取专家均分与规则分加权出综合分），权限与「看」拆开")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:calc')")
    @Log(title = "规则分与审定", businessType = BusinessType.INSERT)
    @PostMapping("/rule/calc/{submissionId}")
    public R<EvalRuleScoreVo> calcRuleScore(@Parameter(description = "提报册ID") @PathVariable Long submissionId)
    {
        return R.ok(evalRuleScoreConvert.toVo(evalVerdictService.calcRuleScore(submissionId)));
    }

    /**
     * 查询规则分列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询规则分列表", description = "按批次/专业/册子查询")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:list')")
    @GetMapping("/rule/list")
    public R<PageResult<EvalRuleScoreVo>> ruleList(EvalRuleScoreQueryDto query)
    {
        EvalRuleScore condition = evalRuleScoreConvert.toQueryEntity(query);
        startPage();
        List<EvalRuleScore> list = evalVerdictService.selectRuleScoreList(condition);
        List<EvalRuleScoreVo> rows = evalRuleScoreConvert.toVoList(list);
        // 批量补展示名称：两次查库覆盖整页，与行数无关
        evalVerdictService.fillRuleScoreNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 生成审定记录
     *
     * @param submissionId 提报册ID
     * @return 审定记录
     */
    @Operation(summary = "生成审定记录", description = "加权汇总（规则分/专家均分比例走参数）→ 按加权分对照分界线划三类 → 系统建议类别。"
            + "属教务处动作，权限与「看」拆开")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:generate')")
    @Log(title = "规则分与审定", businessType = BusinessType.INSERT)
    @PostMapping("/generate/{submissionId}")
    public R<EvalVerdictVo> generate(@Parameter(description = "提报册ID") @PathVariable Long submissionId)
    {
        return R.ok(evalVerdictConvert.toVo(evalVerdictService.generateVerdict(submissionId)));
    }

    /**
     * 查询审定记录列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询审定记录列表", description = "按批次/专业/状态查询；"
            + "响应同时带 batchName / majorName / collegeName 展示名称，前端无需再自行映射外键")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:list')")
    @GetMapping("/list")
    public R<PageResult<EvalVerdictVo>> list(EvalVerdictQueryDto query)
    {
        EvalVerdict condition = evalVerdictConvert.toQueryEntity(query);
        startPage();
        List<EvalVerdict> list = evalVerdictService.selectVerdictList(condition);
        List<EvalVerdictVo> rows = evalVerdictConvert.toVoList(list);
        // 批量补展示名称：三次查库覆盖整页，与行数无关
        evalVerdictService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 「生成决策单」表单的审定记录下拉候选
     *
     * @param batchId          批次ID（可选）
     * @param majorId          专业ID（可选）
     * @param collegeId        学院ID（可选）
     * @param includeGenerated 是否包含已生成过决策单的审定（默认否）
     * @return 候选列表（名称已回填，label 已拼好）
     */
    @Operation(summary = "可生成决策单的审定记录下拉", description = "给「生成决策单」表单的审定记录ID选择器用。"
            + "候选 = 审定已通过（approved）且最终类别非空的审定记录，与生成接口的前置校验严格对齐"
            + "——候选里选得到的，提交就必须能成功；不按类别过滤，培育观察（incubating）同样能生成决策单，"
            + "它只是不进三张清单。"
            + "**默认只出还没生成过决策单的审定**（生成接口按审定记录幂等，已生成的再点只会返回既有单子）；"
            + "includeGenerated=true 时全量返回，那些项带非空 orderId / orderCode，前端置灰即可。"
            + "响应带 batchName / yearName / majorName / collegeName 与服务端拼好的 label，"
            + "**选完审定记录前端就能回显专业 / 学院 —— 生成时这几项不必回传**，"
            + "服务端一律从审定记录带出（让用户另选反而能造出不一致行）。"
            + "finalCategory 是字典 eval_verdict_category 编码，前端自行翻译。"
            + "最多 500 条，量大请先用 batchId / majorId 收窄。"
            + "路径 /options/orderCandidate 段数为 2，与下面的 /{verdictId}（1 段）不会互相抢匹配")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:list')")
    @GetMapping("/options/orderCandidate")
    public R<List<EvalVerdictOptionVo>> orderCandidateOptions(
            @Parameter(description = "评审批次ID（可选，量大时用它收窄）")
            @RequestParam(value = "batchId", required = false) Long batchId,
            @Parameter(description = "专业ID（可选，传了只出该专业的审定）")
            @RequestParam(value = "majorId", required = false) Long majorId,
            @Parameter(description = "学院ID（可选，传了只出该学院各专业的审定）")
            @RequestParam(value = "collegeId", required = false) Long collegeId,
            @Parameter(description = "是否包含已生成过决策单的审定，默认 false")
            @RequestParam(value = "includeGenerated", required = false, defaultValue = "false") boolean includeGenerated)
    {
        return R.ok(evalVerdictService.selectOrderCandidates(batchId, majorId, collegeId, includeGenerated));
    }

    /**
     * 查询审定详情
     *
     * @param verdictId 审定记录ID
     * @return 审定记录
     */
    @Operation(summary = "查询审定详情", description = "含加权分依据、系统建议与最终类别，"
            + "并带 batchName / majorName / collegeName 展示名称")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:list')")
    @GetMapping("/{verdictId}")
    public R<EvalVerdictVo> getInfo(@Parameter(description = "审定记录ID") @PathVariable Long verdictId)
    {
        EvalVerdict verdict = evalVerdictService.selectVerdictById(verdictId);
        String visibleError = evalVerdictService.verdictVisibleError(verdict);
        if (visibleError != null)
        {
            return R.fail(visibleError);
        }
        EvalVerdictVo vo = evalVerdictConvert.toVo(verdict);
        evalVerdictService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 提交闸门审核
     *
     * @param bo 审核留痕
     * @return 操作结果
     */
    @Operation(summary = "提交闸门审核", description = "闸门两层：college 学院初审通过后进教务处审定；office 审定通过即完成，"
            + "可在 formalCheckJson 里携带 {\"finalCategory\":\"xx\",\"adjustReason\":\"xx\"} 调整类别（调整必填理由）。"
            + "院长与教务处均持有该权限（院长走 college 层），权限与「看」拆开")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:gateAudit')")
    @Log(title = "规则分与审定", businessType = BusinessType.UPDATE)
    @PostMapping("/gate/audit")
    public R<Void> gateAudit(@RequestBody @Valid WfVerdictAuditBo bo)
    {
        WfVerdictAudit audit = wfVerdictAuditConvert.toEntity(bo);
        return R.toR(evalVerdictService.submitGateAudit(audit));
    }

    /**
     * 批量提交闸门审核
     *
     * @param bo 批量提交入参
     * @return 逐单结果明细与成功 / 失败计数
     */
    @Operation(summary = "批量提交闸门审核", description = "与单条「提交闸门审核」同一套校验（闸门顺序、学院初审限本院、并发幂等），"
            + "只是把「逐条点」收成「一次点一批」：闸门类型 / 结论 / 意见整批共享，逐条变的只有 verdictIds。"
            + "**逐单独立事务、允许部分成功** —— 某单失败只记该单原因，不影响其余单（本院册子里混进一条别院的，"
            + "其余照常通过，返回明细里那条成功为 false）。"
            + "入参 verdictIds 先去重保序，单批上限 50 条，超限整批拒绝。"
            + "**批量只走「按系统建议通过」**：教务处审定的类别调整必须逐条填理由，带了 finalCategory 直接报错，"
            + "要改判请走单条接口 /gate/audit。注意批量把影响面放大（一次过 50 册），"
            + "前端应在提交前把本批条数与涉及专业回显给用户确认。"
            + "权限与单条相同（sztb:verdict:gateAudit，院长 / 教务处均持有）")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:gateAudit')")
    @Log(title = "规则分与审定", businessType = BusinessType.UPDATE)
    @PostMapping("/gate/auditBatch")
    public R<WfVerdictAuditBatchResultVo> gateAuditBatch(@RequestBody @Valid WfVerdictAuditBatchBo bo)
    {
        return evalVerdictService.submitGateAuditBatch(bo);
    }

    /**
     * 查询闸门留痕
     *
     * @param verdictId 审定记录ID
     * @return 留痕列表
     */
    @Operation(summary = "查询闸门留痕", description = "某审定记录的全部闸门审核记录，最新在前；审定记录不存在时返回错误，不静默给空列表")
    @PreAuthorize("@ss.hasPermi('sztb:verdict:list')")
    @GetMapping("/gate/{verdictId}")
    public R<List<WfVerdictAuditVo>> gateList(@Parameter(description = "审定记录ID") @PathVariable Long verdictId)
    {
        // 与 /verdict/{verdictId} 同口径：父资源不存在或跨院不可见直接报错，避免「查不到」与「还没审核」被混为一谈
        EvalVerdict verdict = evalVerdictService.selectVerdictById(verdictId);
        String visibleError = evalVerdictService.verdictVisibleError(verdict);
        if (visibleError != null)
        {
            return R.fail(visibleError);
        }
        List<WfVerdictAuditVo> rows = wfVerdictAuditConvert.toVoList(evalVerdictService.selectGateAudits(verdictId));
        // 批量补展示名称：两次查库覆盖整页，与行数无关
        evalVerdictService.fillGateAuditNames(rows);
        return R.ok(rows);
    }
}
