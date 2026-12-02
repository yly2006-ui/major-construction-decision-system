package com.ruoyi.sztb.expert.controller;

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
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import com.ruoyi.sztb.common.validation.ValidateGroups;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.PageResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertQueryDto;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertBo;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertVo;
import com.ruoyi.sztb.expert.convert.EvalExpertConvert;
import com.ruoyi.sztb.expert.service.IEvalExpertService;

/**
 * 专家档案（模块 05）
 *
 * @author yly
 */
@Tag(name = "专家档案", description = "专家库主数据：增删改查（删除为逻辑删除，已参与评审的拒绝）")
@RestController
@RequestMapping("/sztb/expert")
public class EvalExpertController extends BaseController
{
    @Autowired
    private EvalExpertConvert evalExpertConvert;

    @Autowired
    private IEvalExpertService evalExpertService;

    /**
     * 查询专家档案列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询专家档案列表", description = "按编码/姓名/单位模糊、专家类型/状态/来源精确查询，只返回未删除的；"
            + "响应带 COI 关系数 / 挂靠企业 / COI 状态（该专家名下分配单的最坏值，hit有冲突 / cleared无冲突 / null无分配单）")
    @PreAuthorize("@ss.hasPermi('sztb:expert:list')")
    @GetMapping("/list")
    public R<PageResult<EvalExpertVo>> list(EvalExpertQueryDto query)
    {
        EvalExpert condition = evalExpertConvert.toQueryEntity(query);
        startPage();
        List<EvalExpert> list = evalExpertService.selectExpertList(condition);
        List<EvalExpertVo> rows = evalExpertConvert.toVoList(list);
        evalExpertService.fillExpertListExtras(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询专家档案详情
     *
     * @param expertId 专家ID
     * @return 专家档案
     */
    @Operation(summary = "查询专家档案详情", description = "按专家ID查询，已删除的返回业务错误；响应带 COI 关系数 / 挂靠企业 / COI 状态")
    @PreAuthorize("@ss.hasPermi('sztb:expert:query')")
    @GetMapping("/{expertId}")
    public R<EvalExpertVo> getInfo(@Parameter(description = "专家ID") @PathVariable Long expertId)
    {
        EvalExpert expert = evalExpertService.selectExpertById(expertId);
        if (expert == null)
        {
            return R.fail("专家不存在或已删除");
        }
        EvalExpertVo vo = evalExpertConvert.toVo(expert);
        evalExpertService.fillExpertListExtras(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 新增专家档案（编码留空自动生成）
     *
     * @param bo 专家档案
     * @return 操作结果
     */
    @Operation(summary = "新增专家档案", description = "expertCode 留空时按 EXP-XXX 自动生成；专家类型必填且须在字典内")
    @PreAuthorize("@ss.hasPermi('sztb:expert:add')")
    @Log(title = "专家档案", businessType = BusinessType.INSERT)
    @PostMapping
    public R<EvalExpertVo> add(@RequestBody @Validated(ValidateGroups.Create.class) EvalExpertBo bo)
    {
        EvalExpert e = evalExpertConvert.toEntity(bo);
        evalExpertService.insertExpert(e);
        return R.ok(evalExpertConvert.toVo(evalExpertService.selectExpertById(e.getExpertId())), "新增成功");
    }

    /**
     * 修改专家档案（编码不可改）
     *
     * @param bo 专家档案
     * @return 操作结果
     */
    @Operation(summary = "修改专家档案", description = "专家编码不可修改（对外标识且被下游单据引用）；删除标志不可通过本接口改动")
    @PreAuthorize("@ss.hasPermi('sztb:expert:edit')")
    @Log(title = "专家档案", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<EvalExpertVo> edit(@RequestBody @Validated(ValidateGroups.Update.class) EvalExpertBo bo)
    {
        EvalExpert e = evalExpertConvert.toEntity(bo);
        evalExpertService.updateExpert(e);
        return R.ok(evalExpertConvert.toVo(evalExpertService.selectExpertById(bo.getExpertId())), "修改成功");
    }

    /**
     * 删除专家档案（逻辑删除；已参与评审的拒绝）
     *
     * @param expertId 专家ID
     * @return 操作结果
     */
    @Operation(summary = "删除专家档案", description = "逻辑删除（del_flag=2）；已参与评审或有企业关系的专家拒绝删除，需改为停用")
    @PreAuthorize("@ss.hasPermi('sztb:expert:remove')")
    @Log(title = "专家档案", businessType = BusinessType.DELETE)
    @DeleteMapping("/{expertId}")
    public R<Void> remove(@Parameter(description = "专家ID") @PathVariable Long expertId)
    {
        evalExpertService.deleteExpertById(expertId);
        return R.ok(null, "删除成功");
    }
}