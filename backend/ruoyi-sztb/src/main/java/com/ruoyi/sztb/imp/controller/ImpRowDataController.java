package com.ruoyi.sztb.imp.controller;

import com.github.pagehelper.PageHelper;
import com.ruoyi.common.core.page.PageQuery;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.imp.domain.query.ImpRowDataQuery;
import com.ruoyi.sztb.imp.domain.vo.ImpRowDataVo;
import com.ruoyi.sztb.imp.service.IImpRowDataService;

/**
 * 导入指标明细（模块 03，T03-3）
 *
 * 只读接口 —— 行数据由导入引擎产生，不开放手工增删改。
 * P07 招生图 / P08 就业图的数据源就是这里：按 majorId 取一个专业的
 * 「招生五指标 × 5 年」或「就业六维 × 3 年」趋势。
 *
 * @author ocy
 */
@Tag(name = "导入指标明细", description = "招生/就业指标长表（指标×年份×维度）：只读查询，招生图/就业图的数据源（T03-3）")
@RestController
@RequestMapping("/sztb/imp/row")
public class ImpRowDataController extends BaseController {

    @Autowired
    private IImpRowDataService iImpRowDataService;

    // 角色：教务处/校领导 —— sztb:impRow:list（菜单 2279）；超管直通（学院管理员/专业负责人没有该串）
    // 行级：代码里有收窄，但**当前无人命中** —— 本串只授给教务处/校领导，两者在 sys_user_ext 无绑定、
    //       走不受限分支（原先命中的 108 院长角色已于 2026-09-27 废除）
    @Operation(summary = "查询导入指标明细列表", description = "导入批次(importId)/专业/指标/年份/维度/质量标签/行状态精确查询；按专业、指标编码、年份升序（趋势图取数顺序）。**按批次筛要传 importId，本接口没有 batchId**（评审批次 batchId 在 imp_batch 上，一个评审批次可有多份导入批次；传了 batchId 会被静默忽略而非报错）。只读：要改数据只能驳回批次后重传。**只返回已入库（stored）批次的行** —— 通过行在 upload 阶段就已写入 imp_row_data，而 reject 只改批次状态不删行，故在途与被驳回批次的行也被过滤掉了" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:impRow:list')")
    @GetMapping("/list")
    public TableDataInfo<ImpRowDataVo> list(@Validated ImpRowDataQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iImpRowDataService.pageQuery(query);
    }
}
