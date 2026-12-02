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
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.expert.domain.entity.EvalReviewAssign;
import com.ruoyi.sztb.expert.domain.dto.EvalReviewAssignQueryDto;
import com.ruoyi.sztb.expert.domain.dto.EvalReviewAssignBo;
import com.ruoyi.sztb.expert.domain.dto.EvalAssignCancelBo;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignOptionVo;
import com.ruoyi.sztb.expert.domain.vo.EvalReviewAssignVo;
import com.ruoyi.sztb.expert.convert.EvalReviewAssignConvert;
import com.ruoyi.sztb.expert.service.IEvalReviewAssignService;

/**
 * 评审任务分配（模块 05）
 *
 * 一个「专家 × 专业 × 轮次」一条记录，是专家打分的入口单据。
 *
 * @author yly
 */
@Tag(name = "评审任务分配", description = "专家×专业×轮次的分配单；COI 问卷、冲突日志、评分都挂在它下面")
@RestController
@RequestMapping("/sztb/expert/assign")
public class EvalReviewAssignController extends BaseController
{
    @Autowired
    private EvalReviewAssignConvert evalReviewAssignConvert;

    @Autowired
    private IEvalReviewAssignService evalReviewAssignService;

    /**
     * 查询评审任务分配列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询评审任务分配列表", description = "按批次/提报册/专业/学院/专家/轮次/状态精确、分配编码模糊查询；"
            + "响应同时带 expertName / batchName / majorName / collegeName 展示名称，前端无需再自行映射外键")
    @PreAuthorize("@ss.hasPermi('sztb:assign:list')")
    @GetMapping("/list")
    public R<PageResult<EvalReviewAssignVo>> list(EvalReviewAssignQueryDto query)
    {
        EvalReviewAssign condition = evalReviewAssignConvert.toQueryEntity(query);
        startPage();
        List<EvalReviewAssign> list = evalReviewAssignService.selectAssignList(condition);
        List<EvalReviewAssignVo> rows = evalReviewAssignConvert.toVoList(list);
        // 批量补展示名称：四次查库覆盖整页，与行数无关
        evalReviewAssignService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 新增 COI 问卷表单的「评审任务」下拉候选
     *
     * @param batchId         批次ID（可选）
     * @param expertId        专家ID（可选）
     * @param includeSurveyed 是否包含已申报过 COI 问卷的任务（默认否）
     * @return 候选列表（名称已回填）
     */
    @Operation(summary = "COI 问卷可选的评审任务下拉", description = "给「新增 COI 问卷」表单的评审任务ID选择器用。"
            + "**默认只出还没申报过 COI 问卷的任务**（一个任务只能有一份问卷，已申报的选进去必被拒）；"
            + "includeSurveyed=true 时全量返回，那些项带非空 surveyId，前端置灰即可。"
            + "**行级收窄是强制的**：登录人绑定了专家时，无论传什么 expertId 都只返回本人名下的任务 —— "
            + "写路径的 assertOwnership 本来就会拒绝给别人的任务申报，候选里也不该出现。"
            + "教务处/超管未绑专家，按 batchId / expertId 过滤。最多 500 条，量大请先用 batchId 收窄。"
            + "assignStatus / coiStatus 是字典编码，前端按 eval_assign_status / eval_coi_status 翻译。")
    @PreAuthorize("@ss.hasPermi('sztb:assign:query')")
    @GetMapping("/options/coiCandidate")
    public R<List<EvalReviewAssignOptionVo>> coiCandidateOptions(
            @Parameter(description = "评审批次ID（可选，量大时用它收窄）")
            @RequestParam(value = "batchId", required = false) Long batchId,
            @Parameter(description = "专家ID（可选；登录人绑定了专家时此项被忽略，强制按本人收窄）")
            @RequestParam(value = "expertId", required = false) Long expertId,
            @Parameter(description = "是否包含已申报过 COI 问卷的任务，默认 false")
            @RequestParam(value = "includeSurveyed", required = false, defaultValue = "false") boolean includeSurveyed)
    {
        return R.ok(evalReviewAssignService.selectCoiCandidates(batchId, expertId, includeSurveyed));
    }

