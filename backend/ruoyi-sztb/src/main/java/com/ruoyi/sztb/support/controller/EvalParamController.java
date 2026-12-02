package com.ruoyi.sztb.support.controller;

import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.validation.annotation.Validated;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import com.ruoyi.sztb.support.domain.entity.EvalParamDef;
import com.ruoyi.sztb.support.domain.entity.EvalParamValue;
import com.ruoyi.sztb.support.domain.dto.EvalParamDefBo;
import com.ruoyi.sztb.support.domain.dto.EvalParamDefQueryDto;
import com.ruoyi.sztb.support.domain.dto.EvalParamValueQueryDto;
import com.ruoyi.sztb.support.domain.dto.ParamValueChangeBo;
import com.ruoyi.sztb.support.domain.vo.EvalParamDefVo;
import com.ruoyi.sztb.support.domain.vo.EvalParamValueVo;
import com.ruoyi.sztb.support.convert.EvalParamDefConvert;
import com.ruoyi.sztb.support.convert.EvalParamValueConvert;
import com.ruoyi.sztb.support.service.IEvalParamAdminService;

/**
 * 参数设置（参数三件套：定义 / 值 / 变更历史）
 *
 * <p>管理端接口：参数定义的增删改查 + 参数值的版本化变更与历史查询。
 * 业务侧读参数请直接用 {@code IEvalParamService}，不要走这里。
 *
 * <p>参数变更由超管自行修改、自行生效，不校验审批人；
 * {@code change_level} / {@code approve1UserId} / {@code approve2UserId} 三个字段
 * 当前不写入也不读取，将来启用二级审批时再补。
 *
 * @author yly
 */
@Tag(name = "参数设置", description = "参数三件套（定义/值/变更历史）：增删改查、版本化变更")
@RestController
@RequestMapping("/sztb/param")
public class EvalParamController extends BaseController
{
    /** 参数定义映射（eval_param_def） */
    @Autowired
    private EvalParamDefConvert evalParamDefConvert;

    /** 参数值映射（eval_param_value）：查询条件 → 实体、实体 → 响应 */
    @Autowired
    private EvalParamValueConvert evalParamValueConvert;

    @Autowired
    private IEvalParamAdminService evalParamAdminService;

    /**
     * 查询参数定义列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询参数定义列表", description = "按参数键/名称模糊、参数组/状态精确查询")
    @PreAuthorize("@ss.hasPermi('sztb:param:list')")
    @GetMapping("/def/list")
    public R<PageResult<EvalParamDefVo>> defList(EvalParamDefQueryDto query)
    {
        EvalParamDef condition = evalParamDefConvert.toQueryEntity(query);
        startPage();
        List<EvalParamDef> list = evalParamAdminService.selectDefList(condition);
        List<EvalParamDefVo> rows = evalParamDefConvert.toVoList(list);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询参数定义详情
     *
     * @param paramId 参数ID
     * @return 参数定义
     */
    @Operation(summary = "查询参数定义详情", description = "按参数ID查询单个参数定义")
    @PreAuthorize("@ss.hasPermi('sztb:param:query')")
    @GetMapping("/def/{paramId}")
    public R<EvalParamDefVo> defInfo(@Parameter(description = "参数ID") @PathVariable Long paramId)
    {
        EvalParamDef def = evalParamAdminService.selectDefById(paramId);
        if (def == null)
        {
            return R.fail("参数不存在");
        }
        return R.ok(evalParamDefConvert.toVo(def));
    }

    /**
     * 新增参数定义
     *
     * @param bo 参数定义
     * @return 新增后的参数定义
     */
    @Operation(summary = "新增参数定义", description = "参数键全局唯一；参数组与值类型必须在字典内")
    @PreAuthorize("@ss.hasPermi('sztb:param:add')")
    @Log(title = "参数设置", businessType = BusinessType.INSERT)
    @PostMapping("/def")
    public R<EvalParamDefVo> defAdd(@RequestBody @Validated(ValidateGroups.Create.class) EvalParamDefBo bo)
    {
        EvalParamDef def = evalParamDefConvert.toEntity(bo);
        evalParamAdminService.insertDef(def);
        return R.ok(evalParamDefConvert.toVo(evalParamAdminService.selectDefById(def.getParamId())), "新增成功");
    }

