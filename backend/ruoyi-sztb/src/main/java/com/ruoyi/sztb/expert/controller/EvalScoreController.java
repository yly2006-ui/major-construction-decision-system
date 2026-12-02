package com.ruoyi.sztb.expert.controller;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import com.ruoyi.sztb.expert.domain.entity.EvalScore;
import com.ruoyi.sztb.expert.domain.dto.EvalScoreQueryDto;
import com.ruoyi.sztb.expert.domain.dto.EvalScoreBo;
import com.ruoyi.sztb.expert.domain.vo.EvalScoreCommentRuleVo;
import com.ruoyi.sztb.expert.domain.vo.EvalScoreVo;
import com.ruoyi.sztb.expert.convert.EvalScoreConvert;
import com.ruoyi.sztb.expert.service.IEvalScoreService;

/**
 * 专家评分（模块 05 / T05-6）
 *
 * 专家端流程：COI 申报 → 五维打分（暂存）→ 提交锁定 → 计入汇总。
 *
 * @author yly
 */
@Tag(name = "专家评分", description = "五维锚点评分；COI 未申报不允许评分，提交后锁定不可改")
@RestController
@RequestMapping("/sztb/expert/score")
public class EvalScoreController extends BaseController
{
    @Autowired
    private EvalScoreConvert evalScoreConvert;

    @Autowired
    private IEvalScoreService evalScoreService;

    /**
     * 查询评分列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询专家评分列表", description = "按批次/册子/专业/专家/状态精确、评审任务精确查询，不含五维明细；"
            + "响应同时带 expertName / batchName / majorName 展示名称，前端无需再自行映射外键")
    @PreAuthorize("@ss.hasPermi('sztb:score:list')")
    @GetMapping("/list")
    public R<PageResult<EvalScoreVo>> list(EvalScoreQueryDto query)
    {
        EvalScore condition = evalScoreConvert.toQueryEntity(query);
        startPage();
        List<EvalScore> list = evalScoreService.selectScoreList(condition);
        List<EvalScoreVo> rows = evalScoreConvert.toVoList(list);
        // 批量补展示名称：三次查库覆盖整页，与行数无关
        evalScoreService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询评分详情（含五维明细）
     *
     * @param scoreId 评分ID
     * @return 评分记录
     */
    @Operation(summary = "查询专家评分详情", description = "按评分ID查询，同时返回五维明细，"
            + "并带 expertName / batchName / majorName 展示名称")
    @PreAuthorize("@ss.hasPermi('sztb:score:query')")
    @GetMapping("/{scoreId}")
    public R<EvalScoreVo> getInfo(@Parameter(description = "评分ID") @PathVariable Long scoreId)
    {
        EvalScore score = evalScoreService.selectScoreById(scoreId);
        if (score == null)
        {
            return R.fail("评分记录不存在");
        }
        EvalScoreVo vo = evalScoreConvert.toVo(score);
        evalScoreService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 查询评语字数口径
     *
     * @return 评语字数下限
     */
    @Operation(summary = "查询评语字数下限", description = "专家端评分页取提示与拦截口径用，值来自参数 score.commentMinLength；"
            + "返回 0 表示不设下限（仅要求评语非空），前端据此隐藏「未达 N 字」提示")
    @PreAuthorize("@ss.hasPermi('sztb:score:list')")
    @GetMapping("/commentRule")
    public R<EvalScoreCommentRuleVo> commentRule()
    {
        int minLength = evalScoreService.getCommentMinLength();
        EvalScoreCommentRuleVo vo = new EvalScoreCommentRuleVo();
        vo.setMinLength(minLength);
        vo.setUnlimited(minLength <= 0);
        return R.ok(vo);
    }

    /**
     * 按评审任务查询评分
     *
     * @param assignId 评审任务ID
     * @return 评分记录，未评则 data 为 null
     */
    @Operation(summary = "按评审任务查询评分", description = "专家端进入评分页用它判断是否已评（未评返回 data=null）")
    @PreAuthorize("@ss.hasPermi('sztb:score:list')")
    @GetMapping("/byAssign/{assignId}")
    public R<EvalScoreVo> getByAssign(@Parameter(description = "评审任务ID") @PathVariable Long assignId)
    {
        EvalScoreVo vo = evalScoreConvert.toVo(evalScoreService.selectScoreByAssignId(assignId));
        if (vo != null)
        {
            evalScoreService.fillDisplayNames(List.of(vo));
        }
        return R.ok(vo);
    }

    /**
     * 新增评分（存为暂存态）
     *
     * @param bo 评分记录（含五维明细）
     * @return 操作结果
     */
    @Operation(summary = "新增专家评分", description = "五维明细随主表一起提交；总分由服务端按 weights.* 参数加权计算；"
            + "COI 问卷未提交或任务处于冲突锁定态时拒绝。归属字段（册子/专业/批次/专家/量表版本）"
            + "一律由服务端从分配单带出，无需前端传")
    @PreAuthorize("@ss.hasPermi('sztb:score:add')")
    @Log(title = "专家评分", businessType = BusinessType.INSERT)
    @PostMapping
    public R<EvalScoreVo> add(@RequestBody @Validated(ValidateGroups.Create.class) EvalScoreBo bo)
    {
        EvalScore e = evalScoreConvert.toEntity(bo);
        evalScoreService.insertScore(e);
        EvalScoreVo vo = evalScoreConvert.toVo(evalScoreService.selectScoreById(e.getScoreId()));
        evalScoreService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "新增成功");
    }