    /**
     * 查询评审任务分配详情
     *
     * @param assignId 分配ID
     * @return 分配记录
     */
    @Operation(summary = "查询评审任务分配详情", description = "按分配ID查询，"
            + "响应带 expertName / batchName / majorName / collegeName 展示名称")
    @PreAuthorize("@ss.hasPermi('sztb:assign:query')")
    @GetMapping("/{assignId}")
    public R<EvalReviewAssignVo> getInfo(@Parameter(description = "分配ID") @PathVariable Long assignId)
    {
        EvalReviewAssign assign = evalReviewAssignService.selectAssignById(assignId);
        if (assign == null)
        {
            return R.fail("评审任务分配不存在");
        }
        EvalReviewAssignVo vo = evalReviewAssignConvert.toVo(assign);
        evalReviewAssignService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 新增评审任务分配
     *
     * @param bo 分配记录
     * @return 操作结果
     */
    @Operation(summary = "新增评审任务分配", description = "分配编码留空自动生成 RA-XXXXXX；同一批次下专家+专业+轮次唯一；"
            + "分配人与分配时间由服务端记录。COI 以专家自报问卷为准：申报回避提交后任务才会锁定，分配单本身不做自动匹配")
    @PreAuthorize("@ss.hasPermi('sztb:assign:add')")
    @Log(title = "任务分配", businessType = BusinessType.INSERT)
    @PostMapping
    public R<EvalReviewAssignVo> add(@RequestBody @Validated(ValidateGroups.Create.class) EvalReviewAssignBo bo)
    {
        EvalReviewAssign e = evalReviewAssignConvert.toEntity(bo);
        evalReviewAssignService.insertAssign(e);
        EvalReviewAssignVo vo = evalReviewAssignConvert
                .toVo(evalReviewAssignService.selectAssignById(e.getAssignId()));
        evalReviewAssignService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "新增成功");
    }

    /**
     * 修改评审任务分配
     *
     * @param bo 分配记录
     * @return 操作结果
     */
    @Operation(summary = "修改评审任务分配", description = "分配编码不可改；改动批次/专业/专家/轮次会重新做唯一性校验；分配人与分配时间不接受修改")
    @PreAuthorize("@ss.hasPermi('sztb:assign:edit')")
    @Log(title = "任务分配", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<EvalReviewAssignVo> edit(@RequestBody @Validated(ValidateGroups.Update.class) EvalReviewAssignBo bo)
    {
        EvalReviewAssign e = evalReviewAssignConvert.toEntity(bo);
        evalReviewAssignService.updateAssign(e);
        EvalReviewAssignVo vo = evalReviewAssignConvert
                .toVo(evalReviewAssignService.selectAssignById(bo.getAssignId()));
        evalReviewAssignService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "修改成功");
    }

    /**
     * 删除评审任务分配（物理删除）
     *
     * @param assignId 分配ID
     * @return 操作结果
     */
    @Operation(summary = "删除评审任务分配", description = "物理删除；已有 COI 问卷/冲突日志/评分引用时拒绝删除，需改分配状态")
    @PreAuthorize("@ss.hasPermi('sztb:assign:remove')")
    @Log(title = "任务分配", businessType = BusinessType.DELETE)
    @DeleteMapping("/{assignId}")
    public R<Void> remove(@Parameter(description = "分配ID") @PathVariable Long assignId)
    {
        evalReviewAssignService.deleteAssignById(assignId);
        return R.ok(null, "删除成功");
    }

    /**
     * 撤销评审任务（教务处主动作废某个专家不用评了）
     *
     * @param assignId 分配ID
     * @param bo 撤销理由
     * @return 操作结果
     */
    @Operation(summary = "撤销评审任务",
            description = "把任务置为「已撤销」并移出终评汇总（is_final_flag=0），此后它不再计入专家均分，"
                    + "也不再阻塞「生成审定」的前置校验 —— 用于专家迟迟不交分、又确实等不到的场景。"
                    + "已提交评分的任务不允许撤销（分已产生，撤销会让已评变未评而评分记录还在），这类请走「重派」。"
                    + "理由是必填项，落审计留痕。")
    @PreAuthorize("@ss.hasPermi('sztb:assign:edit')")
    @Log(title = "任务分配", businessType = BusinessType.UPDATE)
    @PostMapping("/cancel/{assignId}")
    public R<Void> cancel(@Parameter(description = "分配ID") @PathVariable Long assignId,
                          @RequestBody @Valid EvalAssignCancelBo bo)
    {
        evalReviewAssignService.cancelAssign(assignId, bo.getReason());
        return R.ok(null, "撤销成功，该任务已退出终评汇总");
    }
}