    /**
     * 修改参数定义（参数键不可改）
     *
     * @param bo 参数定义
     * @return 修改后的参数定义
     */
    @Operation(summary = "修改参数定义", description = "参数键不可修改（被参数值与变更历史引用），如需变更请停用后新建")
    @PreAuthorize("@ss.hasPermi('sztb:param:edit')")
    @Log(title = "参数设置", businessType = BusinessType.UPDATE)
    @PutMapping("/def")
    public R<EvalParamDefVo> defEdit(@RequestBody @Validated(ValidateGroups.Update.class) EvalParamDefBo bo)
    {
        EvalParamDef def = evalParamDefConvert.toEntity(bo);
        evalParamAdminService.updateDef(def);
        return R.ok(evalParamDefConvert.toVo(evalParamAdminService.selectDefById(def.getParamId())), "修改成功");
    }

    /**
     * 删除参数定义（有参数值或变更历史引用时拒绝）
     *
     * @param paramId 参数ID
     * @return 操作结果
     */
    @Operation(summary = "删除参数定义", description = "该参数下已有参数值或变更历史时拒绝删除，避免产生孤儿数据；如需停用请改状态")
    @PreAuthorize("@ss.hasPermi('sztb:param:remove')")
    @Log(title = "参数设置", businessType = BusinessType.DELETE)
    @DeleteMapping("/def/{paramId}")
    public R<Void> defRemove(@Parameter(description = "参数ID") @PathVariable Long paramId)
    {
        evalParamAdminService.deleteDefById(paramId);
        return R.ok(null, "删除成功");
    }

    /**
     * 查询参数值列表（含历史版本）
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询参数值列表", description = "含历史版本，按主键倒序；可用 isCurrent 只看当前生效的")
    @PreAuthorize("@ss.hasPermi('sztb:param:list')")
    @GetMapping("/value/list")
    public R<PageResult<EvalParamValueVo>> valueList(EvalParamValueQueryDto query)
    {
        EvalParamValue condition = evalParamValueConvert.toQueryEntity(query);
        startPage();
        List<EvalParamValue> list = evalParamAdminService.selectValueList(condition);
        List<EvalParamValueVo> rows = evalParamValueConvert.toVoList(list);
        // 批量补展示名称：两次查库覆盖整页，与行数无关
        evalParamAdminService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询某参数的版本历史
     *
     * @param paramKey 参数键
     * @param yearId 学年ID（可空）
     * @param batchId 批次ID（可空）
     * @return 版本列表
     */
    @Operation(summary = "查询参数版本历史", description = "按参数键 + 学年/批次作用域返回全部历史版本，最新在前")
    @PreAuthorize("@ss.hasPermi('sztb:param:list')")
    @GetMapping("/value/history")
    public R<List<EvalParamValueVo>> valueHistory(
            @Parameter(description = "参数键，如 weights.ruleScoreWeight") @RequestParam String paramKey,
            @Parameter(description = "学年ID，空表示全局") @RequestParam(required = false) Long yearId,
            @Parameter(description = "批次ID，空表示不绑定批次") @RequestParam(required = false) Long batchId)
    {
        List<EvalParamValue> list = evalParamAdminService.selectValueHistory(paramKey, yearId, batchId);
        List<EvalParamValueVo> rows = evalParamValueConvert.toVoList(list);
        // 批量补展示名称：两次查库覆盖整页，与行数无关
        evalParamAdminService.fillDisplayNames(rows);
        return R.ok(rows);
    }

    /**
     * 变更参数值（版本化；不做二级审批校验，审批人字段可空）
     *
     * @param bo 变更请求
     * @return 新版本
     */
    @Operation(summary = "变更参数值", description = "旧版本退役、新版本生效（不原地改值）；"
            + "不做二级审批校验，审批人字段可空，传了会原样落 eval_param_log")
    @PreAuthorize("@ss.hasPermi('sztb:param:change')")
    @Log(title = "参数设置", businessType = BusinessType.UPDATE)
    @PostMapping("/value/change")
    public R<EvalParamValueVo> valueChange(@RequestBody @Valid ParamValueChangeBo bo)
    {
        EvalParamValue value = evalParamAdminService.changeValue(bo);
        EvalParamValueVo vo = evalParamValueConvert.toVo(value);
        evalParamAdminService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }
}
