package com.ruoyi.sztb.org.controller;

import com.github.pagehelper.PageHelper;
import com.ruoyi.common.core.page.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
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
import com.ruoyi.sztb.org.domain.create.DimAnchorScaleCreate;
import com.ruoyi.sztb.org.domain.query.DimAnchorScaleQuery;
import com.ruoyi.sztb.org.domain.update.DimAnchorScaleUpdate;
import com.ruoyi.sztb.org.domain.vo.DimAnchorScaleVo;
import com.ruoyi.sztb.org.service.IDimAnchorScaleService;

/**
 * 锚点评级量表（模块 01，T01-7、BR-DICT-05）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update（仅 scaleId+status）；出参统一 Vo。
 * 版本化数据内容不可修改，故不提供删除接口。
 *
 * @author ocy
 */
@Tag(name = "锚点评级量表", description = "五维×五档版本化量表：条目内容不可修改（历史评分引旧版本），仅可停用")
@RestController
@RequestMapping("/sztb/org/anchorScale")
public class DimAnchorScaleController extends BaseController {

    @Autowired
    private IDimAnchorScaleService iDimAnchorScaleService;

    // 角色：教务处/学院管理员/校领导/**评审专家** —— sztb:anchorScale:list；超管直通（专业负责人无模块 01 权限）
    // 行级：无收窄 —— 量表为全校共享字典，list 只按传入的版本/维度/档位/状态过滤（不按身份收窄）
    // 评审专家（2026-09-29 补）：专家评分要标注所用量表版本号（BR-DICT-05），版本号只有本接口出
    //     （fill 侧 /abilitySelf/options/anchorScale 返回的 AnchorScaleOptionVo 不含 scaleVersion），
    //     缺它则 EvalScoreServiceImpl#validateDims 硬校验不过、评分提交不了。
    //     本接口是全校共享字典、无行级收窄，故只补权限串即可，不需要配守卫。
    @Operation(summary = "查询量表条目列表", description = "按版本/维度/档位/状态精确查询，按版本倒序、维度与档位升序返回" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:anchorScale:list')")
    @GetMapping("/list")
    public TableDataInfo<DimAnchorScaleVo> list(@Validated DimAnchorScaleQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iDimAnchorScaleService.pageQuery(query);
    }

    // 角色：教务处/学院管理员 —— sztb:anchorScale:query；超管直通（校领导/专业负责人都没有）
    // 行级：无收窄 —— 按 scaleId 主键直查，全校共享；不存在返回业务错误
    @Operation(summary = "查询量表条目详情", description = "按量表条目ID查询" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:anchorScale:query')")
    @GetMapping("/{scaleId}")
    public R<DimAnchorScaleVo> detail(@Parameter(description = "量表条目ID") @PathVariable Long scaleId){
        return iDimAnchorScaleService.detail(scaleId);
    }

    // 角色：教务处/学院管理员 —— sztb:anchorScale:add；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；写操作只做维度字典校验与「版本+维度+档位」三元组唯一校验（版本化新增，不改旧行）
    @Operation(summary = "新增量表条目", description = "版本+维度+档位三元组唯一；新增档位应使用新版本号（T01-7，不改旧行）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:anchorScale:add')")
    @Log(title = "锚点评级量表", businessType = BusinessType.INSERT)
    @PostMapping
    public R<?> create(@RequestBody @Validated DimAnchorScaleCreate create){
        return iDimAnchorScaleService.create(create);
    }

    // 角色：教务处/学院管理员 —— sztb:anchorScale:edit；超管直通（校领导/专业负责人都没有）
    // 行级：无行级收窄；仅校验该量表条目存在，且只允许改 status（版本化内容字段一律不动）
    @Operation(summary = "停用/启用量表条目", description = "条目内容不可修改（T01-7），仅可变更 status（0正常 1停用）" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:anchorScale:edit')")
    @Log(title = "锚点评级量表", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<?> update(@RequestBody @Validated DimAnchorScaleUpdate update){
        return iDimAnchorScaleService.updateAnchorScale(update);
    }
}
