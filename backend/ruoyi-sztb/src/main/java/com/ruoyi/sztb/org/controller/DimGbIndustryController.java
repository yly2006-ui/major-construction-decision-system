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
import com.ruoyi.sztb.org.domain.create.DimGbIndustryCreate;
import com.ruoyi.sztb.org.domain.query.DimGbIndustryQuery;
import com.ruoyi.sztb.org.domain.update.DimGbIndustryUpdate;
import com.ruoyi.sztb.org.domain.vo.DimGbIndustryVo;
import com.ruoyi.sztb.org.service.IDimGbIndustryService;

/**
 * 国标行业分类（模块 01，BR-DICT-04）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "国标行业分类", description = "GB/T 4754 门类/大类两级字典：增删改查（逻辑删除，三级引用守卫）")
@RestController
@RequestMapping("/sztb/org/gbIndustry")
public class DimGbIndustryController extends BaseController {

    @Autowired
    private IDimGbIndustryService iDimGbIndustryService;

    // 角色：教务处/学院管理员/校领导 —— sztb:gbIndustry:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无行级收窄 —— 国标行业字典全校共享一份（表无 dept_id/college_id 归属列，服务层未挂 @DataScope）
    @Operation(summary = "查询行业分类列表", description = "按代码/名称模糊、层级/父级/状态精确查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:gbIndustry:list')")
    @GetMapping("/list")
    public TableDataInfo<DimGbIndustryVo> list(@Validated DimGbIndustryQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimGbIndustryService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:gbIndustry:query；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄 —— 按 gbId 主键 + del_flag=0 取单行，任何角色读到的都是同一条
    @Operation(summary = "查询行业分类详情", description = "按行业分类ID查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:gbIndustry:query')")
    @GetMapping("/{gbId}")
    public R<DimGbIndustryVo> detail(@Parameter(description = "行业分类ID") @PathVariable Long gbId){
        return iDimGbIndustryService.detail(gbId);
    }

    // 角色：教务处/学院管理员 —— sztb:gbIndustry:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做字典命中（eval_gb_level）与父级存在性校验，另有编码全局唯一（uk_gb_code）
    @Operation(summary = "新增行业分类", description = "行业代码全局唯一；层级须在字典 eval_gb_level 内" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:gbIndustry:add')")
    @Log(title = "国标行业分类", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimGbIndustryCreate create){
        return iDimGbIndustryService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:gbIndustry:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做字典/父级校验，并强制行业代码不可改
    @Operation(summary = "修改行业分类", description = "行业代码不可修改，如需变更请新建行业分类" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:gbIndustry:edit')")
    @Log(title = "国标行业分类", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimGbIndustryUpdate update){
        return iDimGbIndustryService.updateGbIndustry(update);
    }

    // 角色：教务处/学院管理员 —— sztb:gbIndustry:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；删前做三级引用守卫（下级大类 / 产业链 / 样本企业），命中即拒绝
    @Operation(summary = "删除行业分类", description = "逻辑删除（del_flag=2）；有下级大类、被产业链或企业引用时拒绝删除" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:gbIndustry:remove')")
    @Log(title = "国标行业分类", businessType = BusinessType.DELETE)
    @DeleteMapping("/{gbId}")
    public R<?> remove(@Parameter(description = "行业分类ID") @PathVariable Long gbId){
        return iDimGbIndustryService.deleteGbIndustry(gbId);
    }
}
