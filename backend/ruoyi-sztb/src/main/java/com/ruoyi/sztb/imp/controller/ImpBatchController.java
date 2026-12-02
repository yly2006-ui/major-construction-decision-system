package com.ruoyi.sztb.imp.controller;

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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.imp.domain.create.ImpBatchCreate;
import com.ruoyi.sztb.imp.domain.query.ImpBatchQuery;
import com.ruoyi.sztb.imp.domain.update.ImpBatchReject;
import com.ruoyi.sztb.imp.domain.vo.ImpBatchVo;
import com.ruoyi.sztb.imp.service.IImpBatchService;

/**
 * 数据导入工作台（模块 03，T03-1、T03-2、BR-DQ-01、BR-DQ-02）
 *
 * 四步流程：上传 → 校验 → 差异确认 → 定格入库。
 * 「上传」与「校验」是同一个接口（服务端同步跑完），所以对外只有三个动作：
 * 上传解析、确认入库、驳回。
 *
 * 不提供删除接口：imp_batch 是证据链的一环、没有 del_flag 列，
 * 且已入库批次的行是模块 04 招生图/就业图的数据来源。要作废走 reject。
 *
 * 使用顺序（前端）：
 * 1. POST /sztb/file/upload（bizType=import_src）拿到 fileId；
 * 2. POST /sztb/imp/import 带上 fileId，拿到差异报告；
 * 3. GET /sztb/imp/errorRow/list?importId=N 看失败行明细；
 * 4. 认可 → POST /sztb/imp/import/confirm/{importId}；不认可 → POST /sztb/imp/import/reject/{importId}。
 *
 * @author ocy
 */
@Tag(name = "数据导入", description = "招生/就业 Excel 四步导入：上传解析 → 差异确认 → 定格入库；六类校验、失败行不出库、不覆盖既有数据（BR-DQ-02）")
@RestController
@RequestMapping("/sztb/imp/import")
public class ImpBatchController extends BaseController {

    @Autowired
    private IImpBatchService iImpBatchService;

    // 角色：教务处/校领导 —— sztb:imp:list；超管直通（学院管理员/专业负责人没有 imp 任何串）
    // 行级：有意不收窄 —— 导入批次是全局对象（imp_batch 无 college_id/major_id 列），入参只按学年/类型/状态筛
    @Operation(summary = "查询导入批次列表", description = "学年/评审批次/数据类型/状态/步骤/源文件精确，源文件名模糊；按导入批次倒序（最近上传的排最前）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:imp:list')")
    @GetMapping("/list")
    public TableDataInfo<ImpBatchVo> list(@Validated ImpBatchQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iImpBatchService.pageQuery(query);
    }

    // 角色：仅教务处 —— sztb:imp:query；超管直通（校领导只有 list，没有 query）
    // 行级：有意不收窄 —— 按 importId 直取，不校验任何归属（批次本就是全局对象）
    @Operation(summary = "查询导入批次详情", description = "按导入批次ID查询，含差异报告摘要 diffJson" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:imp:query')")
    @GetMapping("/{importId}")
    public R<ImpBatchVo> detail(@Parameter(description = "导入批次ID") @PathVariable Long importId){
        return iImpBatchService.detail(importId);
    }

    // 角色：仅教务处 —— sztb:imp:add；超管直通（学院管理员/专业负责人都没有）
    // 行级：有意不收窄 —— 导入是全局对象，业务校验只查学年/评审批次/源文件与重复冲突，不看上传人归属
    @Operation(summary = "上传并解析导入源文件", description = "四步流程第 1+2 步。源文件须先走 /sztb/file/upload（bizType=import_src）。服务端解析 Excel → 六类校验 → 通过行落 imp_row_data、失败行落 imp_error_row → 生成差异报告，批次状态置 diff_confirm。同键重复（批内或与已入库数据）整批拒绝，不覆盖既有数据（BR-DQ-02）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:imp:add')")
    @Log(title = "数据导入", businessType = BusinessType.INSERT)
    @PostMapping
    public R<ImpBatchVo> upload(@RequestBody @Validated ImpBatchCreate create){
        return iImpBatchService.upload(create);
    }

    // 角色：仅教务处 —— sztb:imp:confirm；超管直通（学院管理员/专业负责人都没有）
    // 行级：有意不收窄 —— 按 importId 推进状态，不校验批次归属；只校验当前状态必须是 diff_confirm
    @Operation(summary = "差异确认并定格入库", description = "四步流程第 3+4 步。差异报告只读，确认不改任何行数据，只把批次推进到 stored 并记下确认人与入库时间。只有 stored 的批次，其行才算「既有数据」，会被后续导入的重复检查拦住" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:imp:confirm')")
    @Log(title = "数据导入", businessType = BusinessType.UPDATE)
    @PostMapping("/confirm/{importId}")
    public R<?> confirm(@Parameter(description = "导入批次ID") @PathVariable Long importId){
        return iImpBatchService.confirm(importId);
    }

    // 角色：仅教务处 —— sztb:imp:reject；超管直通（学院管理员/专业负责人都没有）
    // 行级：有意不收窄 —— 按 importId 置驳回，不校验批次归属；已入库(stored)的批次不允许驳回（BR-SYS-04）
    @Operation(summary = "驳回导入批次", description = "差异报告出来后判定这批数据不可用。理由必填（落在审计日志里）。已入库的批次不可驳回 —— 它是招生图/就业图的数据来源，作废属数据重导，需二级审批（BR-SYS-04）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:imp:reject')")
    @Log(title = "数据导入", businessType = BusinessType.UPDATE)
    @PostMapping("/reject/{importId}")
    public R<?> reject(@Parameter(description = "导入批次ID") @PathVariable Long importId,
            @RequestBody @Validated ImpBatchReject reject){
        return iImpBatchService.reject(importId, reject);
    }
}
