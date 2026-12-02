package com.ruoyi.sztb.expert.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.expert.domain.vo.CoiMatchVo;
import com.ruoyi.sztb.expert.service.IEvalCoiMatchService;

/**
 * COI 冲突自动匹配预检（模块 05）
 *
 * 用途：教务处在**组建评审组时**先查一次，避免把有冲突的专家分下去之后才发现。
 *
 * <p><b>纯预检，不改变任何状态</b>：不写 {@code eval_conflict_log}、不改分配单，
 * 只返回「是否命中 + 命中依据」，调用后系统状态与调用前完全一致。
 *
 * <p><b>1.0 不在分配时落锁</b>（收口提交 {@code a378eaf}，2026-09-17 决策）：
 * {@code POST /sztb/expert/assign} <b>不接入</b>本匹配，新建分配单的 COI 状态是
 * 「未申报」（专家随后自填问卷才有值）。因此本接口<b>不是</b>绕过不了的那道防线——
 * 命中真正的生效依赖两条<b>人工链路</b>：
 * <ol>
 *   <li>专家自填 COI 问卷（declare_avoid=1）；</li>
 *   <li>教务处登记冲突处置日志（{@code /sztb/expert/coi/conflict}）确认。</li>
 * </ol>
 * 「分配即自动匹配并按命中置 coi_locked」属 <b>2.0 预留</b>，
 * 口径与 {@link IEvalCoiMatchService} 类注释一致。
 *
 * <p><b>参数口径与原型的差异</b>：原型为
 * {@code GET /api/experts/coi-check/:expertId/:majorId}（按专业），
 * 本接口改为 {@code submissionId}（按提报册）。
 * 原因：COI 比对的右侧是「该册子产业图上的链上证据企业」，同一专业不同学年、
 * 不同批次提交的证据企业可能不同，按提报册比对才是准确口径（且专家实际评审的对象也是册子）。
 *
 * @author yly
 */
@Tag(name = "COI 冲突匹配", description = "分配前预检专家与被评提报册是否存在利益冲突（只读，不落任何状态）")
@RestController
@RequestMapping("/sztb/expert/coi/match")
public class EvalCoiMatchController extends BaseController
{
    @Autowired
    private IEvalCoiMatchService evalCoiMatchService;

    /**
     * 预检某专家对某提报册是否存在利益冲突
     *
     * @param expertId 专家ID
     * @param submissionId 提报册ID（被评对象）
     * @return 匹配结果：hit=true 时带 matchType / 企业名 / 统一社会信用代码 / 说明
     */
    @Operation(summary = "预检 COI 冲突", description = "比对专家的企业关系与该提报册产业图链上证据企业；"
            + "命中优先级：同一家企业（ent_id 相等）> 企业名称完全相同 > 曾用名完全相同。"
            + "三档均为精确比对，不支持传部分名称的模糊查询。纯只读，不改变任何状态")
    @PreAuthorize("@ss.hasPermi('sztb:coi:query')")
    @GetMapping("/{expertId}/{submissionId}")
    public R<CoiMatchVo> match(
            @Parameter(description = "专家ID") @PathVariable Long expertId,
            @Parameter(description = "提报册ID（被评对象）") @PathVariable Long submissionId)
    {
        return R.ok(evalCoiMatchService.match(expertId, submissionId));
    }
}