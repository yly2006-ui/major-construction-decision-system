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
import com.ruoyi.sztb.org.domain.create.DimIndustryChainCreate;
import com.ruoyi.sztb.org.domain.query.DimIndustryChainQuery;
import com.ruoyi.sztb.org.domain.update.DimIndustryChainUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndustryChainVo;
import com.ruoyi.sztb.org.service.IDimIndustryChainService;

/**
 * 产业链库（模块 01，BR-CHAIN-01）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "产业链库", description = "产业链主数据：增删改查（链名+行业代码联合唯一；删除带环节/挂链/申请单守卫）")
@RestController
@RequestMapping("/sztb/org/chain")
public class DimIndustryChainController extends BaseController {

    @Autowired
    private IDimIndustryChainService iDimIndustryChainService;

    // 角色：教务处/学院管理员/校领导 —— sztb:chain:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无行级收窄 —— 产业链是全校公用主数据，表无 dept_id/college_id 归属列，服务层未挂 @DataScope
    @Operation(summary = "查询产业链列表", description = "按编码/链名模糊、行业/属性/状态/来源精确查询，只返回未删除的" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chain:list')")
    @GetMapping("/list")
    public TableDataInfo<DimIndustryChainVo> list(@Validated DimIndustryChainQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimIndustryChainService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:chain:query；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄 —— 按 chainId + del_flag=0 取单行，任何角色读到的都是同一条
    @Operation(summary = "查询产业链详情", description = "按产业链ID查询，已删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chain:query')")
    @GetMapping("/{chainId}")
    public R<DimIndustryChainVo> detail(@Parameter(description = "产业链ID") @PathVariable Long chainId){
        return iDimIndustryChainService.detail(chainId);
    }

    // 角色：教务处/学院管理员 —— sztb:chain:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；只做关联完整性校验（行业分类必须存在且未删除）与链编码 /「链名+行业代码」唯一
    @Operation(summary = "新增产业链", description = "链编码留空自动生成 IC-XXX；链名+行业代码联合唯一（BR-CHAIN-01）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chain:add')")
    @Log(title = "产业链库", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimIndustryChainCreate create){
        return iDimIndustryChainService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:chain:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做关联/字典校验，并强制链编码不可改（gbId 变更时重查联合唯一）
    @Operation(summary = "修改产业链", description = "链编码不可修改；删除标志不可通过本接口改动" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chain:edit')")
    @Log(title = "产业链库", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimIndustryChainUpdate update){
        return iDimIndustryChainService.updateChain(update);
    }

    // 角色：教务处/学院管理员 —— sztb:chain:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；删前做三级引用守卫（链下环节 / 企业挂链 / 申请单审批落地），命中即拒绝
    @Operation(summary = "删除产业链", description = "逻辑删除（del_flag=2，审计留痕）；链下有环节、被企业挂接或由申请单落地时拒绝；删除后链编码不可复用" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:chain:remove')")
    @Log(title = "产业链库", businessType = BusinessType.DELETE)
    @DeleteMapping("/{chainId}")
    public R<?> remove(@Parameter(description = "产业链ID") @PathVariable Long chainId){
        return iDimIndustryChainService.deleteChain(chainId);
    }
}
