package com.ruoyi.sztb.org.controller;

import com.github.pagehelper.PageHelper;
import com.ruoyi.common.core.page.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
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
import com.ruoyi.sztb.org.domain.create.DimCapabilityPointCreate;
import com.ruoyi.sztb.org.domain.query.DimCapabilityPointQuery;
import com.ruoyi.sztb.org.domain.update.DimCapabilityPointUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCapabilityPointVo;
import com.ruoyi.sztb.org.service.IDimCapabilityPointService;

/**
 * 能力点主数据（模块 01，T01-6）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "能力点主数据", description = "三维映射中间级：增删改查（1.0 专业自主填写；专业+能力名联合唯一）")
@RestController
@RequestMapping("/sztb/org/capPoint")
public class DimCapabilityPointController extends BaseController {

    @Autowired
    private IDimCapabilityPointService iDimCapabilityPointService;

    // 角色：教务处/学院管理员/校领导 —— sztb:capPoint:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无收窄 —— 能力点主数据全校共享，list 只按传入的名称/专业/类型/状态过滤（固定 del_flag=0）
    @Operation(summary = "查询能力点列表", description = "按名称模糊、专业/类型/状态精确查询，只返回未删除的" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:capPoint:list')")
    @GetMapping("/list")
    public TableDataInfo<DimCapabilityPointVo> list(@Validated DimCapabilityPointQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimCapabilityPointService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:capPoint:query；超管直通（校领导/专业负责人都没有）
    // 行级：无收窄 —— 按 capId 直查未删除行（del_flag=0），已删除的一律视为不存在
    @Operation(summary = "查询能力点详情", description = "按能力点ID查询，已删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:capPoint:query')")
    @GetMapping("/{capId}")
    public R<DimCapabilityPointVo> detail(@Parameter(description = "能力点ID") @PathVariable Long capId){
        return iDimCapabilityPointService.detail(capId);
    }

    // 角色：教务处/学院管理员 —— sztb:capPoint:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作校验归属专业存在（majorId=0 表示暂未归属）与「专业+能力名」唯一
    @Operation(summary = "新增能力点", description = "1.0 由专业负责人自主新增（sourceType 默认 manual）；专业+能力名联合唯一" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:capPoint:add')")
    @Log(title = "能力点主数据", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimCapabilityPointCreate create){
        return iDimCapabilityPointService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:capPoint:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；按 capId 取未删除行（del_flag=0），名称或专业变更时查重（uk_cap_major_name）
    @Operation(summary = "修改能力点", description = "名称或专业变更时查重；删除标志不可通过本接口改动" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:capPoint:edit')")
    @Log(title = "能力点主数据", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimCapabilityPointUpdate update){
        return iDimCapabilityPointService.updateCapPoint(update);
    }

    // 角色：教务处/学院管理员 —— sztb:capPoint:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；逻辑删除（del_flag=2）前校验该能力点未被三维映射引用（防孤儿）
    @Operation(summary = "删除能力点", description = "逻辑删除（del_flag=2）；被三维映射引用时拒绝删除" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:capPoint:remove')")
    @Log(title = "能力点主数据", businessType = BusinessType.DELETE)
    @DeleteMapping("/{capId}")
    public R<?> remove(@Parameter(description = "能力点ID") @PathVariable Long capId){
        return iDimCapabilityPointService.deleteCapPoint(capId);
    }
}
