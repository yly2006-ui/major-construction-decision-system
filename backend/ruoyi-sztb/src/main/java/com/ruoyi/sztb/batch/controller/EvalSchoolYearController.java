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
import com.ruoyi.sztb.batch.domain.create.EvalSchoolYearCreate;
import com.ruoyi.sztb.batch.domain.query.EvalSchoolYearQuery;
import com.ruoyi.sztb.batch.domain.update.EvalSchoolYearUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearOptionVo;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearVo;
import com.ruoyi.sztb.batch.service.IEvalSchoolYearService;

import java.util.List;

/**
 * 学年主时钟（模块 02，T02-1、BR-ACAD-01）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 主时钟切换是独立动作（setCurrent），不走修改接口。
 * 不提供删除接口：学年档案永久保留（BR-ACAD-08）。
 *
 * @author ocy
 */
@Tag(name = "学年管理", description = "全局时间轴：学年主时钟 is_current 切换，档案永久保留不可删")
@RestController
@RequestMapping("/sztb/batch/schoolYear")
public class EvalSchoolYearController extends BaseController {

    @Autowired
    private IEvalSchoolYearService iEvalSchoolYearService;

    // 角色：教务处/学院管理员/校领导 —— sztb:schoolYear:list；超管直通（专业负责人无模块 02 权限）
    // 行级：无收窄 —— 学年是全局单例对象，不按学院切分
    @Operation(summary = "查询学年列表", description = "学年号/显示名模糊，状态/是否当前学年精确查询；当前学年排最前，其余按学年号倒序" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:schoolYear:list')")
    @GetMapping("/list")
    public TableDataInfo<EvalSchoolYearVo> list(@Validated EvalSchoolYearQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iEvalSchoolYearService.pageQuery(query);
    }

    // 角色：教务处/学院管理员/校领导 —— sztb:schoolYear:list；超管直通（专业负责人无模块 02 权限）
    // 行级：无收窄 —— 全量下发学年选项，学年不按学院切分
    @Operation(summary = "查询学年下拉列表", description = "不分页全量下发，只含学年ID与学年号，供切换器/筛选框使用；按学年号升序，由小到大" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:schoolYear:list')")
    @GetMapping("/option")
    public R<List<EvalSchoolYearOptionVo>> optionList(){
        return R.ok(iEvalSchoolYearService.optionList());
    }

    // 角色：仅教务处 —— sztb:schoolYear:query；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按 yearId 直查，学年表无学院/部门归属字段
    @Operation(summary = "查询学年详情", description = "按学年ID查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:schoolYear:query')")
    @GetMapping("/{yearId}")
    public R<EvalSchoolYearVo> detail(@Parameter(description = "学年ID") @PathVariable Long yearId){
        return iEvalSchoolYearService.detail(yearId);
    }

    // 角色：仅教务处 —— sztb:schoolYear:add；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 学年是全局单例对象，新增不按学院切分
    @Operation(summary = "新增学年", description = "学年号格式 YYYY-YYYY 且全局唯一（BR-ACAD-01）；新增的学年一律不是当前学年，需切换请调用 setCurrent" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:schoolYear:add')")
    @Log(title = "学年管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated EvalSchoolYearCreate create){
        return iEvalSchoolYearService.create(create);
    }

    // 角色：仅教务处 —— sztb:schoolYear:edit；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 按 yearId 直查，学年是全局单例对象，不按学院切分
    @Operation(summary = "修改学年", description = "学年号与是否当前学年不可改（前者是唯一键，后者走 setCurrent）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:schoolYear:edit')")
    @Log(title = "学年管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated EvalSchoolYearUpdate update){
        return iEvalSchoolYearService.updateSchoolYear(update);
    }

    // 角色：仅教务处 —— sztb:schoolYear:edit；超管直通（学院管理员只有 3 个页面，未授这 10 个按钮；校领导/专业负责人也没有）
    // 行级：无收窄 —— 全局主时钟，一次清零再置一，不按学院切分
    @Operation(summary = "切换当前学年", description = "全局主时钟：先把原当前学年清零再置一，同事务完成，保证全局唯一为1（BR-ACAD-01）；已归档学年不可设为当前" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:schoolYear:edit')")
    @Log(title = "学年管理", businessType = BusinessType.UPDATE)
    @PostMapping("/setCurrent/{yearId}")
    public R<?> setCurrent(@Parameter(description = "目标学年ID") @PathVariable Long yearId){
        return iEvalSchoolYearService.setCurrent(yearId);
    }
}
