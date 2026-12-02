package com.ruoyi.sztb.batch.controller;

import com.github.pagehelper.PageHelper;
import com.ruoyi.common.core.page.PageQuery;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.batch.domain.create.EvalBatchMajorCreate;
import com.ruoyi.sztb.batch.domain.query.EvalBatchMajorQuery;
import com.ruoyi.sztb.batch.domain.update.EvalBatchMajorUpdate;
import com.ruoyi.sztb.batch.domain.update.EvalBatchPrevCategoryUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchMajorVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchScopeGenerateVo;
import com.ruoyi.sztb.batch.service.IEvalBatchMajorService;

/**
 * 批次参评专业范围（模块 02，T02-5）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 范围只能在批次筹备期调整；批量生成走 scope/generate，结论结转回填走 prevCategory。
 * 不提供删除接口：表无 del_flag，排除某专业用 in_scope_flag=0。
 *
 * @author ocy
 */
@Tag(name = "批次参评专业范围", description = "本批次哪些专业参评：填报进度分母与台账过滤基数，只能在筹备期调整")
@RestController
@RequestMapping("/sztb/batch/batchMajor")
public class EvalBatchMajorController extends BaseController {

    @Autowired
    private IEvalBatchMajorService iEvalBatchMajorService;

    // 角色：教务处/学院管理员/校领导 —— sztb:batchMajor:list；超管直通（专业负责人无模块 02 权限）
    // 行级：无收窄 —— collegeId 是前端显式传入的筛选条件，未按登录用户所属学院自动收窄
    @Operation(summary = "查询参评专业范围列表", description = "批次/学年/专业/学院/是否纳入/五类结论精确查询；按学院与专业升序" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batchMajor:list')")
    @GetMapping("/list")
    public TableDataInfo<EvalBatchMajorVo> list(@Validated EvalBatchMajorQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iEvalBatchMajorService.pageQuery(query);
    }

    // 角色：仅教务处 —— sztb:batchMajor:query；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按主键直查，不校验该行学院是否属于登录用户
    @Operation(summary = "查询范围行详情", description = "按主键查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batchMajor:query')")
    @GetMapping("/{id}")
    public R<EvalBatchMajorVo> detail(@Parameter(description = "范围行主键") @PathVariable Long id){
        return iEvalBatchMajorService.detail(id);
    }

    // 角色：仅教务处 —— sztb:batchMajor:add；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— college_id 由专业档案带出，不按登录用户所属学院限制可新增范围
    @Operation(summary = "新增范围行", description = "批次须处于筹备期；学年与学院由服务端从批次与专业档案冗余带出；(批次,专业) 唯一" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batchMajor:add')")
    @Log(title = "批次参评专业范围", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated EvalBatchMajorCreate create){
        return iEvalBatchMajorService.create(create);
    }

    // 角色：仅教务处 —— sztb:batchMajor:edit；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按主键取行后校验批次阶段（prepare），不按登录用户所属学院收窄
    @Operation(summary = "修改范围行", description = "批次须处于筹备期；批次与专业不可改；排除某专业用 inScopeFlag=0，不用删除" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batchMajor:edit')")
    @Log(title = "批次参评专业范围", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated EvalBatchMajorUpdate update){
        return iEvalBatchMajorService.updateBatchMajor(update);
    }

    // 角色：仅教务处 —— sztb:batchMajor:add；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 全量扫 org_major（未删除且参评标记=1）生成，未按学院过滤
    @Operation(summary = "按专业档案生成参评范围", description = "取 org_major 中未删除且参评标记为1的专业批量落范围行；已存在的跳过，可重复执行（幂等）；仅筹备期可生成" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batchMajor:add')")
    @Log(title = "批次参评专业范围", businessType = BusinessType.INSERT)
    @PostMapping("/scope/generate/{batchId}")
    public R<EvalBatchScopeGenerateVo> generateScope(@Parameter(description = "批次ID") @PathVariable Long batchId){
        return iEvalBatchMajorService.generateScope(batchId);
    }

    // 角色：仅教务处 —— sztb:batchMajor:edit；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按 (批次,专业) 逐条定位，不按登录用户所属学院收窄
    @Operation(summary = "回填上学年五类结论", description = "滞回带输入（BR-VERDICT-03），1.0 仅预留不消费；按 (批次,专业) 逐条定位，有一条对不上即整笔回滚" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batchMajor:edit')")
    @Log(title = "批次参评专业范围", businessType = BusinessType.UPDATE)
    @PutMapping("/prevCategory")
    public R<?> updatePrevCategory(@RequestBody @Validated EvalBatchPrevCategoryUpdate update){
        return iEvalBatchMajorService.updatePrevCategory(update);
    }
}
