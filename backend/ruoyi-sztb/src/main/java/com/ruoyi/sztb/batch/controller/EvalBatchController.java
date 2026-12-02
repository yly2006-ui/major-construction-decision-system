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
import com.ruoyi.sztb.batch.domain.create.EvalBatchCreate;
import com.ruoyi.sztb.batch.domain.create.EvalBatchStageApplyCreate;
import com.ruoyi.sztb.batch.domain.query.EvalBatchQuery;
import com.ruoyi.sztb.batch.domain.query.EvalBatchStageLogQuery;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageApplyAudit;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageApplyBatchAudit;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageChange;
import com.ruoyi.sztb.batch.domain.update.EvalBatchUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageApplyVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageLogVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchVo;
import com.ruoyi.sztb.batch.service.IEvalBatchService;

/**
 * 评审批次与阶段状态机（模块 02，T02-2、T02-3、T02-4）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 阶段迁移是独立动作（stage），不走修改接口；迁移留痕作为子资源只读（stage/log/list）。
 * 不提供删除接口：20 张下游表挂 batch_id，批次只能推进到归档。
 *
 * @author ocy
 */
@Tag(name = "评审批次", description = "批次七阶段状态机：只能顺推不能跳级，逆向需二级审批并留痕（BR-ACAD-04）")
@RestController
@RequestMapping("/sztb/batch/batch")
public class EvalBatchController extends BaseController {

    @Autowired
    private IEvalBatchService iEvalBatchService;

