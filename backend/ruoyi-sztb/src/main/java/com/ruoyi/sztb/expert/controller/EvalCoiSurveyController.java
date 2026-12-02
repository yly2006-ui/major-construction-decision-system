package com.ruoyi.sztb.expert.controller;

import java.util.ArrayList;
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
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import com.ruoyi.sztb.expert.domain.entity.EvalCoiSurvey;
import com.ruoyi.sztb.expert.domain.dto.EvalCoiSurveyQueryDto;
import com.ruoyi.sztb.expert.domain.dto.EvalCoiSurveyBo;
import com.ruoyi.sztb.expert.domain.dto.EvalCoiSurveyBatchBo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiBatchResultVo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiPendingVo;
import com.ruoyi.sztb.expert.domain.vo.EvalCoiSurveyVo;
import com.ruoyi.sztb.expert.convert.EvalCoiSurveyConvert;
import com.ruoyi.sztb.expert.service.IEvalCoiSurveyService;

/**
 * COI 利益冲突申报问卷（模块 05）
 *
 * COI 双防线的第一道。四项强制申报，任一为「是」即命中并生成明细。
 *
 * @author yly
 */
@Tag(name = "COI 问卷与命中", description = "利益冲突申报问卷：四项强制申报、命中明细、提交后锁定")
@RestController
@RequestMapping("/sztb/expert/coi/survey")
public class EvalCoiSurveyController extends BaseController
{
    @Autowired
    private EvalCoiSurveyConvert evalCoiSurveyConvert;

    @Autowired
    private IEvalCoiSurveyService evalCoiSurveyService;

