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
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertAccount;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertAccountQueryDto;
import com.ruoyi.sztb.expert.domain.dto.EvalExpertAccountBo;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertAccountVo;
import com.ruoyi.sztb.expert.convert.EvalExpertAccountConvert;
import com.ruoyi.sztb.expert.service.IEvalExpertAccountService;

/**
 * 专家账号（模块 05 ）
 *
 * 评审端登录账号，随批次创建、评审期结束由定时任务自动停用。
 *
 * @author yly
 */
@Tag(name = "专家账号", description = "评审端登录账号：随批次建号、评审期结束自动停用")
@RestController
@RequestMapping("/sztb/expert/account")
public class EvalExpertAccountController extends BaseController
{
    @Autowired
    private EvalExpertAccountConvert evalExpertAccountConvert;

    @Autowired
    private IEvalExpertAccountService evalExpertAccountService;

    /**
     * 查询专家账号列表
     *
     * @param query 查询条件
     * @return 分页列表
     */
    @Operation(summary = "查询专家账号列表", description = "按专家ID/批次ID/账号状态/登录方式精确、登录名模糊查询；"
            + "响应同时带 expertName / batchName 展示名称，前端无需再自行映射外键")
    @PreAuthorize("@ss.hasPermi('sztb:expertAccount:list')")
    @GetMapping("/list")
    public R<PageResult<EvalExpertAccountVo>> list(EvalExpertAccountQueryDto query)
    {
        EvalExpertAccount condition = evalExpertAccountConvert.toQueryEntity(query);
        startPage();
        List<EvalExpertAccount> list = evalExpertAccountService.selectAccountList(condition);
        List<EvalExpertAccountVo> rows = evalExpertAccountConvert.toVoList(list);
        // 批量补展示名称：两次查库覆盖整页，与行数无关
        evalExpertAccountService.fillDisplayNames(rows);
        TableDataInfo rsp = getDataTable(list);
        return R.ok(PageResult.of(rsp.getTotal(), rows));
    }

    /**
     * 查询专家账号详情
     *
     * @param id 账号ID
     * @return 账号记录
     */
    @Operation(summary = "查询专家账号详情", description = "按账号ID查询，响应带 expertName / batchName 展示名称")
    @PreAuthorize("@ss.hasPermi('sztb:expertAccount:query')")
    @GetMapping("/{id}")
    public R<EvalExpertAccountVo> getInfo(@Parameter(description = "账号ID") @PathVariable Long id)
    {
        EvalExpertAccount account = evalExpertAccountService.selectAccountById(id);
        if (account == null)
        {
            return R.fail("专家账号不存在");
        }
        EvalExpertAccountVo vo = evalExpertAccountConvert.toVo(account);
        evalExpertAccountService.fillDisplayNames(List.of(vo));
        return R.ok(vo);
    }

    /**
     * 新增专家账号
     *
     * @param bo 账号记录
     * @return 操作结果
     */
    @Operation(summary = "新增专家账号", description = "同一批次内登录名唯一、一名专家只能有一个账号；批次ID 暂不做存在性校验（A 线 eval_batch 尚无数据）")
    @PreAuthorize("@ss.hasPermi('sztb:expertAccount:add')")
    @Log(title = "专家账号", businessType = BusinessType.INSERT)
    @PostMapping
    public R<EvalExpertAccountVo> add(@RequestBody @Validated(ValidateGroups.Create.class) EvalExpertAccountBo bo)
    {
        EvalExpertAccount e = evalExpertAccountConvert.toEntity(bo);
        evalExpertAccountService.insertAccount(e);
        EvalExpertAccountVo vo = evalExpertAccountConvert.toVo(evalExpertAccountService.selectAccountById(e.getId()));
        evalExpertAccountService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "新增成功");
    }

    /**
     * 批量新增专家账号（评审期批量创建临时账号）
     *
     * 评审专家账号在发起评审时批量创建、评审结束自动停用。
     *
     * 语义：整批全成功或全回滚；任一条不合法会指出是第几条、哪个专家/登录名、什么原因。
     *
     * @param bos 账号清单（一次最多 200 条）
     * @return 实际创建条数
     */
    @Operation(summary = "批量新增专家账号",
            description = "评审期批量创建临时账号。整批全成功或全回滚；逐条复用单条新增的规则（专家存在性、登录名唯一、一专家一账号、时间先后），"
                    + "并额外自查本次提交内部的登录名/专家重复。任一条不合法会回报是第几条。")
    @PreAuthorize("@ss.hasPermi('sztb:expertAccount:batchAdd')")
    @Log(title = "专家账号", businessType = BusinessType.INSERT)
    @PostMapping("/batch")
    public R<Integer> batchAdd(@RequestBody List<EvalExpertAccountBo> bos)
    {
        int created = evalExpertAccountService.insertAccountBatch(evalExpertAccountConvert.toEntityList(bos));
        return R.ok(created, StringUtils.format("成功创建 {} 个专家账号", created));
    }

    /**
     * 修改专家账号
     *
     * @param bo 账号记录
     * @return 操作结果
     */
    @Operation(summary = "修改专家账号", description = "状态改为 enabled 自动补启用时间，改为 disabled/expired 自动补停用时间")
    @PreAuthorize("@ss.hasPermi('sztb:expertAccount:edit')")
    @Log(title = "专家账号", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<EvalExpertAccountVo> edit(@RequestBody @Validated(ValidateGroups.Update.class) EvalExpertAccountBo bo)
    {
        EvalExpertAccount e = evalExpertAccountConvert.toEntity(bo);
        evalExpertAccountService.updateAccount(e);
        EvalExpertAccountVo vo = evalExpertAccountConvert
                .toVo(evalExpertAccountService.selectAccountById(bo.getId()));
        evalExpertAccountService.fillDisplayNames(List.of(vo));
        return R.ok(vo, "修改成功");
    }

    /**
     * 删除专家账号（物理删除）
     *
     * @param id 账号ID
     * @return 操作结果
     */
    @Operation(summary = "删除专家账号", description = "物理删除（本表无删除标志），删除后该专家无法再登录评审端")
    @PreAuthorize("@ss.hasPermi('sztb:expertAccount:remove')")
    @Log(title = "专家账号", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@Parameter(description = "账号ID") @PathVariable Long id)
    {
        evalExpertAccountService.deleteAccountById(id);
        return R.ok(null, "删除成功");
    }
}