    /**
     * 修改评分（仅暂存态）
     *
     * @param bo 评分记录
     * @return 操作结果
     */
    @Operation(summary = "修改专家评分", description = "仅暂存态可改；只需传 scoreId + 要改的业务字段"
            + "（评语/总体判断/署名/材料完整性等）；传了五维明细则整体重建并重算总分；已提交的拒绝修改")
    @PreAuthorize("@ss.hasPermi('sztb:score:edit')")
    @Log(title = "专家评分", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<EvalScoreVo> edit(@RequestBody @Validated(ValidateGroups.Update.class) EvalScoreBo bo)
    {
        EvalScore e = evalScoreConvert.toEntity(bo);
        evalScoreService.updateScore(e);
        EvalScoreVo vo = evalScoreConvert.toVo(evalScoreService.selectScoreById(bo.getScoreId()));
        evalScoreService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "修改成功");
    }

    /**
     * 提交评分（提交后锁定）
     *
     * @param scoreId 评分ID
     * @return 操作结果
     */
    @Operation(summary = "提交专家评分", description = "校验评语字数（score.commentMinLength）、五维齐全；"
            + "材料引用（comment_ref）非必填、材料不完整不限制结论类别；提交后锁定并联动分配单状态")
    @PreAuthorize("@ss.hasPermi('sztb:score:submit')")
    @Log(title = "专家评分", businessType = BusinessType.UPDATE)
    @PostMapping("/{scoreId}/submit")
    public R<Void> submit(@Parameter(description = "评分ID") @PathVariable Long scoreId)
    {
        evalScoreService.submitScore(scoreId);
        return R.ok(null, "提交成功");
    }

    /**
     * 删除评分（仅暂存态，含五维明细）
     *
     * @param scoreId 评分ID
     * @return 操作结果
     */
    @Operation(summary = "删除专家评分", description = "仅暂存态可删，连带删除五维明细；已提交的属于评审留痕，不允许删除")
    @PreAuthorize("@ss.hasPermi('sztb:score:remove')")
    @Log(title = "专家评分", businessType = BusinessType.DELETE)
    @DeleteMapping("/{scoreId}")
    public R<Void> remove(@Parameter(description = "评分ID") @PathVariable Long scoreId)
    {
        evalScoreService.deleteScoreById(scoreId);
        return R.ok(null, "删除成功");
    }
}