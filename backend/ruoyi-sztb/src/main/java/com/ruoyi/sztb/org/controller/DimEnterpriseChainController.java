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
import com.ruoyi.sztb.org.domain.create.DimEnterpriseChainCreate;
import com.ruoyi.sztb.org.domain.query.DimEnterpriseChainQuery;
import com.ruoyi.sztb.org.domain.update.DimEnterpriseChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimEnterpriseChainVo;
import com.ruoyi.sztb.org.service.IDimEnterpriseChainService;

/**
 * 企业-产业链-环节关联（模块 01，BR-CHAIN-04）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "企业挂链", description = "企业×产业链×环节三元挂接：环节必须属于所选链（逻辑外键校验）")
@RestController
@RequestMapping("/sztb/org/entChain")
public class DimEnterpriseChainController extends BaseController {

    @Autowired
    private IDimEnterpriseChainService iDimEnterpriseChainService;

    // 角色：教务处/学院管理员/校领导 —— sztb:entChain:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无收窄 —— 挂链关系全校共享，list 只按传入的企业/产业链/环节过滤（固定 del_flag=0）
    @Operation(summary = "查询挂链关系列表", description = "按企业/产业链/环节精确查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:entChain:list')")
    @GetMapping("/list")
    public TableDataInfo<DimEnterpriseChainVo> list(@Validated DimEnterpriseChainQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimEnterpriseChainService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:entChain:query；超管直通（校领导/专业负责人都没有）
    // 行级：无收窄 —— 按关联ID 直查未删除行（del_flag=0），已删除的一律视为不存在
    @Operation(summary = "查询挂链关系详情", description = "按关联ID查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:entChain:query')")
    @GetMapping("/{id}")
    public R<DimEnterpriseChainVo> detail(@Parameter(description = "关联ID") @PathVariable Long id){
        return iDimEnterpriseChainService.detail(id);
    }

    // 角色：教务处/学院管理员 —— sztb:entChain:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作做关联完整性校验（企业/链必须存在、环节必须属于所选链，linkId=0 表示仅到链）与三元组唯一
    @Operation(summary = "新增挂链关系", description = "linkId=0 表示仅到链；三元组唯一；环节必须属于所选链" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:entChain:add')")
    @Log(title = "企业挂链", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimEnterpriseChainCreate create){
        return iDimEnterpriseChainService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:entChain:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；按关联ID 取未删除行（del_flag=0），三元组变更时查重并复核环节属于所选链
    @Operation(summary = "修改挂链关系", description = "三元组变更时查重；环节必须属于所选链" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:entChain:edit')")
    @Log(title = "企业挂链", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimEnterpriseChainUpdate update){
        return iDimEnterpriseChainService.updateEntChain(update);
    }

    // 角色：教务处/学院管理员 —— sztb:entChain:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；仅校验该挂链关系存在后置 del_flag=2（逻辑删除，审计留痕）
    @Operation(summary = "删除挂链关系", description = "逻辑删除（del_flag=2），审计留痕" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:entChain:remove')")
    @Log(title = "企业挂链", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<?> remove(@Parameter(description = "关联ID") @PathVariable Long id){
        return iDimEnterpriseChainService.deleteEntChain(id);
    }
}