    // 角色：教务处/学院管理员/校领导 —— sztb:batch:list；超管直通（专业负责人无模块 02 权限）
    // 行级：无收窄 —— 批次是全局对象，表内无学院/部门字段
    @Operation(summary = "查询批次列表", description = "批次号/规范名模糊，学年/类型/阶段精确查询；按学年与批次倒序" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batch:list')")
    @GetMapping("/list")
    public TableDataInfo<EvalBatchVo> list(@Validated EvalBatchQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iEvalBatchService.pageQuery(query);
    }

    // 角色：仅教务处 —— sztb:batch:query；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按 batchId 直查，批次表无学院/部门字段
    @Operation(summary = "查询批次详情", description = "按批次ID查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batch:query')")
    @GetMapping("/{batchId}")
    public R<EvalBatchVo> detail(@Parameter(description = "批次ID") @PathVariable Long batchId){
        return iEvalBatchService.detail(batchId);
    }

    // 角色：仅教务处 —— sztb:batch:add；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 批次是全局对象，新增不按学院切分
    @Operation(summary = "新增批次", description = "批次号唯一、学年须已存在；出生即 prepare 阶段，stage 不接受传入；同学年同类型已有进行中批次则拒绝（BR-ACAD-03）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batch:add')")
    @Log(title = "评审批次", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated EvalBatchCreate create){
        return iEvalBatchService.create(create);
    }

    // 角色：仅教务处 —— sztb:batch:edit；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按 batchId 直查，批次是全局对象，不按学院切分
    @Operation(summary = "修改批次", description = "仅基础信息与时间点；阶段不通过本接口改动，走 stage 接口" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batch:edit')")
    @Log(title = "评审批次", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated EvalBatchUpdate update){
        return iEvalBatchService.updateBatch(update);
    }

    // 角色：仅教务处 —— sztb:batch:stage；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按 batchId 定位单个批次，阶段序位/审批人/理由属业务规则校验，非行级收窄
    @Operation(summary = "批次阶段迁移", description = "只承接顺向：服务端比对阶段序位，只能逐级推进不能跳级；逆向迁移改走 /stage/apply 提交审批申请（BR-ACAD-04）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batch:stage')")
    @Log(title = "评审批次", businessType = BusinessType.UPDATE)
    @PostMapping("/stage/{batchId}")
    public R<?> changeStage(@Parameter(description = "批次ID") @PathVariable Long batchId,
            @RequestBody @Validated EvalBatchStageChange change){
        return iEvalBatchService.changeStage(batchId, change);
    }

    // 角色：仅教务处 —— sztb:batch:stage；超管直通。审批流制的「发起」侧：生成 pending 申请单，阶段暂不改变。
    // 行级：无收窄 —— 按 batchId 定位批次，申请单本身记录了申请人/审批人，由 audit 端做行级收窄
    @Operation(summary = "提交逆向迁移申请", description = "逆向迁移不再即时生效：提交后生成待审批申请单，审批人通过后才真正迁移。二级审批人缺失/不存在/停用、理由缺失均拒绝（BR-ACAD-04）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batch:stage')")
    @Log(title = "评审批次", businessType = BusinessType.UPDATE)
    @PostMapping("/stage/apply/{batchId}")
    public R<?> applyStageReverse(@Parameter(description = "批次ID") @PathVariable Long batchId,
            @RequestBody @Validated EvalBatchStageApplyCreate create){
        return iEvalBatchService.applyStageReverse(batchId, create);
    }

    // 角色：教务处或校领导 —— sztb:batch:stage 或 sztb:batch:stage:audit；超管直通。
    // ★ 2026-11-01：审批侧单独拆出 sztb:batch:stage:audit。原先进退共用 sztb:batch:stage，
    //   而该权限只有教务处有，导致「二级审批人 = 校领导」时校领导既看不到待办、审了也会 403
    //   —— 审批流形同虚设。拆开后校领导只拿审批侧按钮权限，不能自己发起/顺推阶段。
    // 行级：approve_user_id == 当前登录用户（在 service 内收窄），故有权限也只能审指派给自己的单子。
    @Operation(summary = "审批逆向迁移申请", description = "仅指定二级审批人可审批且仅 pending 态可审；通过则真正执行迁移，驳回则阶段不变并记理由（BR-ACAD-04）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasAnyPermi('sztb:batch:stage,sztb:batch:stage:audit')")
    @Log(title = "评审批次", businessType = BusinessType.UPDATE)
    @PostMapping("/stage/apply/{applyId}/audit")
    public R<?> auditStageApply(@Parameter(description = "申请单ID") @PathVariable Long applyId,
            @RequestBody @Validated EvalBatchStageApplyAudit audit){
        return iEvalBatchService.auditStageApply(applyId, audit);
    }

    // 角色：教务处或校领导 —— sztb:batch:stage / sztb:batch:stage:audit；超管直通。审批流制的「批量审批」侧。
    // 行级：逐单在 auditStageApply 内收窄（approve_user_id == 当前登录用户）；逐单独立事务，允许部分成功
    @Operation(summary = "批量审批逆向迁移申请", description = "明细列表逐单审批（单批最多 50 条），每单独立事务、允许部分成功；返回逐单结果明细。校验与单条审批完全一致：仅指定审批人可审、pending 幂等、申请人不能自审" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasAnyPermi('sztb:batch:stage,sztb:batch:stage:audit')")
    @Log(title = "评审批次", businessType = BusinessType.UPDATE)
    @PostMapping("/stage/apply/auditBatch")
    public R<?> auditStageApplyBatch(@RequestBody @Validated EvalBatchStageApplyBatchAudit batchAudit){
        return iEvalBatchService.auditStageApplyBatch(batchAudit);
    }

    // 角色：教务处或校领导 —— sztb:batch:stage / sztb:batch:stage:audit；超管直通。审批流制的「待办」侧：只出当前登录用户的 pending 申请单。
    // 行级：approve_user_id == 当前登录用户（在 service 内收窄）
    @Operation(summary = "我的待审批申请", description = "返回当前登录用户作为二级审批人的待审批逆向迁移申请单（status=pending）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasAnyPermi('sztb:batch:stage,sztb:batch:stage:audit')")
    @GetMapping("/stage/apply/todo")
    public TableDataInfo<EvalBatchStageApplyVo> stageApplyTodo(){
        return iEvalBatchService.stageApplyTodo();
    }

    // 角色：仅教务处 —— sztb:batch:query；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按 batchId 过滤留痕，留痕表无学院/部门字段，不按登录用户切分
    @Operation(summary = "查询阶段迁移留痕", description = "按批次ID精确查询，可按原阶段/新阶段/是否顺向过滤；按操作时间倒序。传 forwardFlag=0 可筛出全部逆向迁移记录" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:batch:query')")
    @GetMapping("/stage/log/list")
    public TableDataInfo<EvalBatchStageLogVo> stageLogList(@Validated EvalBatchStageLogQuery query ,
            @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iEvalBatchService.stageLogPage(query);
    }
}
