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
import com.ruoyi.sztb.imp.domain.query.ImpErrorRowQuery;
import com.ruoyi.sztb.imp.domain.vo.ImpErrorRowVo;
import com.ruoyi.sztb.imp.service.IImpErrorRowService;

/**
 * 导入失败行（模块 03，T03-2 差异报告明细）
 *
 * 只读接口。这些行**不在** imp_row_data 里 —— 这正是 BR-DQ-02
 * 「校验失败行不出库」的含义，也是需求 3.10.3 验收标准「差异报告列明」的落点。
 *
 * @author ocy
 */
@Tag(name = "导入失败行", description = "差异报告明细：每条没通过校验的行及其命中规则、错误说明、原始内容（失败行不出库，BR-DQ-02）")
@RestController
@RequestMapping("/sztb/imp/errorRow")
public class ImpErrorRowController extends BaseController {

    @Autowired
    private IImpErrorRowService iImpErrorRowService;

    // 角色：教务处/校领导 —— sztb:impErrorRow:list；超管直通（学院管理员/专业负责人没有该串）
    // 行级：收不了 —— imp_error_row 没有 major_id/college_id 列，专业归属只存在于 raw_json 的「专业编码」里：
    // SQL 层筛不了；Java 层筛要先全量取出再过滤，分页 total 会失真。要真收窄需给表补一列 major_id（共享库 DDL），待拍板
    @Operation(summary = "查询导入失败行列表", description = "导入批次/命中规则/源文件行号精确查询，可按「尚未生成工单」筛选；按源文件行号升序（与 Excel 里从上往下看的顺序一致）。只读" , security = { @SecurityRequirement(name = "apikey") })
    @PreAuthorize("@ss.hasPermi('sztb:impErrorRow:list')")
    @GetMapping("/list")
    public TableDataInfo<ImpErrorRowVo> list(@Validated ImpErrorRowQuery query , @Validated PageQuery pageQuery){
        // 分页参数在此确定；startPage 与 service 查询之间不得插入其它查询（PageHelper 依赖 ThreadLocal）
        PageHelper.startPage(pageQuery.getPageNum() , pageQuery.getPageSize());
        return iImpErrorRowService.pageQuery(query);
    }
}
