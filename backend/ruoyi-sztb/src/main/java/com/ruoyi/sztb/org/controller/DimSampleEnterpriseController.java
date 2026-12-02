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
import com.ruoyi.sztb.org.domain.create.DimSampleEnterpriseCreate;
import com.ruoyi.sztb.org.domain.query.DimSampleEnterpriseQuery;
import com.ruoyi.sztb.org.domain.update.DimSampleEnterpriseUpdate;
import com.ruoyi.sztb.org.domain.vo.DimSampleEnterpriseVo;
import com.ruoyi.sztb.org.service.IDimSampleEnterpriseService;

/**
 * 样本企业库（模块 01，T01-5、BR-ENT-01）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "样本企业库", description = "全校共享企业库：增删改查（uscc 唯一；被 COI 比对等引用时拒绝删除）")
@RestController
@RequestMapping("/sztb/org/enterprise")
public class DimSampleEnterpriseController extends BaseController {

    @Autowired
    private IDimSampleEnterpriseService iDimSampleEnterpriseService;

    // 角色：教务处/学院管理员/校领导 —— sztb:enterprise:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无收窄 —— 样本企业库全校共享一份，任何角色查到的都是同一份
    @Operation(summary = "查询企业列表", description = "按编码/名称/信用代码模糊、属性/状态/来源精确查询，只返回未删除的" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:enterprise:list')")
    @GetMapping("/list")
    public TableDataInfo<DimSampleEnterpriseVo> list(@Validated DimSampleEnterpriseQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimSampleEnterpriseService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:enterprise:query；超管直通（校领导/专业负责人都没有）
    // 行级：无收窄 —— 按 entId 取单行，本表无 del_flag，物理行即有效行
    @Operation(summary = "查询企业详情", description = "按企业ID查询，已删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:enterprise:query')")
    @GetMapping("/{entId}")
    public R<DimSampleEnterpriseVo> detail(@Parameter(description = "企业ID") @PathVariable Long entId){
        return iDimSampleEnterpriseService.detail(entId);
    }

    // 角色：教务处/学院管理员 —— sztb:enterprise:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做关联完整性校验（行业必须存在）与 uscc 格式 / 全局唯一（uk_ent_uscc）
    @Operation(summary = "新增企业", description = "uscc 必填且全局唯一（BR-ENT-01）；编码留空自动生成 E-XXX" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:enterprise:add')")
    @Log(title = "样本企业库", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimSampleEnterpriseCreate create){
        return iDimSampleEnterpriseService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:enterprise:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做关联/字典/格式校验，并强制企业编码与 uscc 不可改（COI 比对基准）
    @Operation(summary = "修改企业", description = "企业编码与统一社会信用代码不可修改（COI 比对基准）；删除标志不可通过本接口改动" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:enterprise:edit')")
    @Log(title = "样本企业库", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimSampleEnterpriseUpdate update){
        return iDimSampleEnterpriseService.updateEnterprise(update);
    }

    // 角色：教务处/学院管理员 —— sztb:enterprise:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；删前做四级引用守卫（挂链 / 专家关系 / 岗位样本 / 产业证据），命中即拒绝；本表无 del_flag，实为物理删除
    @Operation(summary = "删除企业", description = "物理删除（表无 del_flag，审计留痕）；被挂链/专家关系/岗位样本/产业证据引用时拒绝" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:enterprise:remove')")
    @Log(title = "样本企业库", businessType = BusinessType.DELETE)
    @DeleteMapping("/{entId}")
    public R<?> remove(@Parameter(description = "企业ID") @PathVariable Long entId){
        return iDimSampleEnterpriseService.deleteEnterprise(entId);
    }
}