    /**
     * 查询 COI 问卷列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询 COI 问卷列表", description = "按评审任务/专家/专业/批次/是否命中/是否申报回避查询，不含命中明细；"
            + "响应同时带 expertName / batchName / majorName 展示名称，前端无需再自行映射外键")
    @PreAuthorize("@ss.hasPermi('sztb:coi:list')")
    @GetMapping("/list")
    public R<PageResult<EvalCoiSurveyVo>> list(EvalCoiSurveyQueryDto query)
    {
        EvalCoiSurvey condition = evalCoiSurveyConvert.toQueryEntity(query);
        startPage();
        List<EvalCoiSurvey> list = evalCoiSurveyService.selectSurveyList(condition);
        List<EvalCoiSurveyVo> rows = evalCoiSurveyConvert.toVoList(list);
        // 批量补展示名称：三次查库覆盖整页，与行数无关
        evalCoiSurveyService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询 COI 问卷详情（含命中明细）
     *
     * @param surveyId 问卷ID
     * @return 问卷
     */
    @Operation(summary = "查询 COI 问卷详情", description = "按问卷ID查询，同时返回命中明细列表，"
            + "并带 expertName / batchName / majorName 展示名称")
    @PreAuthorize("@ss.hasPermi('sztb:coi:query')")
    @GetMapping("/{surveyId}")
    public R<EvalCoiSurveyVo> getInfo(@Parameter(description = "问卷ID") @PathVariable Long surveyId)
    {
        EvalCoiSurvey survey = evalCoiSurveyService.selectSurveyById(surveyId);
        if (survey == null)
        {
            return R.fail("COI 问卷不存在");
        }
        EvalCoiSurveyVo vo = evalCoiSurveyConvert.toVo(survey);
        evalCoiSurveyService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 按评审任务查询 COI 问卷（含命中明细）
     *
     * @param assignId 评审任务ID
     * @return 问卷
     */
    @Operation(summary = "按评审任务查询 COI 问卷", description = "专家端进入评分前用它判断问卷是否已提交，"
            + "并带 expertName / batchName / majorName 展示名称")
    @PreAuthorize("@ss.hasPermi('sztb:coi:query')")
    @GetMapping("/byAssign/{assignId}")
    public R<EvalCoiSurveyVo> getByAssign(@Parameter(description = "评审任务ID") @PathVariable Long assignId)
    {
        EvalCoiSurvey survey = evalCoiSurveyService.selectSurveyByAssignId(assignId);
        if (survey == null)
        {
            return R.fail("该评审任务尚未申报 COI 问卷");
        }
        EvalCoiSurveyVo vo = evalCoiSurveyConvert.toVo(survey);
        evalCoiSurveyService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 查询专家名下待申报 COI 的评审任务
     *
     * @param expertId 专家ID（专家端留空即查本人，教务处可显式指定）
     * @return 待申报任务列表
     */
    @Operation(summary = "查询待申报 COI 的评审任务", description = "只列问卷缺失或未提交的任务，带批次名/专业名；"
            + "专家端留空 expertId 即查本人（本人名下已提交的任务不再出现），教务处可显式指定专家")
    @PreAuthorize("@ss.hasPermi('sztb:coi:query')")
    @GetMapping("/pending")
    public R<List<EvalCoiPendingVo>> pending(
            @Parameter(description = "专家ID；留空表示当前登录账号绑定的专家") @RequestParam(required = false) Long expertId)
    {
        return R.ok(evalCoiSurveyService.selectPendingList(expertId));
    }

    /**
     * 批量申报并提交 COI 问卷
     *
     * @param bo 批量入参
     * @return 逐条处理结果
     */
    @Operation(summary = "批量申报并提交 COI 问卷", description = "一次提交完成多个评审任务的 COI 申报，免去逐专业重复填写；"
            + "仍是一个任务一份问卷、各自提交后锁定并写审计，证据链不合并；"
            + "四项按任务分别给值（合作企业/师生关系/横向课题都指向具体被评专业，不能跨专业套用）；"
            + "已提交过的任务返回 skipped 而不报错")
    @PreAuthorize("@ss.hasPermi('sztb:coi:add')")
    @Log(title = "COI 问卷", businessType = BusinessType.INSERT)
    @PostMapping("/batch")
    public R<List<EvalCoiBatchResultVo>> batch(@RequestBody @Validated EvalCoiSurveyBatchBo bo)
    {
        List<EvalCoiSurvey> surveys = new ArrayList<>();
        for (EvalCoiSurveyBo item : bo.getItems())
        {
            surveys.add(evalCoiSurveyConvert.toEntity(item));
        }
        List<EvalCoiBatchResultVo> results = evalCoiSurveyService.batchDeclare(surveys);
        return R.ok(results, StringUtils.format("批量申报完成：{} 条", results.size()));
    }

    /**
     * 新增 COI 问卷
     *
     * @param bo 问卷
     * @return 操作结果
     */
    @Operation(summary = "新增 COI 问卷", description = "四项必须明确选择是或否；专家/专业/批次从分配单带出；任一为「是」自动生成命中明细")
    @PreAuthorize("@ss.hasPermi('sztb:coi:add')")
    @Log(title = "COI 问卷", businessType = BusinessType.INSERT)
    @PostMapping
    public R<EvalCoiSurveyVo> add(@RequestBody @Validated(ValidateGroups.Create.class) EvalCoiSurveyBo bo)
    {
        EvalCoiSurvey e = evalCoiSurveyConvert.toEntity(bo);
        evalCoiSurveyService.insertSurvey(e);
        EvalCoiSurveyVo vo = evalCoiSurveyConvert.toVo(evalCoiSurveyService.selectSurveyById(e.getSurveyId()));
        evalCoiSurveyService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "新增成功");
    }

    /**
     * 修改 COI 问卷（仅未提交时允许）
     *
     * @param bo 问卷
     * @return 操作结果
     */
    @Operation(summary = "修改 COI 问卷", description = "仅未提交时可改；只需传 surveyId + 四项答案（未传的按原值补齐），"
            + "会整体重建命中明细")
    @PreAuthorize("@ss.hasPermi('sztb:coi:edit')")
    @Log(title = "COI 问卷", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<EvalCoiSurveyVo> edit(@RequestBody @Validated(ValidateGroups.Update.class) EvalCoiSurveyBo bo)
    {
        EvalCoiSurvey e = evalCoiSurveyConvert.toEntity(bo);
        evalCoiSurveyService.updateSurvey(e);
        EvalCoiSurveyVo vo = evalCoiSurveyConvert.toVo(evalCoiSurveyService.selectSurveyById(bo.getSurveyId()));
        evalCoiSurveyService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "修改成功");
    }

    /**
     * 提交 COI 问卷
     *
     * @param surveyId 问卷ID
     * @return 操作结果
     */
    @Operation(summary = "提交 COI 问卷", description = "提交后问卷锁定不可再改，并据是否命中联动分配单的 COI 状态")
    @PreAuthorize("@ss.hasPermi('sztb:coi:submit')")
    @Log(title = "COI 问卷", businessType = BusinessType.UPDATE)
    @PostMapping("/{surveyId}/submit")
    public R<Void> submit(@Parameter(description = "问卷ID") @PathVariable Long surveyId)
    {
        evalCoiSurveyService.submitSurvey(surveyId);
        return R.ok(null, "提交成功");
    }

    /**
     * 删除 COI 问卷（级联删除命中明细）
     *
     * @param surveyId 问卷ID
     * @return 操作结果
     */
    @Operation(summary = "删除 COI 问卷", description = "级联删除命中明细；已提交的问卷属于评审留痕，不允许删除")
    @PreAuthorize("@ss.hasPermi('sztb:coi:remove')")
    @Log(title = "COI 问卷", businessType = BusinessType.DELETE)
    @DeleteMapping("/{surveyId}")
    public R<Void> remove(@Parameter(description = "问卷ID") @PathVariable Long surveyId)
    {
        evalCoiSurveyService.deleteSurveyById(surveyId);
        return R.ok(null, "删除成功");
    }
}