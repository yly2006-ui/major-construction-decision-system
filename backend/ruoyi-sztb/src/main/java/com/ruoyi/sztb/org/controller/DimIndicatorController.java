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
import com.ruoyi.sztb.org.domain.create.DimIndicatorCreate;
import com.ruoyi.sztb.org.domain.query.DimIndicatorQuery;
import com.ruoyi.sztb.org.domain.update.DimIndicatorUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndicatorVo;
import com.ruoyi.sztb.org.service.IDimIndicatorService;

/**
 * 指标字典（模块 01，BR-DICT-02）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 *
 * @author ocy
 */
@Tag(name = "指标字典", description = "全系统指标口径唯一登记处：增删改查（编码全局唯一；被导入数据引用时拒绝删除）")
@RestController
@RequestMapping("/sztb/org/indicator")
public class DimIndicatorController extends BaseController {

    @Autowired
    private IDimIndicatorService iDimIndicatorService;

    // 角色：教务处/学院管理员/校领导 —— sztb:indicator:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无行级收窄 —— 指标口径全校唯一登记处，表无 dept_id/college_id 归属列，服务层未挂 @DataScope
    @Operation(summary = "查询指标列表", description = "按编码/名称模糊、方向/来源/状态精确查询，只返回未删除的" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:indicator:list')")
    @GetMapping("/list")
    public TableDataInfo<DimIndicatorVo> list(@Validated DimIndicatorQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimIndicatorService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:indicator:query；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄 —— 按 indicatorId + del_flag=0 取单行，任意角色读到的都是同一条
    @Operation(summary = "查询指标详情", description = "按指标ID查询，已删除的返回业务错误" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:indicator:query')")
    @GetMapping("/{indicatorId}")
    public R<DimIndicatorVo> detail(@Parameter(description = "指标ID") @PathVariable Long indicatorId){
        return iDimIndicatorService.detail(indicatorId);
    }

    // 角色：教务处/学院管理员 —— sztb:indicator:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做字典命中（方向/来源，以及推导出来的页面）与编码全局唯一（uk_indicator_code）
    // 归属页面 pageCode 不用前端传：服务端按指标编码前缀判定（enroll.* → P07 / employ.* → P08 …）
    @Operation(summary = "新增指标", description = "指标编码全局唯一；refParamKey 指向 eval_param_def.param_key（B 线参数表只读引用）。**pageCode 可留空**，留空时按指标编码前缀自动判定归属图（enroll. / employ. / industry. / post. / ability. / verdict. / review. / batch.）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:indicator:add')")
    @Log(title = "指标字典", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimIndicatorCreate create){
        return iDimIndicatorService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:indicator:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做字典命中校验，并强制指标编码不可改
    // pageCode 为只读字段的语义：不传或传空串一律保持不变（避免误传空串把已有归属写空、指标从图上消失）
    @Operation(summary = "修改指标", description = "指标编码不可修改（被导入数据与红线参数引用）；删除标志不可通过本接口改动；**pageCode 不传或传空串表示不修改**" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:indicator:edit')")
    @Log(title = "指标字典", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimIndicatorUpdate update){
        return iDimIndicatorService.updateIndicator(update);
    }

    // 角色：教务处/学院管理员 —— sztb:indicator:remove；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；删前查导入行数据引用（按指标编码），有引用即拒绝
    @Operation(summary = "删除指标", description = "逻辑删除（del_flag=2，审计留痕）；被导入行数据引用时拒绝删除；删除后指标编码不可复用" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:indicator:remove')")
    @Log(title = "指标字典", businessType = BusinessType.DELETE)
    @DeleteMapping("/{indicatorId}")
    public R<?> remove(@Parameter(description = "指标ID") @PathVariable Long indicatorId){
        return iDimIndicatorService.deleteIndicator(indicatorId);
    }
}
