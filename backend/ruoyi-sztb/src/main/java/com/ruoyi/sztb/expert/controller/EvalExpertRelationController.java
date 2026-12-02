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
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertRelationQueryDto;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertRelationBo;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertRelationVo;
import com.ruoyi.sztb.expert.convert.EvalExpertRelationConvert;
import com.ruoyi.sztb.expert.service.IEvalExpertRelationService;

/**
 * 专家企业关系（模块 05）
 *
 * 任职/兼职/持股/合作四类关系的登记与维护，数据供 COI 利益冲突自动比对使用。
 * 路径挂在 /sztb/expert 下，与专家档案同属模块 05。
 *
 * @author yly
 */
@Tag(name = "专家企业关系", description = "专家与企业的任职/兼职/持股/合作登记，COI 冲突比对的输入数据")
@RestController
@RequestMapping("/sztb/expert/relation")
public class EvalExpertRelationController extends BaseController
{
    @Autowired
    private EvalExpertRelationConvert evalExpertRelationConvert;

    @Autowired
    private IEvalExpertRelationService evalExpertRelationService;

    /**
     * 查询专家企业关系列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询专家企业关系列表", description = "按专家ID/企业ID/关系类型精确、企业名称文本模糊查询；"
            + "响应同时带 expertName 展示名称，前端无需再自行映射外键")
    @PreAuthorize("@ss.hasPermi('sztb:expertRelation:list')")
    @GetMapping("/list")
    public R<PageResult<EvalExpertRelationVo>> list(EvalExpertRelationQueryDto query)
    {
        EvalExpertRelation condition = evalExpertRelationConvert.toQueryEntity(query);
        startPage();
        List<EvalExpertRelation> list = evalExpertRelationService.selectRelationList(condition);
        List<EvalExpertRelationVo> rows = evalExpertRelationConvert.toVoList(list);
        // 批量补展示名称：一次查库覆盖整页，与行数无关
        evalExpertRelationService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询专家企业关系详情
     *
     * @param id 关系ID
     * @return 关系记录
     */
    @Operation(summary = "查询专家企业关系详情", description = "按关系ID查询，响应带 expertName 展示名称")
    @PreAuthorize("@ss.hasPermi('sztb:expertRelation:query')")
    @GetMapping("/{id}")
    public R<EvalExpertRelationVo> getInfo(@Parameter(description = "关系ID") @PathVariable Long id)
    {
        EvalExpertRelation relation = evalExpertRelationService.selectRelationById(id);
        if (relation == null)
        {
            return R.fail("专家企业关系不存在");
        }
        EvalExpertRelationVo vo = evalExpertRelationConvert.toVo(relation);
        evalExpertRelationService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 新增专家企业关系
     *
     * @param bo 关系记录
     * @return 操作结果
     */
    @Operation(summary = "新增专家企业关系", description = "entId=0 表示企业未入库，此时必须填 entNameText；entId>0 时该企业须存在于共享企业库；同一专家+企业+关系类型唯一")
    @PreAuthorize("@ss.hasPermi('sztb:expertRelation:add')")
    @Log(title = "专家企业关系", businessType = BusinessType.INSERT)
    @PostMapping
    public R<EvalExpertRelationVo> add(@RequestBody @Validated(ValidateGroups.Create.class) EvalExpertRelationBo bo)
    {
        EvalExpertRelation e = evalExpertRelationConvert.toEntity(bo);
        evalExpertRelationService.insertRelation(e);
        EvalExpertRelationVo vo = evalExpertRelationConvert
                .toVo(evalExpertRelationService.selectRelationById(e.getId()));
        evalExpertRelationService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "新增成功");
    }

    /**
     * 修改专家企业关系
     *
     * @param bo 关系记录
     * @return 操作结果
     */
    @Operation(summary = "修改专家企业关系", description = "改动专家/企业/关系类型时会重新做唯一性校验（排除自身）")
    @PreAuthorize("@ss.hasPermi('sztb:expertRelation:edit')")
    @Log(title = "专家企业关系", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<EvalExpertRelationVo> edit(@RequestBody @Validated(ValidateGroups.Update.class) EvalExpertRelationBo bo)
    {
        EvalExpertRelation e = evalExpertRelationConvert.toEntity(bo);
        evalExpertRelationService.updateRelation(e);
        EvalExpertRelationVo vo = evalExpertRelationConvert
                .toVo(evalExpertRelationService.selectRelationById(bo.getId()));
        evalExpertRelationService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "修改成功");
    }

    /**
     * 删除专家企业关系（物理删除）
     *
     * @param id 关系ID
     * @return 操作结果
     */
    @Operation(summary = "删除专家企业关系", description = "物理删除（本表无删除标志）；删除后该关系不再参与 COI 比对")
    @PreAuthorize("@ss.hasPermi('sztb:expertRelation:remove')")
    @Log(title = "专家企业关系", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@Parameter(description = "关系ID") @PathVariable Long id)
    {
        evalExpertRelationService.deleteRelationById(id);
        return R.ok(null, "删除成功");
    }
}